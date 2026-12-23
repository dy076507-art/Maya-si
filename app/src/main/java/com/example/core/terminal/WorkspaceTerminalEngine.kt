package com.example.core.terminal

import com.example.core.builder.BuildAndDownloadsManager
import com.example.core.workspace.WorkspaceFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class TerminalCommandResult(
    val command: String,
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMs: Long
)

/**
 * Maya's own sandboxed workspace command controller.
 * Executes real filesystem, inspection, validation, and toolchain diagnostic commands
 * strictly confined to the active project directory. NEVER fakes Gradle or APK output.
 */
class WorkspaceTerminalEngine(
    private val fileManager: WorkspaceFileManager,
    private val buildManager: BuildAndDownloadsManager
) {

    suspend fun execute(
        projectId: String,
        projectName: String,
        packageName: String,
        rawCommand: String
    ): TerminalCommandResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return@withContext TerminalCommandResult("", "", "", 0, 0L)
        }

        val tokens = tokenize(trimmed)
        val cmd = tokens.firstOrNull()?.lowercase(Locale.ROOT).orEmpty()
        val args = tokens.drop(1)
        val root = fileManager.getProjectRoot(projectId).canonicalFile

        val result: Triple<String, String, Int> = try {
            when (cmd) {
                "help" -> Triple(helpText(), "", 0)
                "pwd" -> Triple("/maya_projects/${root.name}", "", 0)
                "ls" -> handleLs(root, args)
                "tree" -> handleTree(root, args.firstOrNull())
                "cat" -> handleCat(root, args.firstOrNull())
                "head" -> handleHead(root, args)
                "wc" -> handleWc(root, args.firstOrNull())
                "stat" -> handleStat(root, args.firstOrNull())
                "find" -> handleFind(root, args.firstOrNull())
                "grep" -> handleGrep(root, args)
                "mkdir" -> handleMkdir(root, args.firstOrNull())
                "touch" -> handleTouch(root, args.firstOrNull())
                "cp" -> handleCp(root, args)
                "mv" -> handleMv(root, args)
                "rm" -> handleRm(root, args)
                "env" -> Triple(
                    buildString {
                        appendLine("MAYA_WORKSPACE=/maya_projects/${root.name}")
                        appendLine("PROJECT_NAME=$projectName")
                        appendLine("PACKAGE_NAME=$packageName")
                        appendLine("OS_ARCH=${System.getProperty("os.arch")}")
                        appendLine("JAVA_RUNTIME=${System.getProperty("java.version") ?: "ART"}")
                        appendLine("SANDBOX=APP_PRIVATE_NO_ROOT")
                    },
                    "",
                    0
                )
                "check-toolchain", "doctor" -> {
                    val report = buildManager.inspectOnDeviceToolchain()
                    Triple(report.formatText(), "", if (report.canCompileLocally) 0 else 2)
                }
                "validate-project", "validate" -> {
                    val v = buildManager.validateProject(projectId, packageName)
                    Triple(v.formatText(), if (v.errors.isEmpty()) "" else v.errors.joinToString("\n"), if (v.isValid) 0 else 1)
                }
                "generate-ci" -> {
                    val gen = buildManager.generateGitHubActionsWorkflow(projectId, projectName, packageName)
                    gen.fold(
                        onSuccess = { Triple("Generated CI workflow: ${it.relativeTo(root).path}\nPush this project to GitHub to run real JDK + Gradle APK builds.", "", 0) },
                        onFailure = { Triple("", it.message ?: "Failed to generate CI workflow.", 1) }
                    )
                }
                "gradle", "./gradlew" -> Triple(
                    "",
                    "Local Gradle/JDK/Android SDK execution is unavailable inside Android's app sandbox.\n" +
                        "No simulated Gradle logs will be printed.\n" +
                        "Run `check-toolchain` to inspect real binaries, or `generate-ci` to create a real GitHub Actions APK build workflow.",
                    127
                )
                else -> Triple(
                    "",
                    "Unsupported command '$cmd'. Maya Terminal only executes safe workspace-confined operations.\nType 'help' for supported commands.",
                    127
                )
            }
        } catch (se: SecurityException) {
            Triple("", "Security violation blocked: ${se.message}", 126)
        } catch (e: Exception) {
            Triple("", e.localizedMessage ?: "Command failed.", 1)
        }

        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        TerminalCommandResult(
            command = trimmed,
            stdout = result.first.trimEnd(),
            stderr = result.second.trimEnd(),
            exitCode = result.third,
            durationMs = elapsed
        )
    }

    private fun handleLs(root: File, args: List<String>): Triple<String, String, Int> {
        val target = fileManager.resolveSafe(root, args.firstOrNull { !it.startsWith("-") }.orEmpty())
        if (!target.exists()) return Triple("", "ls: path not found", 1)
        val entries = target.listFiles()?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
            ?: emptyList()
        if (entries.isEmpty()) return Triple("(empty directory)", "", 0)
        val out = entries.joinToString("\n") { f ->
            val kind = if (f.isDirectory) "d" else "-"
            val size = if (f.isDirectory) "<dir>" else "${f.length()} B"
            "$kind  ${size.padStart(9)}  ${f.name}${if (f.isDirectory) "/" else ""}"
        }
        return Triple(out, "", 0)
    }

    private fun handleTree(root: File, subPath: String?): Triple<String, String, Int> {
        val target = fileManager.resolveSafe(root, subPath.orEmpty())
        if (!target.exists() || !target.isDirectory) return Triple("", "tree: directory not found", 1)
        val sb = StringBuilder()
        var count = 0
        fun walk(dir: File, prefix: String) {
            val children = dir.listFiles()?.filter { it.name != ".maya_backups" }
                ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name }) ?: return
            children.forEachIndexed { idx, file ->
                if (count > 250) return
                count++
                val last = idx == children.lastIndex
                sb.appendLine("$prefix${if (last) "└── " else "├── "}${file.name}${if (file.isDirectory) "/" else ""}")
                if (file.isDirectory) walk(file, prefix + if (last) "    " else "│   ")
            }
        }
        sb.appendLine("${target.name}/")
        walk(target, "")
        return Triple(sb.toString(), "", 0)
    }

    private fun handleCat(root: File, path: String?): Triple<String, String, Int> {
        if (path.isNullOrBlank()) return Triple("", "Usage: cat <relative-path>", 2)
        val f = fileManager.resolveSafe(root, path)
        if (!f.exists() || !f.isFile) return Triple("", "cat: file not found: $path", 1)
        if (f.length() > 128_000L) return Triple("", "cat: file exceeds 128 KB inline limit. Use 'head' or open in Code Editor.", 1)
        return Triple(f.readText(Charsets.UTF_8), "", 0)
    }

    private fun handleHead(root: File, args: List<String>): Triple<String, String, Int> {
        val path = args.firstOrNull() ?: return Triple("", "Usage: head <relative-path> [lines]", 2)
        val n = args.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 200) ?: 20
        val f = fileManager.resolveSafe(root, path)
        if (!f.exists() || !f.isFile) return Triple("", "head: file not found: $path", 1)
        val lines = f.useLines(Charsets.UTF_8) { it.take(n).toList() }
        return Triple(lines.joinToString("\n"), "", 0)
    }

    private fun handleWc(root: File, path: String?): Triple<String, String, Int> {
        if (path.isNullOrBlank()) return Triple("", "Usage: wc <relative-path>", 2)
        val f = fileManager.resolveSafe(root, path)
        if (!f.exists() || !f.isFile) return Triple("", "wc: file not found: $path", 1)
        val text = f.readText(Charsets.UTF_8)
        val lines = if (text.isEmpty()) 0 else text.lines().size
        val words = text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        return Triple("lines=$lines  words=$words  bytes=${f.length()}  $path", "", 0)
    }

    private fun handleStat(root: File, path: String?): Triple<String, String, Int> {
        val f = fileManager.resolveSafe(root, path.orEmpty())
        if (!f.exists()) return Triple("", "stat: path not found", 1)
        val out = buildString {
            appendLine("Name: ${f.name}")
            appendLine("Type: ${if (f.isDirectory) "Directory" else "File"}")
            appendLine("Size: ${f.length()} bytes")
            appendLine("Writable: ${f.canWrite()}")
            appendLine("Modified: ${java.util.Date(f.lastModified())}")
        }
        return Triple(out, "", 0)
    }

    private fun handleFind(root: File, pattern: String?): Triple<String, String, Int> {
        val q = pattern.orEmpty().trim()
        val matches = root.walkTopDown()
            .filter { it.name != ".maya_backups" && !it.path.contains("${File.separator}.maya_backups") }
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
            .take(150)
            .map { it.canonicalFile.relativeTo(root).path.replace(File.separatorChar, '/') }
            .filter { it.isNotEmpty() }
            .toList()
        return Triple(if (matches.isEmpty()) "No matching paths." else matches.joinToString("\n"), "", 0)
    }

    private fun handleGrep(root: File, args: List<String>): Triple<String, String, Int> {
        val q = args.firstOrNull() ?: return Triple("", "Usage: grep <query>", 2)
        val hits = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && !it.path.contains(".maya_backups") && it.length() < 256_000L }
            .forEach { file ->
                if (hits.size >= 80) return@forEach
                val rel = file.canonicalFile.relativeTo(root).path.replace(File.separatorChar, '/')
                runCatching {
                    file.useLines(Charsets.UTF_8) { seq ->
                        seq.forEachIndexed { idx, line ->
                            if (hits.size < 80 && line.contains(q, ignoreCase = true)) {
                                hits.add("$rel:${idx + 1}: ${line.trim().take(100)}")
                            }
                        }
                    }
                }
            }
        return Triple(if (hits.isEmpty()) "No matches for '$q'." else hits.joinToString("\n"), "", 0)
    }

    private fun handleMkdir(root: File, path: String?): Triple<String, String, Int> {
        if (path.isNullOrBlank()) return Triple("", "Usage: mkdir <relative-dir>", 2)
        val dir = fileManager.resolveSafe(root, path)
        return if (dir.exists() || dir.mkdirs()) Triple("Created directory: $path", "", 0)
        else Triple("", "Failed to create directory: $path", 1)
    }

    private fun handleTouch(root: File, path: String?): Triple<String, String, Int> {
        if (path.isNullOrBlank()) return Triple("", "Usage: touch <relative-file>", 2)
        val file = fileManager.resolveSafe(root, path)
        file.parentFile?.mkdirs()
        if (!file.exists()) file.writeText("", Charsets.UTF_8)
        else file.setLastModified(System.currentTimeMillis())
        return Triple("Touched: $path", "", 0)
    }

    private fun handleCp(root: File, args: List<String>): Triple<String, String, Int> {
        if (args.size < 2) return Triple("", "Usage: cp <src> <dst>", 2)
        val src = fileManager.resolveSafe(root, args[0])
        val dst = fileManager.resolveSafe(root, args[1])
        if (!src.exists()) return Triple("", "cp: source not found: ${args[0]}", 1)
        dst.parentFile?.mkdirs()
        if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
        return Triple("Copied ${args[0]} -> ${args[1]}", "", 0)
    }

    private fun handleMv(root: File, args: List<String>): Triple<String, String, Int> {
        if (args.size < 2) return Triple("", "Usage: mv <src> <dst>", 2)
        val src = fileManager.resolveSafe(root, args[0])
        val dst = fileManager.resolveSafe(root, args[1])
        if (!src.exists()) return Triple("", "mv: source not found: ${args[0]}", 1)
        dst.parentFile?.mkdirs()
        if (!src.renameTo(dst)) {
            src.copyRecursively(dst, overwrite = true)
            src.deleteRecursively()
        }
        return Triple("Moved ${args[0]} -> ${args[1]}", "", 0)
    }

    private fun handleRm(root: File, args: List<String>): Triple<String, String, Int> {
        val path = args.firstOrNull() ?: return Triple("", "Usage: rm <relative-path>", 2)
        val target = fileManager.resolveSafe(root, path)
        if (target.canonicalPath == root.canonicalPath) return Triple("", "Refused to remove project root.", 126)
        if (!target.exists()) return Triple("", "rm: not found: $path", 1)
        return if (target.deleteRecursively()) Triple("Removed: $path", "", 0)
        else Triple("", "Failed to remove: $path", 1)
    }

    private fun tokenize(input: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote: Char? = null
        for (ch in input) {
            when {
                inQuote != null -> if (ch == inQuote) inQuote = null else cur.append(ch)
                ch == '"' || ch == '\'' -> inQuote = ch
                ch.isWhitespace() -> if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun helpText(): String = """
        Maya Workspace Terminal (App-Private Sandboxed Shell)
        Supported commands:
          ls [dir]              List files and folders
          tree [dir]            Show project directory tree
          cat <file>            Print file contents (<= 128 KB)
          head <file> [lines]   Print first N lines of a file
          wc <file>             Count lines, words, and bytes
          stat [path]           Inspect metadata
          find [text]           Find files by name
          grep <query>          Search inside text files
          mkdir <dir>           Create folder
          touch <file>          Create empty file / update timestamp
          cp <src> <dst>        Copy file or folder
          mv <src> <dst>        Move or rename file or folder
          rm <path>             Delete file or folder inside project
          env                   Show workspace environment info
          check-toolchain       Inspect real JDK / SDK / Gradle availability
          validate-project      Run real structure & manifest validation
          generate-ci           Generate GitHub Actions APK build workflow
          help                  Show this help text
    """.trimIndent()
}
