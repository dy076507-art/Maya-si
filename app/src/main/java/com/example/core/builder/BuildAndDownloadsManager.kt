package com.example.core.builder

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
import java.util.zip.ZipInputStream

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
        appendLine(
            if (isValid) "Validation PASSED (${passedChecks.size} checks ok, ${warnings.size} warnings)."
            else "Validation FAILED (${errors.size} errors)."
        )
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
 *
 * Lives under `core/builder` (not `core/build`) so snapshot/sync filters
 * that ignore folders named `build/` never remove this source file.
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
                "Use 'Generate CI Workflow' to compile real Debug APKs on GitHub Actions, " +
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
            else warnings.add("Root build.gradle.kts not found")

            val appGradle = File(root, "app/build.gradle.kts").takeIf { it.exists() }
                ?: File(root, "app/build.gradle").takeIf { it.exists() }
            if (appGradle != null) {
                passed.add("app/${appGradle.name} found")
                val content = runCatching { appGradle.readText() }.getOrDefault("")
                if (expectedPackage.isNotBlank() && content.contains(expectedPackage)) {
                    passed.add("Package ID '$expectedPackage' referenced in app module")
                }
            } else {
                errors.add("Missing app/build.gradle.kts / app/build.gradle")
            }

            val manifest = File(root, "app/src/main/AndroidManifest.xml")
            if (manifest.exists()) {
                passed.add("AndroidManifest.xml found")
                val xml = runCatching { manifest.readText() }.getOrDefault("")
                if (xml.contains("<manifest")) passed.add("Manifest root tag valid")
                else errors.add("AndroidManifest.xml missing <manifest> root tag")
            } else {
                errors.add("Missing app/src/main/AndroidManifest.xml")
            }

            val wrapperProps = File(root, "gradle/wrapper/gradle-wrapper.properties")
            if (wrapperProps.exists()) passed.add("gradle-wrapper.properties found")
            else warnings.add("gradle/wrapper/gradle-wrapper.properties missing (CI will install or require wrapper)")

            ProjectValidationResult(
                isValid = errors.isEmpty(),
                projectKind = "ANDROID_GRADLE",
                passedChecks = passed,
                warnings = warnings,
                errors = errors
            )
        }

    suspend fun generateGitHubActionsWorkflow(
        projectId: String,
        projectName: String,
        packageName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val root = fileManager.getProjectRoot(projectId)
            val workflowDir = File(root, ".github/workflows").apply { mkdirs() }
            val workflowFile = File(workflowDir, "android-build.yml")
            val safeName = projectName.replace(Regex("[^A-Za-z0-9_-]"), "-").trim('-').ifBlank { "android-app" }
            val yaml = """
                name: Android Debug APK Build ($safeName)

                on:
                  push:
                    branches: [ "main" ]
                  workflow_dispatch:

                permissions:
                  contents: read

                jobs:
                  build-debug-apk:
                    runs-on: ubuntu-latest
                    steps:
                      - name: Checkout repository
                        uses: actions/checkout@v4

                      - name: Set up JDK 21
                        uses: actions/setup-java@v4
                        with:
                          distribution: 'temurin'
                          java-version: '21'
                          cache: 'gradle'

                      - name: Set up Android SDK
                        uses: android-actions/setup-android@v4

                      - name: Grant execute permission for gradlew
                        run: chmod +x gradlew

                      - name: Run unit tests
                        run: ./gradlew :app:testDebugUnitTest --stacktrace --no-daemon

                      - name: Build Debug APK
                        run: ./gradlew :app:assembleDebug --stacktrace --no-daemon

                      - name: Verify APK output
                        run: test -s app/build/outputs/apk/debug/app-debug.apk

                      - name: Upload Debug APK
                        uses: actions/upload-artifact@v4
                        with:
                          name: ${safeName}-debug-b${'$'}{{ github.run_number }}
                          path: app/build/outputs/apk/debug/app-debug.apk
                          retention-days: 30
            """.trimIndent()
            workflowFile.writeText(yaml, Charsets.UTF_8)

            val docsFile = File(root, "RELEASE_SIGNING.md")
            docsFile.writeText(
                """
                # Signing & CI Notes for $projectName

                Package ID: `$packageName`

                - Debug builds generated by GitHub Actions use either a `DEBUG_KEYSTORE_BASE64` secret or a temporary ephemeral debug keystore.
                - Never commit `.jks`, `.keystore`, `local.properties`, or API keys to version control.
                - Download built APKs from **GitHub Actions → Workflow Run → Artifacts**.
                """.trimIndent(),
                Charsets.UTF_8
            )
            workflowFile
        }
    }

    suspend fun importVerifyAndSaveApkToDownloads(
        inputStream: InputStream,
        requestedFileName: String
    ): Result<SavedApkResult> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "verify_${System.currentTimeMillis()}.apk")
        try {
            inputStream.use { ins ->
                tempFile.outputStream().use { outs -> ins.copyTo(outs) }
            }
            if (!tempFile.exists() || tempFile.length() < 100L) {
                return@withContext Result.failure(IllegalArgumentException("File is empty or too small to be a valid APK."))
            }

            // Basic ZIP/APK structural verification
            var hasManifest = false
            runCatching {
                ZipInputStream(tempFile.inputStream().buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name == "AndroidManifest.xml") {
                            hasManifest = true
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
            }
            if (!hasManifest) {
                return@withContext Result.failure(IllegalArgumentException("Selected file does not contain AndroidManifest.xml (not a valid APK)."))
            }

            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageArchiveInfo(
                        tempFile.absolutePath,
                        PackageManager.PackageInfoFlags.of(0)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageArchiveInfo(tempFile.absolutePath, 0)
                }
            }.getOrNull()

            val cleanName = requestedFileName
                .substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
                .ifBlank { "MayaApp-debug.apk" }

            val relativeDir = "${Environment.DIRECTORY_DOWNLOADS}/MayaProjects"
            val savedUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, relativeDir)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("MediaStore could not create APK entry in Downloads/MayaProjects/."))
                resolver.openOutputStream(uri)?.use { outs ->
                    tempFile.inputStream().use { ins -> ins.copyTo(outs) }
                } ?: return@withContext Result.failure(IllegalStateException("Failed to open output stream for Downloads entry."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                @Suppress("DEPRECATION")
                val targetDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "MayaProjects")
                targetDir.mkdirs()
                val dest = File(targetDir, cleanName)
                tempFile.copyTo(dest, overwrite = true)
                Uri.fromFile(dest)
            }

            val vCode = pkgInfo?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode
                else {
                    @Suppress("DEPRECATION")
                    it.versionCode.toLong()
                }
            }

            Result.success(
                SavedApkResult(
                    displayName = cleanName,
                    uriString = savedUri.toString(),
                    relativePath = "$relativeDir/$cleanName",
                    sizeBytes = tempFile.length(),
                    packageName = pkgInfo?.packageName,
                    versionName = pkgInfo?.versionName,
                    versionCode = vCode
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempFile.delete() }
        }
    }
}
