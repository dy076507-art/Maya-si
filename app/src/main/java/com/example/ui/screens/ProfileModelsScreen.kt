package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.firebase.performSignOut
import com.example.core.network.GeminiModelInfo
import com.example.core.network.GeminiModelParser
import com.example.core.prefs.AppPreferences
import com.example.core.prefs.PreferredLanguage
import com.example.core.prefs.UserProfileState
import com.example.ui.theme.LocalStudioColors
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileModelsScreen(
    preferences: AppPreferences,
    availableModels: List<GeminiModelInfo>,
    isApiConnected: Boolean,
    isRefreshingModels: Boolean,
    modelsError: String?,
    syncStatusMessage: String?,
    onBack: () -> Unit,
    onSaveProfile: (UserProfileState) -> Unit,
    onRefreshModels: () -> Unit,
    onSelectChatModel: (String) -> Unit,
    onSelectLiveModel: (String) -> Unit,
    onSyncCloudNow: () -> Unit,
    onOpenApiSetup: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioColors = LocalStudioColors.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 Profile & Sync, 1 Models
    var signedInEmail by remember { mutableStateOf(Firebase.auth.currentUser?.email) }
    var signedInName by remember { mutableStateOf(Firebase.auth.currentUser?.displayName) }

    // Editable profile fields
    var fullName by remember(preferences.profile.fullName) { mutableStateOf(preferences.profile.fullName) }
    var displayName by remember(preferences.profile.displayName) { mutableStateOf(preferences.profile.displayName) }
    var aboutMe by remember(preferences.profile.aboutMe) { mutableStateOf(preferences.profile.aboutMe) }
    var customInstructions by remember(preferences.profile.customInstructions) { mutableStateOf(preferences.profile.customInstructions) }
    var preferredLanguage by remember(preferences.profile.preferredLanguage) { mutableStateOf(preferences.profile.preferredLanguage) }
    var avatarUri by remember(preferences.profile.avatarUri) { mutableStateOf(preferences.profile.avatarUri) }

    // Model filtering state
    var modelQuery by remember { mutableStateOf("") }
    var showOnlyLive by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                avatarUri = uri.toString()
                onSaveProfile(
                    UserProfileState(
                        fullName = fullName,
                        displayName = displayName,
                        aboutMe = aboutMe,
                        customInstructions = customInstructions,
                        preferredLanguage = preferredLanguage,
                        avatarUri = uri.toString()
                    )
                )
            }
        }
    )

    val chatModels = remember(availableModels, modelQuery) {
        val base = GeminiModelParser.filterChatModels(availableModels)
        if (modelQuery.isBlank()) base
        else base.filter {
            it.id.contains(modelQuery, ignoreCase = true) ||
                it.displayName.contains(modelQuery, ignoreCase = true)
        }
    }
    val liveModels = remember(availableModels, modelQuery) {
        val base = GeminiModelParser.filterLiveModels(availableModels)
        if (modelQuery.isBlank()) base
        else base.filter {
            it.id.contains(modelQuery, ignoreCase = true) ||
                it.displayName.contains(modelQuery, ignoreCase = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Profile & Models", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    if (selectedTab == 1) {
                        IconButton(
                            onClick = onRefreshModels,
                            enabled = !isRefreshingModels,
                            modifier = Modifier.testTag("refresh_models_button")
                        ) {
                            if (isRefreshingModels) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh verified models")
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Profile & Sync") },
                    modifier = Modifier.testTag("tab_profile_sync")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Models (${availableModels.size})") },
                    modifier = Modifier.testTag("tab_models")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 640.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Avatar + identity header
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, studioColors.border)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                                .clickable {
                                                    avatarPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                                .testTag("pick_avatar_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (avatarUri.isNotBlank()) {
                                                AsyncImage(
                                                    model = avatarUri,
                                                    contentDescription = "Profile avatar",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Outlined.Person,
                                                    contentDescription = "Select profile avatar",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                displayName.ifBlank { "Developer" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Tap avatar to choose photo via Android Photo Picker",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                avatarPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Change avatar")
                                        }
                                    }
                                }

                                // Optional Google Sign-In & Firestore Sync Card
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (signedInEmail != null) studioColors.success.copy(alpha = 0.5f)
                                        else studioColors.border
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                if (signedInEmail != null) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                                                contentDescription = null,
                                                tint = if (signedInEmail != null) studioColors.success else MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Optional Firebase Cloud Sync",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    if (signedInEmail != null) {
                                                        "Signed in as ${signedInName ?: ""} ($signedInEmail)"
                                                    } else {
                                                        "Not required to use Maya AI Studio. Sign in optionally to sync chat metadata, project lists, and profile."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            "Your Gemini API key is stored only in Android Keystore on this device and is NEVER uploaded to Firestore.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = studioColors.warning
                                        )
                                        if (!syncStatusMessage.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    syncStatusMessage,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                )
                                            }
                                        }
                                        if (signedInEmail == null) {
                                            Button(
                                                onClick = {
                                                    onGoogleSignInClicked(
                                                        context = context,
                                                        credentialManager = credentialManager,
                                                        scope = scope,
                                                        onAuthSuccess = {
                                                            val user = Firebase.auth.currentUser
                                                            signedInEmail = user?.email
                                                            signedInName = user?.displayName
                                                            onNotify("Signed in with Google for optional cloud sync.")
                                                        },
                                                        onAuthError = { msg -> onNotify(msg) }
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("google_sign_in_button")
                                            ) {
                                                Icon(Icons.Outlined.AccountCircle, contentDescription = null)
                                                Spacer(Modifier.width(8.dp))
                                                Text(stringResource(R.string.action_sign_in_google))
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = onSyncCloudNow,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("sync_now_button")
                                                ) {
                                                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Sync Now")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        performSignOut(credentialManager, scope) {
                                                            signedInEmail = null
                                                            signedInName = null
                                                            onNotify("Signed out. Local Room cache remains intact.")
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("google_sign_out_button")
                                                ) {
                                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(stringResource(R.string.action_sign_out))
                                                }
                                            }
                                        }
                                    }
                                }

                                // Developer Profile Form
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, studioColors.border)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            "Developer Profile & Prompt Preferences",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        OutlinedTextField(
                                            value = fullName,
                                            onValueChange = { fullName = it },
                                            label = { Text("Full Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("profile_fullname_input")
                                        )
                                        OutlinedTextField(
                                            value = displayName,
                                            onValueChange = { displayName = it },
                                            label = { Text("Display Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("profile_displayname_input")
                                        )
                                        OutlinedTextField(
                                            value = aboutMe,
                                            onValueChange = { aboutMe = it },
                                            label = { Text("About Me") },
                                            minLines = 2,
                                            maxLines = 4,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("profile_about_input")
                                        )
                                        OutlinedTextField(
                                            value = customInstructions,
                                            onValueChange = { customInstructions = it },
                                            label = { Text("Custom Instructions for Maya") },
                                            supportingText = { Text("Included in chat & Live Voice system instructions.") },
                                            minLines = 3,
                                            maxLines = 6,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("profile_instructions_input")
                                        )
                                        Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PreferredLanguage.entries.forEach { lang ->
                                                FilterChip(
                                                    selected = preferredLanguage == lang,
                                                    onClick = { preferredLanguage = lang },
                                                    label = { Text(lang.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}")
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                onSaveProfile(
                                                    UserProfileState(
                                                        fullName = fullName,
                                                        displayName = displayName,
                                                        aboutMe = aboutMe,
                                                        customInstructions = customInstructions,
                                                        preferredLanguage = preferredLanguage,
                                                        avatarUri = avatarUri
                                                    )
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("save_profile_button")
                                        ) {
                                            Text("Save Profile")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Model Selection Console
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, studioColors.border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (isApiConnected) Icons.Outlined.Verified else Icons.Outlined.Key,
                                            contentDescription = null,
                                            tint = if (isApiConnected) studioColors.success else studioColors.warning
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (isApiConnected) "Models fetched from your Gemini API key" else "API Key Required for Verification",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    val lastVerified = if (preferences.lastModelsVerifiedAt > 0L) {
                                        SimpleDateFormat("MMM d, HH:mm", LocalLocale.current.platformLocale)
                                            .format(Date(preferences.lastModelsVerifiedAt))
                                    } else "Never"
                                    Text(
                                        "Chat model: ${preferences.selectedChatModel}\n" +
                                            "Live Voice model: ${preferences.selectedLiveModel.ifBlank { "None verified yet" }}\n" +
                                            "Last verified: $lastVerified",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!isApiConnected) {
                                        OutlinedButton(
                                            onClick = onOpenApiSetup,
                                            modifier = Modifier.testTag("models_open_api_setup_button")
                                        ) {
                                            Text("Configure Gemini API Key")
                                        }
                                    }
                                }
                            }

                            if (!modelsError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            modelsError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = modelQuery,
                                onValueChange = { modelQuery = it },
                                label = { Text("Search models") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("model_search_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showOnlyLive,
                                    onClick = { showOnlyLive = false },
                                    label = { Text("Chat & Coding (${chatModels.size})") },
                                    leadingIcon = { Icon(Icons.Outlined.SmartToy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("filter_chat_models")
                                )
                                FilterChip(
                                    selected = showOnlyLive,
                                    onClick = { showOnlyLive = true },
                                    label = { Text("Live Voice (${liveModels.size})") },
                                    leadingIcon = { Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("filter_live_models")
                                )
                            }
                        }
                    }

                    if (showOnlyLive) {
                        if (liveModels.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, studioColors.border)
                                ) {
                                    Text(
                                        text = if (isApiConnected) {
                                            "No models supporting bidiGenerateContent were returned for this API key. Tap Refresh to re-check."
                                        } else {
                                            "Configure and test your Gemini API key first. Live Voice strictly lists only models verified to support bidiGenerateContent."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(liveModels, key = { "live_${it.id}" }) { model ->
                                ModelRowCard(
                                    model = model,
                                    isSelected = model.id == preferences.selectedLiveModel,
                                    badge = "Live Audio (bidiGenerateContent)",
                                    highlightDefault = false,
                                    onSelect = { onSelectLiveModel(model.id) }
                                )
                            }
                        }
                    } else {
                        if (chatModels.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, studioColors.border)
                                ) {
                                    Text(
                                        text = if (isApiConnected) {
                                            "No chat models match your search."
                                        } else {
                                            "Default model is gemini-3.5-flash-lite. Test your API key in Gemini Live API Setup to discover all models available to your key."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(chatModels, key = { "chat_${it.id}" }) { model ->
                                ModelRowCard(
                                    model = model,
                                    isSelected = model.id == preferences.selectedChatModel,
                                    badge = if (model.supportsLiveAudio) "Chat + Live" else "Chat & Code",
                                    highlightDefault = model.id == "gemini-3.5-flash-lite",
                                    onSelect = { onSelectChatModel(model.id) }
                                )
                            }
                        }
                    }

                    item {
                        HorizontalDivider(color = studioColors.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "Compatibility Note: Only models reporting bidiGenerateContent in Google's /v1beta/models response can be used for Gemini Live Voice WebSocket sessions.",
                            style = MaterialTheme.typography.labelSmall,
                            color = studioColors.mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelRowCard(
    model: GeminiModelInfo,
    isSelected: Boolean,
    badge: String,
    highlightDefault: Boolean,
    onSelect: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else studioColors.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("model_card_${model.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        model.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (highlightDefault) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                "Recommended",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    model.id,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (model.description.isNotBlank()) {
                    Text(
                        model.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "$badge • In: ${if (model.inputTokenLimit > 0) "${model.inputTokenLimit / 1000}k" else "—"} / Out: ${if (model.outputTokenLimit > 0) "${model.outputTokenLimit / 1000}k" else "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = studioColors.mutedText
                )
            }
            Spacer(Modifier.width(10.dp))
            if (isSelected) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = "Selected model",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
