package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.prefs.AppPreferences
import com.example.ui.navigation.MayaRoutes
import com.example.ui.state.StorageBreakdown
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    storage: StorageBreakdown,
    isApiConnected: Boolean,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onPreferBluetoothChange: (Boolean) -> Unit,
    onEditorPrefsChange: (fontSizeSp: Float, wordWrap: Boolean, autoBackup: Boolean) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current

    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else true
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Theme
                        SettingsCard(icon = Icons.Outlined.Palette, title = "Theme & Appearance") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StudioThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onSelectTheme(mode) },
                                        label = { Text(mode.label.substringBefore(' ')) },
                                        modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                preferences.themeMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // 2. Voice Speed & Bluetooth
                        SettingsCard(icon = Icons.Outlined.GraphicEq, title = "Voice Speed & Audio Routing") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Playback Speed", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${String.format("%.1f", preferences.voiceSpeed)}x",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = preferences.voiceSpeed,
                                onValueChange = onVoiceSpeedChange,
                                valueRange = 0.6f..2.0f,
                                modifier = Modifier.testTag("settings_voice_speed_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Prefer Bluetooth Audio", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Route Gemini Live voice to connected headset/earbuds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.preferBluetoothAudio,
                                    onCheckedChange = onPreferBluetoothChange,
                                    modifier = Modifier.testTag("settings_bluetooth_switch")
                                )
                            }
                        }

                        // 3. Coding Workspace Settings
                        SettingsCard(icon = Icons.Outlined.Code, title = "Coding Workspace") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Editor Font Size", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${preferences.editorFontSizeSp.roundToInt()} sp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = preferences.editorFontSizeSp,
                                onValueChange = { onEditorPrefsChange(it, preferences.editorWordWrap, preferences.autoBackupBeforeAiEdit) },
                                valueRange = 10f..22f,
                                modifier = Modifier.testTag("settings_editor_font_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Word Wrap", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = preferences.editorWordWrap,
                                    onCheckedChange = { onEditorPrefsChange(preferences.editorFontSizeSp, it, preferences.autoBackupBeforeAiEdit) },
                                    modifier = Modifier.testTag("settings_word_wrap_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-Backup Before AI Edits", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Save snapshot in .maya_backups/ before applying code changes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.autoBackupBeforeAiEdit,
                                    onCheckedChange = { onEditorPrefsChange(preferences.editorFontSizeSp, preferences.editorWordWrap, it) },
                                    modifier = Modifier.testTag("settings_auto_backup_switch")
                                )
                            }
                        }

                        // 4. Permissions Status
                        SettingsCard(icon = Icons.Outlined.Security, title = "Permissions") {
                            PermissionStatusRow("Microphone (Live Voice)", micGranted)
                            PermissionStatusRow("Bluetooth Connect", btGranted)
                            PermissionStatusRow("Notifications (Screen Share FGS)", notifGranted)
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.testTag("open_app_permissions_button")
                            ) {
                                Text("Open Android App Permissions")
                            }
                        }

                        // Navigation Links for remaining sections
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, studioColors.border)
                        ) {
                            Column {
                                SettingsLinkRow(
                                    icon = Icons.Outlined.Key,
                                    title = "Gemini API Settings",
                                    subtitle = if (isApiConnected) "Key saved (${preferences.apiKeyMasked})" else "Not configured",
                                    tag = "settings_link_api",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_API_SETUP) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.SmartToy,
                                    title = "Model Settings",
                                    subtitle = "Chat: ${preferences.selectedChatModel} • Live: ${preferences.selectedLiveModel.ifBlank { "Unverified" }}",
                                    tag = "settings_link_models",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_PROFILE) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.History,
                                    title = "History & Projects",
                                    subtitle = "Search, rename, archive & restore",
                                    tag = "settings_link_history",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_HISTORY) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.ScreenShare,
                                    title = "Screen Sharing",
                                    subtitle = "Explicit MediaProjection session & consent",
                                    tag = "settings_link_screenshare",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_SCREEN_SHARE) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.Storage,
                                    title = "Storage & Downloads",
                                    subtitle = "${formatSize(storage.totalBytes)} local usage • APK verifier",
                                    tag = "settings_link_storage",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_DOWNLOADS) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.Person,
                                    title = "Profile & Cloud Sync",
                                    subtitle = preferences.profile.displayName,
                                    tag = "settings_link_profile",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_PROFILE) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.PrivacyTip,
                                    title = "Privacy & Data Controls",
                                    subtitle = "Keystore security, disclosures & API data flow",
                                    tag = "settings_link_privacy",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_PRIVACY) }
                                )
                                HorizontalDivider(color = studioColors.borderSubtle)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.Info,
                                    title = "About Maya AI Studio",
                                    subtitle = "Version 1.0 • Build capabilities & limits",
                                    tag = "settings_link_about",
                                    onClick = { onNavigate(MayaRoutes.ROUTE_ABOUT) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    val studioColors = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            if (granted) "Granted" else "Not granted",
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) studioColors.success else studioColors.warning
        )
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
