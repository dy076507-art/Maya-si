package com.example.core.workspace

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class WorkspaceNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val depth: Int,
    val extension: String
)

data class ContentSearchHit(
    val relativePath: String,
    val lineNumber: Int,
    val linePreview: String
)

data class AiFileProposal(
    val relativePath: String,
    val action: String, // "CREATE" | "MODIFY" | "DELETE"
    val content: String,
    val explanation: String
)

/**
 * Manages real files inside app-private storage (filesDir/maya_projects/{projectId}/).
 * Enforces strict canonical path confinement to prevent directory traversal.
 */
class WorkspaceFileManager(private val context: Context) {

    val projectsRoot: File
        get() = File(context.filesDir, "maya_projects").apply { mkdirs() }

    val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    fun getProjectRoot(projectId: String): File {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
        return File(projectsRoot, safeId).apply { mkdirs() }
    }

    fun resolveSafe(projectRoot: File, relativePath: String): File {
        val cleaned = relativePath.trim().trimStart('/').replace('\\', '/')
        val rootCanonical = projectRoot.canonicalFile
        val target = if (cleaned.isEmpty() || cleaned == ".") rootCanonical else File(rootCanonical, cleaned).canonicalFile
        val rootPath = rootCanonical.path
        if (target.path != rootPath && !target.path.startsWith("$rootPath${File.separator}")) {
            throw SecurityException("Path escapes project workspace: $relativePath")
        }
        return target
    }

