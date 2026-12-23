package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val studioColors = LocalStudioColors.current
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("About Maya AI Studio", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, studioColors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_maya_logo_fg),
                            contentDescription = stringResource(R.string.cd_maya_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                        Text("Maya AI Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Version 1.0 • Native Android (Kotlin + Jetpack Compose)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                InfoCard(
                    title = "What Maya Does",
                    body = "Combines bring-your-own-key Gemini REST/SSE chat, real-time Gemini Live API voice sessions (16kHz PCM in / 24kHz out), " +
                        "a local coding workspace with multi-tab editor & ZIP import/export, a sandboxed workspace shell, " +
                        "a GitHub Actions APK CI workflow generator, MediaStore APK verification, and an interactive WebView phone preview."
                )
                InfoCard(
                    title = "Honest Platform Boundaries",
                    body = "Android's app sandbox does not ship JDK 17, Gradle, or the Android SDK inside a consumer APK. " +
                        "Maya never fakes terminal execution or APK compilation: local shell commands operate strictly inside your project folder, " +
                        "WebView preview executes HTML/CSS/JS web projects (not compiled APKs), and full Android APK builds run via generated GitHub Actions workflows."
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    hasSavedApiKey: Boolean,
    onBack: () -> Unit,
    onRemoveApiKey: () -> Unit,
    onClearExportCache: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Privacy & Security", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                InfoCard(
                    title = "API Key Security (Android Keystore)",
                    body = "Every user supplies their own Gemini API key. Keys are encrypted at rest with AES-256-GCM using Android Keystore inside noBackupFilesDir, " +
                        "excluded from cloud backup and Firestore sync. Keystore reduces casual extraction risk on standard devices, though rooted devices or active malware remain outside app-level guarantees."
                )
                InfoCard(
                    title = "Data Sent to External Services",
                    body = "• Google Gemini API (generativelanguage.googleapis.com): receives prompts, attachments, optional screen frames, and Live Voice audio when you actively send them.\n" +
                        "• Firebase Firestore (Optional): receives only chat metadata, project list metadata, and developer profile preferences if you explicitly sign in with Google and sync. Your API key and raw project source code are never uploaded to Firestore."
                )
                InfoCard(
                    title = "Local Storage & Permissions",
                    body = "• Room database & DataStore stay private in app internal storage.\n" +
                        "• Photo Picker grants zero-permission one-time access to selected images.\n" +
                        "• Screen Sharing uses an explicit Android MediaProjection consent prompt and ongoing notification with a Stop button."
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, studioColors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Local Data Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onClearExportCache,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("privacy_clear_cache_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Export & Temp Cache")
                        }
                        OutlinedButton(
                            onClick = onRemoveApiKey,
                            enabled = hasSavedApiKey,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("privacy_remove_key_button")
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete Stored Gemini API Key")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("help_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Help & Documentation", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HelpSectionCard(
                    icon = Icons.Outlined.Key,
                    title = "1. Getting a Gemini API Key",
                    body = "Open Google AI Studio API Keys, create a key, paste it inside Gemini Live API Setup, tap Test API to verify connectivity and discover models, then tap Save."
                )
                HelpSectionCard(
                    icon = Icons.Outlined.GraphicEq,
                    title = "2. Using Gemini Live Voice",
                    body = "After verifying your key, open Profile & Models → Live Voice and pick a model that supports bidiGenerateContent. Grant microphone access when prompted, then start speaking."
                )
                HelpSectionCard(
                    icon = Icons.Outlined.Build,
                    title = "3. Building Real Android APKs",
                    body = "Open Terminal → Build Engine → Generate GitHub Actions CI Workflow. Push the exported project ZIP to GitHub to run JDK 17 + Gradle APK compilation. Download the resulting APK and verify/save it under Downloads & Storage."
                )
                HelpSectionCard(
                    icon = Icons.Outlined.Security,
                    title = "4. Troubleshooting",
                    body = "• 400 / 401 / 403 errors: Verify your API key is active and has Gemini API enabled.\n" +
                        "• 429 errors: Wait for rate limits to reset or switch to a lighter model like gemini-3.5-flash-lite.\n" +
                        "• No Live models listed: Confirm your API key tier has access to bidiGenerateContent models and tap Refresh."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("help_open_apikey_docs")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Get API Key")
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ai.google.dev/gemini-api/docs/live")))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("help_open_live_docs")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Live API Docs")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    val studioColors = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studioColors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HelpSectionCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    val studioColors = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studioColors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
