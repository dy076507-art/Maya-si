package com.example.core.workspace

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipImportSummary(
    val extractedFiles: Int,
    val extractedBytes: Long,
    val skippedHidden: Int
)

/**
 * Path-safe ZIP exporter and importer.
 * Enforces canonical Zip-Slip defense, entry-count caps, and uncompressed size budgets.
 */
object ProjectZipManager {

    const val MAX_ENTRIES = 2000
    const val MAX_TOTAL_BYTES = 100L * 1024L * 1024L // 100 MB safety cap

    suspend fun exportProjectToZip(
        projectRoot: File,
        outputZipFile: File,
        includeBackups: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rootCanonical = projectRoot.canonicalFile
            require(rootCanonical.exists() && rootCanonical.isDirectory) {
                "Project directory does not exist."
            }
            outputZipFile.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZipFile))).use { zos ->
                rootCanonical.walkTopDown()
                    .filter { file ->
                        file.isFile && (includeBackups || !file.path.contains("${File.separator}.maya_backups"))
                    }
                    .forEach { file ->
                        val entryName = file.canonicalFile.relativeTo(rootCanonical).path
                            .replace(File.separatorChar, '/')
                        val entry = ZipEntry(entryName).apply { time = file.lastModified() }
                        zos.putNextEntry(entry)
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            bis.copyTo(zos)
                        }
                        zos.closeEntry()
                    }
            }
            outputZipFile
        }
    }

    suspend fun importZipSafely(
        inputStream: InputStream,
        destinationRoot: File,
        maxEntries: Int = MAX_ENTRIES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES
    ): Result<ZipImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val rootCanonical = destinationRoot.canonicalFile.apply { mkdirs() }
            var count = 0
            var totalBytes = 0L
            var skipped = 0
            val buffer = ByteArray(8192)

            ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val rawName = entry.name.replace('\\', '/')
                    if (!isSafeEntryName(rawName)) {
                        throw SecurityException("Rejected unsafe ZIP entry path: $rawName")
                    }
                    count++
                    if (count > maxEntries) {
                        throw SecurityException("ZIP exceeds maximum entry limit ($maxEntries).")
                    }
                    if (rawName.startsWith("__MACOSX/") || rawName.endsWith(".DS_Store")) {
                        skipped++
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }

                    val target = File(rootCanonical, rawName).canonicalFile
                    val rootPath = rootCanonical.path
                    if (target.path != rootPath && !target.path.startsWith("$rootPath${File.separator}")) {
                        throw SecurityException("Zip Slip attempt blocked: $rawName")
                    }

                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > maxTotalBytes) {
                                    throw SecurityException("ZIP exceeds maximum uncompressed size limit (${maxTotalBytes / (1024 * 1024)} MB).")
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            ZipImportSummary(extractedFiles = count - skipped, extractedBytes = totalBytes, skippedHidden = skipped)
        }
    }

    fun isSafeEntryName(rawName: String): Boolean {
        if (rawName.isBlank()) return false
        if (rawName.startsWith("/") || rawName.startsWith("\\")) return false
        if (rawName.contains('\u0000')) return false
        val segments = rawName.split('/')
        if (segments.any { it == ".." }) return false
        if (Regex("^[A-Za-z]:").containsMatchIn(rawName)) return false
        return true
    }
}