    suspend fun seedStarterProject(
        projectId: String,
        projectName: String,
        packageName: String,
        projectType: String
    ): File = withContext(Dispatchers.IO) {
        val root = getProjectRoot(projectId)
        val safePkg = packageName.trim().ifBlank { "com.maya.starter" }
        val pkgPath = safePkg.replace('.', '/')

        if (projectType == "WEB_PREVIEW") {
            writeInternal(root, "index.html", """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$projectName</title>
                  <link rel="stylesheet" href="styles.css" />
                </head>
                <body>
                  <main class="shell">
                    <div class="badge">LIVE WEBVIEW PREVIEW</div>
                    <h1>$projectName</h1>
                    <p>Edit <code>index.html</code>, <code>styles.css</code>, or <code>app.js</code> in Maya Coding Workspace and reload this preview.</p>
                    <div class="card">
                      <div class="counter-label">Interactive Counter</div>
                      <div id="count" class="count">0</div>
                      <div class="row">
                        <button id="dec" type="button">−</button>
                        <button id="reset" type="button" class="ghost">Reset</button>
                        <button id="inc" type="button" class="primary">+</button>
                      </div>
                    </div>
                  </main>
                  <script src="app.js"></script>
                </body>
                </html>
            """.trimIndent())
            writeInternal(root, "styles.css", """
                :root {
                  --bg: #07090f;
                  --card: #0f1420;
                  --cyan: #22d3ee;
                  --violet: #a78bfa;
                  --text: #f1f5f9;
                  --muted: #94a3b8;
                }
                * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
                body {
                  margin: 0; min-height: 100vh; display: grid; place-items: center;
                  background: radial-gradient(circle at 20% 20%, #0d2130, var(--bg) 60%);
                  color: var(--text); padding: 20px;
                }
                .shell { width: 100%; max-width: 360px; text-align: center; }
                .badge {
                  display: inline-block; font-size: 11px; letter-spacing: 0.14em;
                  padding: 6px 12px; border-radius: 999px; color: var(--cyan);
                  border: 1px solid rgba(34, 211, 238, 0.35); margin-bottom: 14px;
                }
                h1 { margin: 0 0 10px; font-size: 26px; }
                p { margin: 0 0 22px; color: var(--muted); font-size: 14px; line-height: 1.5; }
                code { color: var(--violet); background: rgba(167,139,250,0.12); padding: 2px 6px; border-radius: 6px; }
                .card {
                  background: var(--card); border: 1px solid #222d42; border-radius: 20px;
                  padding: 22px; box-shadow: 0 18px 40px rgba(0,0,0,0.45);
                }
                .counter-label { font-size: 12px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.1em; }
                .count { font-size: 56px; font-weight: 700; margin: 12px 0 18px; color: var(--cyan); }
                .row { display: flex; gap: 10px; justify-content: center; }
                button {
                  min-height: 46px; min-width: 64px; border-radius: 12px; border: 1px solid #222d42;
                  background: #151c2c; color: var(--text); font-size: 18px; font-weight: 600; cursor: pointer;
                }
                button.primary { background: var(--cyan); color: #04141a; border-color: var(--cyan); }
                button.ghost { font-size: 14px; padding: 0 16px; color: var(--muted); }
                button:active { transform: scale(0.96); }
            """.trimIndent())
            writeInternal(root, "app.js", """
                let count = 0;
                const el = document.getElementById('count');
                const render = () => { el.textContent = String(count); };
                document.getElementById('inc').addEventListener('click', () => { count += 1; render(); });
                document.getElementById('dec').addEventListener('click', () => { count -= 1; render(); });
                document.getElementById('reset').addEventListener('click', () => { count = 0; render(); });
            """.trimIndent())
            writeInternal(root, "README.md", "# $projectName\n\nWeb preview project created in Maya AI Studio.\n")
        } else {
            writeInternal(root, "settings.gradle.kts", """
                pluginManagement {
                    repositories {
                        google()
                        mavenCentral()
                        gradlePluginPortal()
                    }
                }
                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories {
                        google()
                        mavenCentral()
                    }
                }
                rootProject.name = "$projectName"
                include(":app")
            """.trimIndent())
            writeInternal(root, "build.gradle.kts", """
                plugins {
                    id("com.android.application") version "8.7.2" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
                }
            """.trimIndent())
            writeInternal(root, "app/build.gradle.kts", """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                    id("org.jetbrains.kotlin.plugin.compose")
                }
                android {
                    namespace = "$safePkg"
                    compileSdk = 35
                    defaultConfig {
                        applicationId = "$safePkg"
                        minSdk = 24
                        targetSdk = 35
                        versionCode = 1
                        versionName = "1.0"
                    }
                    buildFeatures { compose = true }
                }
                dependencies {
                    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
                    implementation("androidx.activity:activity-compose:1.9.3")
                    implementation("androidx.compose.material3:material3")
                    implementation("androidx.compose.ui:ui")
                }
            """.trimIndent())
            writeInternal(root, "app/src/main/AndroidManifest.xml", """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <application
                        android:label="$projectName"
                        android:theme="@android:style/Theme.Material.NoActionBar">
                        <activity
                            android:name=".MainActivity"
                            android:exported="true">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
            """.trimIndent())
            writeInternal(root, "app/src/main/java/$pkgPath/MainActivity.kt", """
                package $safePkg

                import android.os.Bundle
                import androidx.activity.ComponentActivity
                import androidx.activity.compose.setContent
                import androidx.compose.foundation.layout.*
                import androidx.compose.material3.*
                import androidx.compose.runtime.*
                import androidx.compose.ui.Alignment
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.unit.dp

                class MainActivity : ComponentActivity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContent {
                            MaterialTheme(colorScheme = darkColorScheme()) {
                                Surface(modifier = Modifier.fillMaxSize()) {
                                    var count by remember { mutableIntStateOf(0) }
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("$projectName", style = MaterialTheme.typography.headlineMedium)
                                        Spacer(Modifier.height(12.dp))
                                        Text("Count: ${'$'}count", style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(16.dp))
                                        Button(onClick = { count++ }) {
                                            Text("Increment")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            """.trimIndent())
            writeInternal(root, "app/src/main/res/values/strings.xml", """
                <resources>
                    <string name="app_name">$projectName</string>
                </resources>
            """.trimIndent())
            writeInternal(root, "README.md", "# $projectName\n\nPackage: `$safePkg`\n\nGenerated inside Maya AI Studio. Use **Terminal -> Generate CI Workflow** to compile a real Debug/Release APK on GitHub Actions.\n")
        }
        root
    }

