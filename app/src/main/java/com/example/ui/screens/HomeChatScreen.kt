package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.MessageEntity
import com.example.core.prefs.AppPreferences
import com.example.ui.components.MarkdownMessageView
import com.example.ui.navigation.MayaRoutes
import com.example.ui.state.PendingAttachment
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeChatScreen(
    messages: List<MessageEntity>,
    preferences: AppPreferences,
    isApiConnected: Boolean,
    isGenerating: Boolean,
    pendingAttachment: PendingAttachment?,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    onNavigate: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRetryMessage: (MessageEntity) -> Unit,
    onSaveDraft: (String) -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onAttachDocument: (android.net.Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    val listState = rememberLazyListState()
    var composerText by remember { mutableStateOf(preferences.globalDraft) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onAttachImage) }
    )
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onAttachDocument) }
    )

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, studioColors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("hamburger_drawer_button")) {
                        Icon(Icons.Outlined.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                    }
                    Image(
                        painter = painterResource(id = R.drawable.img_maya_logo_fg),
                        contentDescription = stringResource(R.string.cd_maya_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(MayaRoutes.ROUTE_API_SETUP) }
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isApiConnected) studioColors.success else MaterialTheme.colorScheme.error)
                            )
                            Text(
                                text = if (isApiConnected) preferences.selectedChatModel else "Set API key",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // New Chat
                    IconButton(onClick = onNewChat, modifier = Modifier.testTag("new_chat_button")) {
                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_new_chat))
                    }
                    // Small Phone Preview shortcut beside Settings shortcut
                    IconButton(
                        onClick = { onNavigate(MayaRoutes.ROUTE_PREVIEW) },
                        modifier = Modifier.testTag("phone_preview_shortcut")
                    ) {
                        Icon(
                            Icons.Outlined.Smartphone,
                            contentDescription = stringResource(R.string.cd_open_preview),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    // Standalone Settings shortcut opening compact half-screen sheet
                    IconButton(
                        onClick = { showQuickSettings = true },
                        modifier = Modifier.testTag("quick_settings_shortcut")
                    ) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_quick_settings),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    // Three-Dot Menu with all 10 required destinations
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("three_dot_menu_button")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.testTag("three_dot_dropdown")
                        ) {
                            val entries = listOf(
                                Triple(stringResource(R.string.action_new_chat), Icons.Outlined.Add) { onNewChat() },
                                Triple(stringResource(R.string.action_chat_history), Icons.Outlined.History) { onNavigate(MayaRoutes.ROUTE_HISTORY) },
                                Triple(stringResource(R.string.action_coding_workspace), Icons.Outlined.Code) { onNavigate(MayaRoutes.ROUTE_WORKSPACE) },
                                Triple(stringResource(R.string.action_terminal), Icons.Outlined.Terminal) { onNavigate(MayaRoutes.ROUTE_TERMINAL) },
                                Triple(stringResource(R.string.action_share_screen), Icons.Outlined.ScreenShare) { onNavigate(MayaRoutes.ROUTE_SCREEN_SHARE) },
                                Triple(stringResource(R.string.action_settings), Icons.Outlined.Settings) { onNavigate(MayaRoutes.ROUTE_SETTINGS) },
                                Triple(stringResource(R.string.action_voice_settings), Icons.Outlined.Tune) { onNavigate(MayaRoutes.ROUTE_LIVE_VOICE) },
                                Triple(stringResource(R.string.action_share_app), Icons.Outlined.Share) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Check out Maya AI Studio — native Android AI IDE with Gemini Live, Code Editor, ZIP manager, and workspace terminal.")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Maya AI Studio"))
                                },
                                Triple(stringResource(R.string.action_help), Icons.AutoMirrored.Outlined.HelpOutline) { onNavigate(MayaRoutes.ROUTE_HELP) },
                                Triple(stringResource(R.string.action_clear_chat), Icons.Outlined.DeleteSweep) { onClearChat() }
                            )
                            entries.forEach { (label, icon, action) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    onClick = {
                                        menuExpanded = false
                                        action()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                HorizontalDivider(color = studioColors.borderSubtle)
                AnimatedVisibility(visible = pendingAttachment != null) {
                    pendingAttachment?.let { att ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (att.base64Data != null) Icons.Outlined.Image else Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    att.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 220.dp)
                                )
                                IconButton(onClick = onClearAttachment) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            modifier = Modifier.testTag("attach_button")
                        ) {
                            Icon(Icons.Outlined.AttachFile, contentDescription = stringResource(R.string.cd_attach_file))
                        }
                        DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Attach Image (Photo Picker)") },
                                leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                                onClick = {
                                    showAttachMenu = false
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Attach Code / Text File") },
                                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                onClick = {
                                    showAttachMenu = false
                                    docPicker.launch(arrayOf("text/*", "application/json", "application/xml"))
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = composerText,
                        onValueChange = {
                            composerText = it
                            onSaveDraft(it)
                        },
                        placeholder = {
                            Text(
                                if (isApiConnected) "Ask Maya to build, debug, or explain…" else "Configure API key to chat…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = studioColors.border,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_composer_input")
                    )

                    IconButton(
                        onClick = { onNavigate(MayaRoutes.ROUTE_LIVE_VOICE) },
                        modifier = Modifier.testTag("voice_input_button")
                    ) {
                        Icon(
                            Icons.Outlined.GraphicEq,
                            contentDescription = stringResource(R.string.cd_start_voice),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (isGenerating) {
                        Surface(
                            onClick = onStopGeneration,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("stop_generation_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_generation),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                val txt = composerText
                                if (txt.isNotBlank() || pendingAttachment != null) {
                                    if (!isApiConnected) {
                                        onNavigate(MayaRoutes.ROUTE_API_SETUP)
                                    } else {
                                        composerText = ""
                                        onSendMessage(txt)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_message_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (messages.isEmpty()) {
            EmptyChatWelcome(
                isApiConnected = isApiConnected,
                modelId = preferences.selectedChatModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onAction = { prompt ->
                    if (!isApiConnected) onNavigate(MayaRoutes.ROUTE_API_SETUP)
                    else onSendMessage(prompt)
                },
                onOpenApiSetup = { onNavigate(MayaRoutes.ROUTE_API_SETUP) },
                onOpenWorkspace = { onNavigate(MayaRoutes.ROUTE_WORKSPACE) },
                onOpenTerminal = { onNavigate(MayaRoutes.ROUTE_TERMINAL) },
                onOpenVoice = { onNavigate(MayaRoutes.ROUTE_LIVE_VOICE) }
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onCopy = {
                            onNotify("Message copied")
                        },
                        onRetry = { onRetryMessage(msg) }
                    )
                }
            }
        }
    }

    if (showQuickSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showQuickSettings = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Quick Settings", style = MaterialTheme.typography.titleLarge)
                Text("Theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioThemeMode.entries.forEach { mode ->
                        val selected = mode == preferences.themeMode
                        Surface(
                            onClick = { onSelectTheme(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else studioColors.border
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = mode.label.substringBefore(' '),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                HorizontalDivider(color = studioColors.borderSubtle)
                val shortcuts = listOf(
                    Triple("Gemini API Settings", Icons.Outlined.Key, MayaRoutes.ROUTE_API_SETUP),
                    Triple("Voice & Live Settings", Icons.Outlined.GraphicEq, MayaRoutes.ROUTE_LIVE_VOICE),
                    Triple("Profile & Models", Icons.Outlined.Person, MayaRoutes.ROUTE_PROFILE),
                    Triple("Storage & APKs", Icons.Outlined.Storage, MayaRoutes.ROUTE_DOWNLOADS),
                    Triple("Open Full Settings", Icons.Outlined.Settings, MayaRoutes.ROUTE_SETTINGS)
                )
                shortcuts.forEach { (label, icon, route) ->
                    Surface(
                        onClick = {
                            showQuickSettings = false
                            onNavigate(route)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatWelcome(
    isApiConnected: Boolean,
    modelId: String,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
    onOpenApiSetup: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenVoice: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Column(
        modifier = modifier
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, studioColors.border),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_maya_logo_fg),
                        contentDescription = stringResource(R.string.cd_maya_logo),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text("Maya AI Studio", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (isApiConnected) "Ready · $modelId" else "Connect your Gemini API key to start",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isApiConnected) studioColors.success else studioColors.warning
                        )
                    }
                }

                if (!isApiConnected) {
                    Surface(
                        onClick = onOpenApiSetup,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Configure & Test Gemini API Key", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickLaunchTile("Workspace", Icons.Outlined.Code, Modifier.weight(1f), onOpenWorkspace)
                    QuickLaunchTile("Terminal", Icons.Outlined.Terminal, Modifier.weight(1f), onOpenTerminal)
                    QuickLaunchTile("Live Voice", Icons.Outlined.GraphicEq, Modifier.weight(1f), onOpenVoice)
                }

                val starters = listOf(
                    "Design a Jetpack Compose habit tracker screen with Material 3",
                    "Explain how Android Keystore AES-GCM protects API keys",
                    "Write a Kotlin coroutine Flow retry helper with exponential backoff"
                )
                starters.forEach { prompt ->
                    Surface(
                        onClick = { onAction(prompt) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, studioColors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickLaunchTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, LocalStudioColors.current.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    onCopy: () -> Unit,
    onRetry: () -> Unit
) {
    val isUser = message.role == "user"
    val isError = message.status == "ERROR"
    val clipboard = LocalClipboardManager.current
    val studioColors = LocalStudioColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isError -> MaterialTheme.colorScheme.errorContainer
                isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                when {
                    isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else -> studioColors.border
                }
            ),
            modifier = Modifier.widthIn(max = if (isUser) 320.dp else 560.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (message.attachmentsSummary.isNotBlank()) {
                    Text(
                        message.attachmentsSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isError && !message.errorCategory.isNullOrBlank()) {
                    Text(
                        message.errorCategory,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (message.status == "STREAMING" && message.text.isBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Maya is thinking…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (isUser) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    MarkdownMessageView(
                        text = message.text,
                        textColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!isUser && message.status != "STREAMING") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (message.status == "STOPPED") "Stopped" else message.modelId,
                            style = MaterialTheme.typography.labelSmall,
                            color = studioColors.mutedText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.text))
                                onCopy()
                            },
                            modifier = Modifier.testTag("copy_message_button")
                        ) {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_message),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isError || message.status == "STOPPED") {
                            TextButton(onClick = onRetry, modifier = Modifier.testTag("retry_message_button")) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }
}
