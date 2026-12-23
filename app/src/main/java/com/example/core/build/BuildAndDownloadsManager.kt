package com.example.core.build

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.core.workspace.WorkspaceFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

data class ToolchainReport(
    val checks: List<Pair<String, Boolean>>,
    val canCompileLocally: Boolean,
    val summary: String
) {
    fun formatText(): String = buildString {
        appendLine("On-Device Android Build Toolchain Inspection")
        appendLine("─────────────────────────────────────────────")
        checks.forEach { (label, present) ->
            appendLine("${if (present) "[FOUND]  " else "[MISSING]"} $label")
        }
        appendLine()
        appendLine(summary)
    }
}

data class ProjectValidationResult(
    val isValid: Boolean,
    val projectKind: String,
    val passedChecks: List<String>,
    val warnings: List<String>,
    val errors: List<String>
) {
    fun formatText(): String = buildString {
        appendLine("Project Validation ($projectKind)")
        appendLine("─────────────────────────────────")
        passedChecks.forEach { appendLine("[OK]   $it") }
        warnings.forEach { appendLine("[WARN] $it") }
        errors.forEach { appendLine("[FAIL] $it") }
        appendLine()
        appendLine(if (isValid) "Validation PASSED (${passedChecks.size} checks ok, ${warnings.size} warnings)." else "Validation FAILED (${errors.size} errors).")
    }
}

data class SavedApkResult(
    val displayName: String,
    val uriString: String,
    val relativePath: String,
    val sizeBytes: Long,
    val packageName: String?,
    val versionName: String?,
    val versionCode: Long?
)

/**
 * Real Build Engine validator, GitHub Actions CI workflow generator,
 * and MediaStore Downloads/MayaProjects/ APK verification & storage manager.
 */