    private fun writeInternal(root: File, relativePath: String, content: String) {
        val file = resolveSafe(root, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
    }

    suspend fun listTree(projectId: String, includeHidden: Boolean = false): List<WorkspaceNode> = withContext(Dispatchers.IO) {
        val root = getProjectRoot(projectId).canonicalFile
        val nodes = mutableListOf<WorkspaceNode>()
        fun walk(dir: File, depth: Int) {
            val children = dir.listFiles()?.sortedWith(
                compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() }
            ) ?: return
            for (child in children) {
                if (!includeHidden && child.name == ".maya_backups") continue
                val rel = child.canonicalFile.relativeTo(root).path.replace(File.separatorChar, '/')
                nodes.add(
                    WorkspaceNode(
                        name = child.name,
                        relativePath = rel,
                        isDirectory = child.isDirectory,
                        sizeBytes = if (child.isFile) child.length() else 0L,
                        depth = depth,
                        extension = if (child.isFile) child.extension.lowercase() else ""
                    )
                )
                if (child.isDirectory) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(root, 0)
        nodes
    }

    suspend fun readFile(projectId: String, relativePath: String, maxChars: Int = 250_000): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val file = resolveSafe(root, relativePath)
            require(file.exists() && file.isFile) { "File not found: $relativePath" }
            if (file.length() > maxChars.toLong() * 2L) {
                file.reader(Charsets.UTF_8).use { reader ->
                    val buf = CharArray(maxChars)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) + "\n\n// ... truncated (file exceeds ${maxChars} chars) ..." else ""
                }
            } else {
                file.readText(Charsets.UTF_8)
            }
        }
    }

    suspend fun writeFile(
        projectId: String,
        relativePath: String,
        content: String,
        createBackup: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val file = resolveSafe(root, relativePath)
            if (createBackup && file.exists() && file.isFile) {
                val backupFile = resolveSafe(root, ".maya_backups/${System.currentTimeMillis()}_${file.name}")
                backupFile.parentFile?.mkdirs()
                file.copyTo(backupFile, overwrite = true)
            }
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            file
        }
    }

    suspend fun writeBinaryFile(projectId: String, relativePath: String, bytes: ByteArray): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val file = resolveSafe(root, relativePath)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            file
        }
    }

    suspend fun createFolder(projectId: String, relativePath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val dir = resolveSafe(root, relativePath)
            if (!dir.exists() && !dir.mkdirs()) {
                throw IllegalStateException("Could not create folder: $relativePath")
            }
            dir
        }
    }

    suspend fun renameOrMove(projectId: String, fromRel: String, toRel: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val src = resolveSafe(root, fromRel)
            val dst = resolveSafe(root, toRel)
            require(src.exists()) { "Source does not exist: $fromRel" }
            require(!dst.exists()) { "Destination already exists: $toRel" }
            dst.parentFile?.mkdirs()
            if (!src.renameTo(dst)) {
                src.copyRecursively(dst, overwrite = false)
                src.deleteRecursively()
            }
        }
    }

    suspend fun copyEntry(projectId: String, fromRel: String, toRel: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val src = resolveSafe(root, fromRel)
            val dst = resolveSafe(root, toRel)
            require(src.exists()) { "Source does not exist: $fromRel" }
            dst.parentFile?.mkdirs()
            if (src.isDirectory) {
                src.copyRecursively(dst, overwrite = false)
            } else {
                src.copyTo(dst, overwrite = false)
            }
            Unit
        }
    }

    suspend fun deleteEntry(projectId: String, relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = getProjectRoot(projectId)
            val target = resolveSafe(root, relativePath)
            require(target.canonicalPath != root.canonicalPath) { "Cannot delete project root directory." }
            require(target.exists()) { "Path not found: $relativePath" }
            target.deleteRecursively()
            Unit
        }
    }

    suspend fun duplicateProjectFiles(sourceProjectId: String, targetProjectId: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = getProjectRoot(sourceProjectId)
            val dst = getProjectRoot(targetProjectId)
            src.copyRecursively(dst, overwrite = true)
            dst
        }
    }

    suspend fun deleteProjectFiles(projectId: String) = withContext(Dispatchers.IO) {
        val dir = getProjectRoot(projectId)
        if (dir.exists()) dir.deleteRecursively()
    }

    suspend fun searchInFiles(projectId: String, query: String): List<ContentSearchHit> = withContext(Dispatchers.IO) {
        val needle = query.trim()
        if (needle.isEmpty()) return@withContext emptyList()
        val root = getProjectRoot(projectId).canonicalFile
        val hits = mutableListOf<ContentSearchHit>()
        val textExtensions = setOf(
            "kt", "kts", "java", "xml", "json", "html", "css", "js", "ts", "md", "txt", "gradle", "properties", "yml", "yaml", "pro"
        )
        root.walkTopDown()
            .filter { it.isFile && !it.path.contains(".maya_backups") && it.extension.lowercase() in textExtensions && it.length() < 512_000 }
            .forEach { file ->
                if (hits.size >= 150) return@forEach
                val rel = file.canonicalFile.relativeTo(root).path.replace(File.separatorChar, '/')
                runCatching {
                    file.useLines(Charsets.UTF_8) { lines ->
                        lines.forEachIndexed { idx, line ->
                            if (hits.size < 150 && line.contains(needle, ignoreCase = true)) {
                                hits.add(ContentSearchHit(rel, idx + 1, line.trim().take(120)))
                            }
                        }
                    }
                }
            }
        hits
    }

    suspend fun calculateStorageBytes(dir: File): Long = withContext(Dispatchers.IO) {
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(10)}"
}
