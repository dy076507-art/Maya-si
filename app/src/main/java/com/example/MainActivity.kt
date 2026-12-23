package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.voice.LiveSessionStatus
import com.example.ui.navigation.MayaRoutes
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ApiSetupScreen
import com.example.ui.screens.CodingWorkspaceScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeChatScreen
import com.example.ui.screens.LiveVoiceScreen
import com.example.ui.screens.PhonePreviewScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ProfileModelsScreen
import com.example.ui.screens.ScreenShareScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.MayaStudioTheme
import kotlinx.coroutines.launch

private data class NavEntry(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as MayaApplication).container
        setContent {
            val viewModel: StudioViewModel = viewModel(factory = StudioViewModel.Factory(appContainer))
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val apiSetupState by viewModel.apiSetupState.collectAsStateWithLifecycle()
            val messages by viewModel.messages.collectAsStateWithLifecycle()
            val activeChats by viewModel.activeConversations.collectAsStateWithLifecycle()
            val archivedChats by viewModel.archivedConversations.collectAsStateWithLifecycle()
            val activeProjects by viewModel.activeProjects.collectAsStateWithLifecycle()
            val archivedProjects by viewModel.archivedProjects.collectAsStateWithLifecycle()
            val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
            val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
            val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
            val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
            val isRefreshingModels by viewModel.isRefreshingModels.collectAsStateWithLifecycle()
            val modelsError by viewModel.modelsDiscoveryError.collectAsStateWithLifecycle()
            val voiceState by viewModel.liveVoiceEngine.state.collectAsStateWithLifecycle()
            val workspaceTree by viewModel.workspaceTree.collectAsStateWithLifecycle()
            val openTabs by viewModel.openTabs.collectAsStateWithLifecycle()
            val activeTabPath by viewModel.activeTabPath.collectAsStateWithLifecycle()
            val searchHits by viewModel.contentSearchHits.collectAsStateWithLifecycle()
            val aiProposals by viewModel.aiFileProposals.collectAsStateWithLifecycle()
            val isAiCodingBusy by viewModel.isAiCodingBusy.collectAsStateWithLifecycle()
            val terminalHistory by viewModel.terminalHistory.collectAsStateWithLifecycle()
            val buildRecords by viewModel.allBuildRecords.collectAsStateWithLifecycle()
            val terminalRunning by viewModel.terminalRunning.collectAsStateWithLifecycle()
            val toolchainReport by viewModel.lastToolchainReport.collectAsStateWithLifecycle()
            val lastValidation by viewModel.lastValidation.collectAsStateWithLifecycle()
            val savedApks by viewModel.savedApks.collectAsStateWithLifecycle()
            val storageBreakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()
            val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
            val syncStatusMessage by viewModel.syncStatusMessage.collectAsStateWithLifecycle()

            val credentialManager = remember { CredentialManager.create(this) }
            val scope = rememberCoroutineScope()

            // Optional silent Google Sign-In check (never blocks offline use)
            LaunchedEffect(Unit) {
                attemptAutoSignIn(
                    context = this@MainActivity,
                    credentialManager = credentialManager,
                    scope = scope,
                    onAuthSuccess = {},
                    onUnauthenticated = {}
                )
            }

            val isApiConnected = apiSetupState.hasSavedKey
            val activeProject = remember(activeProjects, archivedProjects, activeProjectId) {
                activeProjects.firstOrNull { it.id == activeProjectId }
                    ?: archivedProjects.firstOrNull { it.id == activeProjectId }
            }

            MayaStudioTheme(themeMode = preferences.themeMode) {
                val navController = rememberNavController()
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val snackbarHostState = remember { SnackbarHostState() }
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val startDestination = remember {
                    if (preferences.apiSetupCompleted || apiSetupState.hasSavedKey) {
                        MayaRoutes.ROUTE_CHAT
                    } else {
                        MayaRoutes.ROUTE_API_SETUP
                    }
                }

                // Auto-advance once DataStore loads if a key was already saved
                LaunchedEffect(apiSetupState.hasSavedKey, preferences.apiSetupCompleted) {
                    if (currentRoute == MayaRoutes.ROUTE_API_SETUP &&
                        !apiSetupState.isTesting &&
                        apiSetupState.inputKey.isBlank() &&
                        apiSetupState.hasSavedKey &&
                        navController.previousBackStackEntry == null
                    ) {
                        navController.navigate(MayaRoutes.ROUTE_CHAT) {
                            popUpTo(MayaRoutes.ROUTE_API_SETUP) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }

                LaunchedEffect(toastMessage) {
                    toastMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.consumeToast()
                    }
                }

                fun navigateTo(route: String) {
                    scope.launch { drawerState.close() }
                    if (currentRoute == route) return
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }

                val primaryNavItems = remember {
                    listOf(
                        NavEntry(MayaRoutes.ROUTE_CHAT, "AI Chat", Icons.AutoMirrored.Outlined.Chat, "nav_chat"),
                        NavEntry(MayaRoutes.ROUTE_LIVE_VOICE, "Live Voice", Icons.Outlined.GraphicEq, "nav_live_voice"),
                        NavEntry(MayaRoutes.ROUTE_WORKSPACE, "Workspace", Icons.Outlined.Code, "nav_workspace"),
                        NavEntry(MayaRoutes.ROUTE_TERMINAL, "Terminal", Icons.Outlined.Terminal, "nav_terminal"),
                        NavEntry(MayaRoutes.ROUTE_PREVIEW, "Preview", Icons.Outlined.Smartphone, "nav_preview"),
                        NavEntry(MayaRoutes.ROUTE_HISTORY, "History", Icons.Outlined.History, "nav_history")
                    )
                }
                val secondaryNavItems = remember {
                    listOf(
                        NavEntry(MayaRoutes.ROUTE_DOWNLOADS, "Downloads & APKs", Icons.Outlined.Download, "nav_downloads"),
                        NavEntry(MayaRoutes.ROUTE_SCREEN_SHARE, "Screen Share", Icons.Outlined.ScreenShare, "nav_screen_share"),
                        NavEntry(MayaRoutes.ROUTE_PROFILE, "Profile & Models", Icons.Outlined.Person, "nav_profile"),
                        NavEntry(MayaRoutes.ROUTE_API_SETUP, "Gemini API Setup", Icons.Outlined.Key, "nav_api_setup"),
                        NavEntry(MayaRoutes.ROUTE_SETTINGS, "Settings", Icons.Outlined.Settings, "nav_settings"),
                        NavEntry(MayaRoutes.ROUTE_PRIVACY, "Privacy", Icons.Outlined.PrivacyTip, "nav_privacy"),
                        NavEntry(MayaRoutes.ROUTE_ABOUT, "About Maya", Icons.Outlined.Info, "nav_about"),
                        NavEntry(MayaRoutes.ROUTE_HELP, "Help", Icons.AutoMirrored.Outlined.HelpOutline, "nav_help")
                    )
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isExpanded = maxWidth >= 840.dp

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !isExpanded && currentRoute != MayaRoutes.ROUTE_PREVIEW,
                        drawerContent = {
                            MayaDrawerSheet(
                                currentRoute = currentRoute,
                                isApiConnected = isApiConnected,
                                activeModel = preferences.selectedChatModel,
                                primaryItems = primaryNavItems,
                                secondaryItems = secondaryNavItems,
                                onSelectRoute = ::navigateTo
                            )
                        }
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (isExpanded) {
                                MayaNavigationRail(
                                    currentRoute = currentRoute,
                                    items = primaryNavItems,
                                    onSelectRoute = ::navigateTo
                                )
                            }

                            Scaffold(
                                modifier = Modifier.weight(1f),
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                contentWindowInsets = WindowInsets(0, 0, 0, 0)
                            ) { innerPadding ->
                                NavHost(
                                    navController = navController,
                                    startDestination = startDestination,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    composable(MayaRoutes.ROUTE_API_SETUP) {
                                        ApiSetupScreen(
                                            state = apiSetupState,
                                            showBackButton = navController.previousBackStackEntry != null,
                                            onBack = { navController.popBackStack() },
                                            onKeyChange = viewModel::onApiKeyInputChanged,
                                            onTestKey = viewModel::testApiKey,
                                            onSaveKey = {
                                                viewModel.saveVerifiedApiKey {
                                                    navController.navigate(MayaRoutes.ROUTE_CHAT) {
                                                        popUpTo(MayaRoutes.ROUTE_API_SETUP) { inclusive = true }
                                                        launchSingleTop = true
                                                    }
                                                }
                                            },
                                            onRemoveKey = viewModel::removeApiKey,
                                            onContinueOffline = {
                                                navController.navigate(MayaRoutes.ROUTE_CHAT) {
                                                    popUpTo(MayaRoutes.ROUTE_API_SETUP) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_CHAT) {
                                        HomeChatScreen(
                                            messages = messages,
                                            preferences = preferences,
                                            isApiConnected = isApiConnected,
                                            isGenerating = isGenerating,
                                            pendingAttachment = pendingAttachment,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onNewChat = { viewModel.createNewChat() },
                                            onClearChat = viewModel::clearActiveChat,
                                            onNavigate = ::navigateTo,
                                            onSendMessage = viewModel::sendMessage,
                                            onStopGeneration = viewModel::stopGeneration,
                                            onRetryMessage = viewModel::retryMessage,
                                            onSaveDraft = viewModel::saveDraftForActiveChat,
                                            onAttachImage = { uri -> viewModel.attachImage(this@MainActivity, uri) },
                                            onAttachDocument = { uri -> viewModel.attachTextDocument(this@MainActivity, uri) },
                                            onClearAttachment = viewModel::clearAttachment,
                                            onSelectTheme = viewModel::setThemeMode,
                                            onNotify = viewModel::showToast
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_LIVE_VOICE) {
                                        LiveVoiceScreen(
                                            voiceState = voiceState,
                                            selectedLiveModel = preferences.selectedLiveModel,
                                            voiceSpeed = preferences.voiceSpeed,
                                            isApiConnected = isApiConnected,
                                            onBack = { navController.popBackStack() },
                                            onStart = viewModel::startLiveVoice,
                                            onStop = viewModel::stopLiveVoice,
                                            onToggleMute = viewModel.liveVoiceEngine::toggleMute,
                                            onTogglePause = viewModel.liveVoiceEngine::togglePause,
                                            onInterrupt = viewModel.liveVoiceEngine::interruptSpeaking,
                                            onSendTextTurn = viewModel.liveVoiceEngine::sendTextTurn,
                                            onSpeedChange = viewModel::setVoiceSpeed,
                                            onOpenModels = { navigateTo(MayaRoutes.ROUTE_PROFILE) },
                                            onOpenApiSetup = { navigateTo(MayaRoutes.ROUTE_API_SETUP) }
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_HISTORY) {
                                        HistoryScreen(
                                            activeChats = activeChats,
                                            archivedChats = archivedChats,
                                            activeProjects = activeProjects,
                                            archivedProjects = archivedProjects,
                                            onBack = { navController.popBackStack() },
                                            onNewChat = {
                                                viewModel.createNewChat {
                                                    navigateTo(MayaRoutes.ROUTE_CHAT)
                                                }
                                            },
                                            onOpenChat = { id ->
                                                viewModel.openConversation(id)
                                                navigateTo(MayaRoutes.ROUTE_CHAT)
                                            },
                                            onRenameChat = viewModel::renameConversation,
                                            onArchiveChat = viewModel::setConversationArchived,
                                            onDeleteChat = viewModel::deleteConversation,
                                            onOpenProject = { pid ->
                                                viewModel.selectProject(pid)
                                                navigateTo(MayaRoutes.ROUTE_WORKSPACE)
                                            },
                                            onArchiveProject = viewModel::setProjectArchived,
                                            onDeleteProject = viewModel::deleteProject
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_WORKSPACE) {
                                        CodingWorkspaceScreen(
                                            activeProject = activeProject,
                                            projects = activeProjects + archivedProjects,
                                            tree = workspaceTree,
                                            openTabs = openTabs,
                                            activeTabPath = activeTabPath,
                                            searchHits = searchHits,
                                            aiProposals = aiProposals,
                                            isAiCodingBusy = isAiCodingBusy,
                                            editorFontSizeSp = preferences.editorFontSizeSp,
                                            editorWordWrap = preferences.editorWordWrap,
                                            onBack = { navController.popBackStack() },
                                            onOpenTerminal = { navigateTo(MayaRoutes.ROUTE_TERMINAL) },
                                            onOpenPreview = { navigateTo(MayaRoutes.ROUTE_PREVIEW) },
                                            onSelectProject = viewModel::selectProject,
                                            onCreateProject = viewModel::createProject,
                                            onDuplicateProject = viewModel::duplicateProject,
                                            onArchiveProject = viewModel::setProjectArchived,
                                            onDeleteProject = viewModel::deleteProject,
                                            onOpenFile = viewModel::openFileInTab,
                                            onCloseTab = viewModel::closeTab,
                                            onUpdateContent = viewModel::updateActiveTabContent,
                                            onUndo = viewModel::undoActiveTab,
                                            onRedo = viewModel::redoActiveTab,
                                            onSave = viewModel::saveActiveTab,
                                            onFormat = viewModel::formatActiveTabBasic,
                                            onReplace = viewModel::replaceInActiveTab,
                                            onCreateFile = { path -> viewModel.createWorkspaceFile(path) },
                                            onCreateFolder = viewModel::createWorkspaceFolder,
                                            onRenameEntry = viewModel::renameWorkspaceEntry,
                                            onCopyEntry = viewModel::copyWorkspaceEntry,
                                            onDeleteEntry = viewModel::deleteWorkspaceEntry,
                                            onImportAssetBytes = viewModel::importBinaryAsset,
                                            onSearchCode = viewModel::searchCodeInProject,
                                            onRequestAiEdit = viewModel::requestAiCodeEdit,
                                            onApplyProposal = viewModel::applyAiProposal,
                                            onDismissProposals = viewModel::dismissAiProposals,
                                            onExportZip = viewModel::exportActiveProjectZip,
                                            onImportZip = viewModel::importZipAsNewProject,
                                            onNotify = viewModel::showToast
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_TERMINAL) {
                                        TerminalScreen(
                                            activeProject = activeProject,
                                            history = terminalHistory,
                                            buildRecords = buildRecords,
                                            isRunning = terminalRunning,
                                            toolchainReport = toolchainReport,
                                            validationResult = lastValidation,
                                            onBack = { navController.popBackStack() },
                                            onRunCommand = viewModel::runTerminalCommand,
                                            onStopProcess = viewModel::stopTerminalProcess,
                                            onClearOutput = viewModel::clearTerminalOutput,
                                            onValidateProject = viewModel::runProjectValidation,
                                            onGenerateCiWorkflow = viewModel::generateCiWorkflow,
                                            onOpenDownloads = { navigateTo(MayaRoutes.ROUTE_DOWNLOADS) }
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_PREVIEW) {
                                        PhonePreviewScreen(
                                            activeProject = activeProject,
                                            onLoadPreviewHtml = viewModel::buildPreviewHtmlForActiveProject,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_DOWNLOADS) {
                                        DownloadsScreen(
                                            savedApks = savedApks,
                                            storage = storageBreakdown,
                                            onBack = { navController.popBackStack() },
                                            onImportApk = viewModel::importAndSaveApkToDownloads,
                                            onClearCache = viewModel::clearExportCache
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_PROFILE) {
                                        ProfileModelsScreen(
                                            preferences = preferences,
                                            availableModels = availableModels,
                                            isApiConnected = isApiConnected,
                                            isRefreshingModels = isRefreshingModels,
                                            modelsError = modelsError,
                                            syncStatusMessage = syncStatusMessage,
                                            onBack = { navController.popBackStack() },
                                            onSaveProfile = viewModel::saveProfile,
                                            onRefreshModels = viewModel::refreshModels,
                                            onSelectChatModel = viewModel::selectChatModel,
                                            onSelectLiveModel = viewModel::selectLiveModel,
                                            onSyncCloudNow = viewModel::syncAllToCloud,
                                            onOpenApiSetup = { navigateTo(MayaRoutes.ROUTE_API_SETUP) },
                                            onNotify = viewModel::showToast
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_SETTINGS) {
                                        SettingsScreen(
                                            preferences = preferences,
                                            storage = storageBreakdown,
                                            isApiConnected = isApiConnected,
                                            onBack = { navController.popBackStack() },
                                            onNavigate = ::navigateTo,
                                            onSelectTheme = viewModel::setThemeMode,
                                            onVoiceSpeedChange = viewModel::setVoiceSpeed,
                                            onPreferBluetoothChange = viewModel::setPreferBluetooth,
                                            onEditorPrefsChange = viewModel::setEditorPrefs
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_SCREEN_SHARE) {
                                        ScreenShareScreen(
                                            isLiveVoiceActive = voiceState.status == LiveSessionStatus.LISTENING ||
                                                voiceState.status == LiveSessionStatus.SPEAKING,
                                            onBack = { navController.popBackStack() },
                                            onSendFrameToChat = { prompt, bytes ->
                                                viewModel.sendMessage(prompt, screenFrameJpeg = bytes)
                                                navigateTo(MayaRoutes.ROUTE_CHAT)
                                            },
                                            onSendFrameToLiveVoice = { bytes ->
                                                viewModel.liveVoiceEngine.sendScreenFrame(bytes)
                                            },
                                            onNotify = viewModel::showToast
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_ABOUT) {
                                        AboutScreen(onBack = { navController.popBackStack() })
                                    }

                                    composable(MayaRoutes.ROUTE_PRIVACY) {
                                        PrivacyScreen(
                                            hasSavedApiKey = apiSetupState.hasSavedKey,
                                            onBack = { navController.popBackStack() },
                                            onRemoveApiKey = viewModel::removeApiKey,
                                            onClearExportCache = viewModel::clearExportCache
                                        )
                                    }

                                    composable(MayaRoutes.ROUTE_HELP) {
                                        HelpScreen(onBack = { navController.popBackStack() })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MayaDrawerSheet(
    currentRoute: String?,
    isApiConnected: Boolean,
    activeModel: String,
    primaryItems: List<NavEntry>,
    secondaryItems: List<NavEntry>,
    onSelectRoute: (String) -> Unit
) {
    val studioColors = LocalStudioColors.current
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.img_maya_logo_fg),
                    contentDescription = stringResource(R.string.cd_maya_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isApiConnected) studioColors.success else studioColors.warning)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isApiConnected) activeModel else "API not connected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = studioColors.borderSubtle)
            Spacer(Modifier.height(8.dp))

            Text(
                "STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = studioColors.mutedText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            primaryItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.testTag("drawer_${item.testTag}")
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = studioColors.borderSubtle)
            Spacer(Modifier.height(8.dp))

            Text(
                "SYSTEM & HELP",
                style = MaterialTheme.typography.labelSmall,
                color = studioColors.mutedText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            secondaryItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.testTag("drawer_${item.testTag}")
                )
            }
        }
    }
}

@Composable
private fun MayaNavigationRail(
    currentRoute: String?,
    items: List<NavEntry>,
    onSelectRoute: (String) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Spacer(Modifier.height(8.dp))
        Image(
            painter = painterResource(R.drawable.img_maya_logo_fg),
            contentDescription = stringResource(R.string.cd_maya_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.height(12.dp))
        items.forEach { item ->
            NavigationRailItem(
                selected = currentRoute == item.route,
                onClick = { onSelectRoute(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, maxLines = 1) },
                modifier = Modifier.testTag("rail_${item.testTag}")
            )
        }
    }
}