class BuildAndDownloadsManager(
    private val context: Context,
    private val fileManager: WorkspaceFileManager
) {

    fun inspectOnDeviceToolchain(): ToolchainReport {
        val pathDirs = (System.getenv("PATH") ?: "").split(File.pathSeparator).filter { it.isNotBlank() }
        fun hasBinary(name: String): Boolean = pathDirs.any { File(it, name).canExecute() }

        val checks = listOf(
            "JDK Compiler (javac)" to hasBinary("javac"),
            "Java Tool (java)" to hasBinary("java"),
            "Gradle Build Tool (gradle)" to hasBinary("gradle"),
            "Android SDK Manager (sdkmanager)" to hasBinary("sdkmanager"),
            "Android Asset Packaging Tool (aapt2)" to hasBinary("aapt2"),
            "D8/R8 Dex Compiler (d8)" to hasBinary("d8")
        )
        val allPresent = checks.all { it.second }
        val summary = if (allPresent) {
            "All toolchain binaries appear present in PATH."
        } else {
            "Standard Android app sandboxes do not bundle JDK, Gradle, or the Android SDK. " +
                "Use 'Generate CI Workflow' to compile real Debug/Release APKs on GitHub Actions, " +
                "then import/verify the resulting APK here to save it in Downloads/MayaProjects/."
        }
        return ToolchainReport(checks, allPresent, summary)
    }

    suspend fun validateProject(projectId: String, expectedPackage: String): ProjectValidationResult =
        withContext(Dispatchers.IO) {
            val root = fileManager.getProjectRoot(projectId)
            val passed = mutableListOf<String>()
            val warnings = mutableListOf<String>()
            val errors = mutableListOf<String>()

            val isWeb = File(root, "index.html").exists()
            val isAndroid = File(root, "app/build.gradle.kts").exists() ||
                File(root, "app/build.gradle").exists() ||
                File(root, "build.gradle.kts").exists()

            if (isWeb && !isAndroid) {
                passed.add("Detected Web Preview project (index.html present)")
                if (File(root, "styles.css").exists()) passed.add("styles.css found") else warnings.add("styles.css not found")
                if (File(root, "app.js").exists()) passed.add("app.js found") else warnings.add("app.js not found")
                val html = runCatching { File(root, "index.html").readText() }.getOrDefault("")
                if (html.contains("<html", ignoreCase = true)) passed.add("Valid HTML root element")
                else errors.add("index.html is missing <html> root element")
                return@withContext ProjectValidationResult(errors.isEmpty(), "WEB_PREVIEW", passed, warnings, errors)
            }

            // Android Gradle Project Checks
            val settings = File(root, "settings.gradle.kts").takeIf { it.exists() }
                ?: File(root, "settings.gradle").takeIf { it.exists() }
            if (settings != null) passed.add("${settings.name} found")
            else errors.add("Missing settings.gradle.kts / settings.gradle")

            val rootGradle = File(root, "build.gradle.kts").takeIf { it.exists() }
                ?: File(root, "build.gradle").takeIf { it.exists() }
            if (rootGradle != null) passed.add("${rootGradle.name} found")
            else errors.add("Missing root build.gradle.kts")

            val appGradle = File(root, "app/build.gradle.kts").takeIf { it.exists() }
                ?: File(root, "app/build.gradle").takeIf { it.exists() }
            if (appGradle != null) {
                val txt = appGradle.readText()
                passed.add("app/${appGradle.name} found")
                if (txt.contains("compileSdk")) passed.add("compileSdk declared")
                else warnings.add("compileSdk missing in app/${appGradle.name}")
                if (txt.contains("applicationId")) passed.add("applicationId declared")
                else warnings.add("applicationId missing in app/${appGradle.name}")
                if (txt.contains("compose", ignoreCase = true)) passed.add("Jetpack Compose configuration detected")
            } else {
                errors.add("Missing app/build.gradle.kts")
            }

            val manifest = File(root, "app/src/main/AndroidManifest.xml")
            if (manifest.exists()) {
                val mText = manifest.readText()
                passed.add("AndroidManifest.xml found")
                if (mText.contains("android.intent.action.MAIN")) passed.add("Launcher MAIN activity declared")
                else warnings.add("No MAIN launcher intent-filter detected in AndroidManifest.xml")
            } else {
                errors.add("Missing app/src/main/AndroidManifest.xml")
            }

            val srcFiles = File(root, "app/src/main/java").walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.toList()
            if (srcFiles.isNotEmpty()) passed.add("${srcFiles.size} Kotlin/Java source file(s) present")
            else errors.add("No Kotlin/Java source files found under app/src/main/java")

            if (!expectedPackage.matches(Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$"))) {
                warnings.add("Package name '$expectedPackage' may not follow standard reverse-DNS format.")
            }

            ProjectValidationResult(errors.isEmpty(), "ANDROID_COMPOSE", passed, warnings, errors)
        }

    suspend fun generateGitHubActionsWorkflow(
        projectId: String,
        projectName: String,
        packageName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        val workflow = """
            name: Build Android APK ($projectName)

            on:
              push:
                branches: [ main, master ]
              workflow_dispatch:

            jobs:
              build-apk:
                runs-on: ubuntu-latest
                steps:
                  - name: Checkout source
                    uses: actions/checkout@v4

                  - name: Set up JDK 17
                    uses: actions/setup-java@v4
                    with:
                      distribution: 'temurin'
                      java-version: '17'

                  - name: Setup Android SDK
                    uses: android-actions/setup-android@v3

                  - name: Setup Gradle
                    uses: gradle/actions/setup-gradle@v4

                  - name: Build Debug APK ($packageName)
                    run: gradle assembleDebug --stacktrace

                  - name: Upload Debug APK artifact
                    uses: actions/upload-artifact@v4
                    with:
                      name: ${projectName.replace(Regex("[^A-Za-z0-9_-]"), "-")}-debug-apk
                      path: app/build/outputs/apk/debug/*.apk
        """.trimIndent()

        val signingGuide = """
            # Release Signing Guide — $projectName

            Debug APKs are signed with Android's auto-generated debug certificate.
            Release APKs require your own private upload keystore and must NEVER hardcode passwords.

            Store these as GitHub Actions Secrets:
            - `RELEASE_KEYSTORE_BASE64`: Base64 of your `.jks` keystore
            - `STORE_PASSWORD`: Keystore password
            - `KEY_ALIAS`: Upload key alias
            - `KEY_PASSWORD`: Private key password

            Once the GitHub Actions workflow completes, download the `.apk` artifact and use
            **Maya AI Studio -> Downloads & APKs -> Import & Verify APK** to inspect its package
            metadata and save a verified copy into `Downloads/MayaProjects/`.
        """.trimIndent()

        val ciResult = fileManager.writeFile(projectId, ".github/workflows/android-build.yml", workflow)
        fileManager.writeFile(projectId, "RELEASE_SIGNING.md", signingGuide)
        ciResult
    }

    /**
     * Reads a real APK from a user-selected SAF stream, verifies it as a readable Android archive
     * using PackageManager.getPackageArchiveInfo, and saves it into Downloads/MayaProjects/.
     */
    suspend fun importVerifyAndSaveApkToDownloads(
        inputStream: InputStream,
        originalFileName: String
    ): Result<SavedApkResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = sanitizeApkName(originalFileName)
            val tempFile = File(fileManager.exportsDir, "verify_${System.currentTimeMillis()}_$safeName")
            tempFile.outputStream().use { out -> inputStream.copyTo(out) }

            val sizeBytes = tempFile.length()
            if (sizeBytes < 4096L) {
                tempFile.delete()
                throw IllegalArgumentException("Selected file is too small to be a valid APK binary ($sizeBytes bytes).")
            }
            // Verify ZIP magic bytes (PK\x03\x04) to ensure it's never an HTML page or link
            val magic = tempFile.inputStream().use { ins ->
                val b = ByteArray(4)
                val r = ins.read(b)
                if (r == 4) b else ByteArray(0)
            }
            if (magic.size < 4 || magic[0] != 0x50.toByte() || magic[1] != 0x4B.toByte()) {
                tempFile.delete()
                throw IllegalArgumentException("Selected file is not a valid APK/ZIP archive (might be HTML or corrupted).")
            }

            val pkgInfo = runCatching {
                context.packageManager.getPackageArchiveInfo(tempFile.absolutePath, 0)
            }.getOrNull()
            if (pkgInfo == null) {
                tempFile.delete()
                throw IllegalArgumentException("Android PackageManager could not read an AndroidManifest inside this APK.")
            }

            val savedUri = saveFileToDownloadsMayaProjects(tempFile, safeName)
            val relPath = "${Environment.DIRECTORY_DOWNLOADS}/MayaProjects/$safeName"
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }

            SavedApkResult(
                displayName = safeName,
                uriString = savedUri.toString(),
                relativePath = relPath,
                sizeBytes = sizeBytes,
                packageName = pkgInfo.packageName,
                versionName = pkgInfo.versionName,
                versionCode = versionCode
            )
        }
    }

    private fun saveFileToDownloadsMayaProjects(sourceFile: File, desiredName: String): Uri {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, desiredName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MayaProjects")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create entry in Downloads/MayaProjects/")
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("Could not open Downloads output stream.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "MayaProjects"
            ).apply { mkdirs() }
            var outFile = File(dir, desiredName)
            var counter = 1
            while (outFile.exists()) {
                val base = desiredName.removeSuffix(".apk")
                outFile = File(dir, "$base-$counter.apk")
                counter++
            }
            sourceFile.copyTo(outFile, overwrite = false)
            Uri.fromFile(outFile)
        }
    }

    private fun sanitizeApkName(raw: String): String {
        val base = raw.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "-")
            .trim('-').ifBlank { "MayaApp-debug.apk" }
        return if (base.lowercase().endsWith(".apk")) base else "$base.apk"
    }
}
