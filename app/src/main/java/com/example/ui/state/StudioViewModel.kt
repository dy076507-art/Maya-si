package com.example.ui.state

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.builder.ProjectValidationResult
import com.example.core.builder.SavedApkResult
import com.example.core.builder.ToolchainReport
import com.example.core.database.BuildRecordEntity
import com.example.core.database.ConversationEntity
import com.example.core.database.MessageEntity
import com.example.core.database.ProjectEntity
import com.example.core.database.TerminalSessionEntity
import com.example.core.network.ApiTestResult
import com.example.core.network.ChatTurn
import com.example.core.network.GeminiModelInfo
import com.example.core.network.GeminiModelParser
import com.example.core.network.StreamChunk
import com.example.core.prefs.AppPreferences
import com.example.core.prefs.UserProfileState
import com.example.core.security.KeystoreVault
import com.example.core.workspace.AiFileProposal
import com.example.core.workspace.ContentSearchHit
import com.example.core.workspace.ProjectZipManager
import com.example.core.workspace.WorkspaceNode
import com.example.core.workspace.ZipImportSummary
import com.example.ui.theme.StudioThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

data class ApiSetupUiState(
    val inputKey: String = "",
    val isTesting: Boolean = false,
    val isVerifiedForInput: Boolean = false,
    val hasSavedKey: Boolean = false,
    val maskedSavedKey: String = "",
    val lastTestResult: ApiTestResult? = null,
    val formatError: String? = null
)

data class EditorTab(
    val relativePath: String,
    val content: String,
    val savedContent: String,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val isDirty: Boolean get() = content != savedContent
    val fileName: String get() = relativePath.substringAfterLast('/')
    val extension: String get() = fileName.substringAfterLast('.', "").lowercase()
}

data class StorageBreakdown(
    val projectsBytes: Long = 0L,
    val exportsBytes: Long = 0L,
    val chatsEstimatedBytes: Long = 0L,
    val cacheBytes: Long = 0L
) {
    val totalBytes: Long get() = projectsBytes + exportsBytes + chatsEstimatedBytes + cacheBytes
}

data class PendingAttachment(
    val name: String,
    val mimeType: String,
    val base64Data: String? = null,
    val textSnippet: String? = null
)

class StudioViewModel(private val container: AppContainer) : ViewModel() {

    private val db = container.database
    private val prefsStore = container.preferencesStore
    private val vault = container.keystoreVault
    private val restClient = container.geminiRestClient
    val liveVoiceEngine = container.liveVoiceEngine
    val fileManager = container.workspaceFileManager
    val buildManager = container.buildManager
    private val terminalEngine = container.terminalEngine
    private val cloudSync = container.firestoreSyncRepository

    val preferences: StateFlow<AppPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val activeConversations: StateFlow<List<ConversationEntity>> = db.conversationDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedConversations: StateFlow<List<ConversationEntity>> = db.conversationDao().observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProjects: StateFlow<List<ProjectEntity>> = db.projectDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedProjects: StateFlow<List<ProjectEntity>> = db.projectDao().observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBuildRecords: StateFlow<List<BuildRecordEntity>> = db.buildRecordDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val terminalHistory: StateFlow<List<TerminalSessionEntity>> = db.terminalSessionDao().observeHistory(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _messages.asStateFlow()

    private val _activeConversationId = MutableStateFlow("")
    val activeConversationId: StateFlow<String> = _activeConversationId.asStateFlow()

    private val _activeProjectId = MutableStateFlow("")
    val activeProjectId: StateFlow<String> = _activeProjectId.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _apiSetupState = MutableStateFlow(ApiSetupUiState())
    val apiSetupState: StateFlow<ApiSetupUiState> = _apiSetupState.asStateFlow()

    private val _availableModels = MutableStateFlow<List<GeminiModelInfo>>(emptyList())
    val availableModels: StateFlow<List<GeminiModelInfo>> = _availableModels.asStateFlow()

    private val _isRefreshingModels = MutableStateFlow(false)
    val isRefreshingModels: StateFlow<Boolean> = _isRefreshingModels.asStateFlow()

    private val _modelsDiscoveryError = MutableStateFlow<String?>(null)
    val modelsDiscoveryError: StateFlow<String?> = _modelsDiscoveryError.asStateFlow()

    private val _workspaceTree = MutableStateFlow<List<WorkspaceNode>>(emptyList())
    val workspaceTree: StateFlow<List<WorkspaceNode>> = _workspaceTree.asStateFlow()

    private val _openTabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val openTabs: StateFlow<List<EditorTab>> = _openTabs.asStateFlow()

    private val _activeTabPath = MutableStateFlow<String?>(null)
    val activeTabPath: StateFlow<String?> = _activeTabPath.asStateFlow()

    private val _contentSearchHits = MutableStateFlow<List<ContentSearchHit>>(emptyList())
    val contentSearchHits: StateFlow<List<ContentSearchHit>> = _contentSearchHits.asStateFlow()

    private val _aiFileProposals = MutableStateFlow<List<AiFileProposal>>(emptyList())
    val aiFileProposals: StateFlow<List<AiFileProposal>> = _aiFileProposals.asStateFlow()

    private val _isAiCodingBusy = MutableStateFlow(false)
    val isAiCodingBusy: StateFlow<Boolean> = _isAiCodingBusy.asStateFlow()

    private val _terminalRunning = MutableStateFlow(false)
    val terminalRunning: StateFlow<Boolean> = _terminalRunning.asStateFlow()

    private val _lastToolchainReport = MutableStateFlow<ToolchainReport?>(null)
    val lastToolchainReport: StateFlow<ToolchainReport?> = _lastToolchainReport.asStateFlow()

    private val _lastValidation = MutableStateFlow<ProjectValidationResult?>(null)
    val lastValidation: StateFlow<ProjectValidationResult?> = _lastValidation.asStateFlow()

    private val _savedApks = MutableStateFlow<List<SavedApkResult>>(emptyList())
    val savedApks: StateFlow<List<SavedApkResult>> = _savedApks.asStateFlow()

    private val _storageBreakdown = MutableStateFlow(StorageBreakdown())
    val storageBreakdown: StateFlow<StorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var messageObserverJob: Job? = null
    private var activeTerminalJob: Job? = null
    private var cachedApiKey: String? = null

    init {
        viewModelScope.launch {
            val prefs = prefsStore.preferences.first()
            cachedApiKey = vault.readApiKey()
            val hasKey = !cachedApiKey.isNullOrBlank()
            _apiSetupState.value = _apiSetupState.value.copy(
                hasSavedKey = hasKey,
                maskedSavedKey = if (hasKey) vault.getMaskedHint(cachedApiKey!!) else prefs.apiKeyMasked
            )
            if (prefs.cachedModelsJson.isNotBlank()) {
                _availableModels.value = GeminiModelParser.deserializeModels(prefs.cachedModelsJson)
            }
            _lastToolchainReport.value = buildManager.inspectOnDeviceToolchain()

            // Ensure at least one starter project exists for immediate Workspace / Preview exploration
            val existingProjects = db.projectDao().observeAll().first()
            val targetProjectId = if (existingProjects.isEmpty()) {
                val webId = createProjectInternal("Maya Counter Web", "com.maya.counterweb", "WEB_PREVIEW", "web")
                createProjectInternal("Maya Starter Android", "com.maya.starterapp", "ANDROID_COMPOSE", "android")
                webId
            } else {
                prefs.activeProjectId.takeIf { id -> existingProjects.any { it.id == id } }
                    ?: existingProjects.first().id
            }
            selectProject(targetProjectId)

            // Restore or create initial conversation
            val convos = db.conversationDao().observeActive().first()
            val targetConvoId = prefs.activeConversationId.takeIf { id -> convos.any { it.id == id } }
                ?: convos.firstOrNull()?.id
                ?: createNewChatInternal(prefs.selectedChatModel, targetProjectId)
            openConversation(targetConvoId)

            refreshStorageBreakdown()
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    // ---- API Key Setup & Model Discovery ----

    fun onApiKeyInputChanged(value: String) {
        _apiSetupState.value = _apiSetupState.value.copy(
            inputKey = value,
            isVerifiedForInput = false,
            formatError = null
        )
    }

    fun testApiKey() {
        val raw = _apiSetupState.value.inputKey.trim()
        val validationError = KeystoreVault.validateKeyFormat(raw)
        if (validationError != null) {
            _apiSetupState.value = _apiSetupState.value.copy(
                formatError = validationError,
                isVerifiedForInput = false
            )
            return
        }
        viewModelScope.launch {
            _apiSetupState.value = _apiSetupState.value.copy(
                isTesting = true,
                formatError = null,
                lastTestResult = null,
                isVerifiedForInput = false
            )
            val result = restClient.testConnectionAndListModels(raw)
            when (result) {
                is ApiTestResult.Success -> {
                    _availableModels.value = result.models
                    _modelsDiscoveryError.value = null
                    _apiSetupState.value = _apiSetupState.value.copy(
                        isTesting = false,
                        isVerifiedForInput = true,
                        lastTestResult = result
                    )
                }
                is ApiTestResult.Failure -> {
                    // Preserve any existing valid key unchanged
                    _apiSetupState.value = _apiSetupState.value.copy(
                        isTesting = false,
                        isVerifiedForInput = false,
                        lastTestResult = result
                    )
                }
            }
        }
    }

    fun saveVerifiedApiKey(onSaved: () -> Unit = {}) {
        val state = _apiSetupState.value
        if (!state.isVerifiedForInput) {
            _toastMessage.value = "Test your API key successfully before saving."
            return
        }
        val raw = state.inputKey.trim()
        viewModelScope.launch {
            vault.saveApiKey(raw).fold(
                onSuccess = {
                    cachedApiKey = raw
                    val masked = vault.getMaskedHint(raw)
                    prefsStore.setApiSetupCompleted(true, masked)
                    val verifiedResult = state.lastTestResult as? ApiTestResult.Success
                    if (verifiedResult != null) {
                        prefsStore.saveCachedModels(
                            GeminiModelParser.serializeModels(verifiedResult.models),
                            System.currentTimeMillis()
                        )
                        val curPrefs = preferences.value
                        val preferredChat = verifiedResult.chatModels.firstOrNull { it.id == curPrefs.selectedChatModel }
                            ?: verifiedResult.chatModels.firstOrNull { it.id == "gemini-3.5-flash-lite" }
                            ?: verifiedResult.chatModels.firstOrNull()
                        if (preferredChat != null) {
                            prefsStore.setSelectedChatModel(preferredChat.id)
                        }
                        val preferredLive = verifiedResult.liveModels.firstOrNull { it.id == curPrefs.selectedLiveModel }
                            ?: verifiedResult.liveModels.firstOrNull()
                        if (preferredLive != null) {
                            prefsStore.setSelectedLiveModel(preferredLive.id)
                        } else {
                            prefsStore.setSelectedLiveModel("")
                        }
                    }
                    _apiSetupState.value = ApiSetupUiState(
                        inputKey = "",
                        isTesting = false,
                        isVerifiedForInput = false,
                        hasSavedKey = true,
                        maskedSavedKey = masked,
                        lastTestResult = state.lastTestResult
                    )
                    _toastMessage.value = "API key encrypted & saved in Android Keystore."
                    onSaved()
                },
                onFailure = { err ->
                    _toastMessage.value = "Failed to encrypt API key: ${err.message}"
                }
            )
        }
    }

    fun removeApiKey() {
        viewModelScope.launch {
            liveVoiceEngine.stopSession()
            vault.clearApiKey()
            cachedApiKey = null
            prefsStore.setApiSetupCompleted(false, "")
            prefsStore.setSelectedLiveModel("")
            _availableModels.value = emptyList()
            _apiSetupState.value = ApiSetupUiState(hasSavedKey = false, maskedSavedKey = "")
            _toastMessage.value = "Stored API key removed."
        }
    }

    fun refreshModels() {
        val key = cachedApiKey
        if (key.isNullOrBlank()) {
            _modelsDiscoveryError.value = "Configure and verify a Gemini API key to discover compatible models."
            return
        }
        viewModelScope.launch {
            _isRefreshingModels.value = true
            _modelsDiscoveryError.value = null
            when (val res = restClient.testConnectionAndListModels(key)) {
                is ApiTestResult.Success -> {
                    _availableModels.value = res.models
                    prefsStore.saveCachedModels(
                        GeminiModelParser.serializeModels(res.models),
                        System.currentTimeMillis()
                    )
                    val cur = preferences.value
                    if (res.chatModels.none { it.id == cur.selectedChatModel }) {
                        res.chatModels.firstOrNull()?.let { prefsStore.setSelectedChatModel(it.id) }
                    }
                    if (res.liveModels.none { it.id == cur.selectedLiveModel }) {
                        prefsStore.setSelectedLiveModel(res.liveModels.firstOrNull()?.id.orEmpty())
                    }
                    _toastMessage.value = "Verified ${res.chatModels.size} chat & ${res.liveModels.size} live models."
                }
                is ApiTestResult.Failure -> {
                    _modelsDiscoveryError.value = "${res.category.title}: ${res.message}"
                }
            }
            _isRefreshingModels.value = false
        }
    }

    fun selectChatModel(modelId: String) {
        viewModelScope.launch {
            prefsStore.setSelectedChatModel(modelId)
            _toastMessage.value = "Chat model set to $modelId"
        }
    }

    fun selectLiveModel(modelId: String) {
        viewModelScope.launch {
            prefsStore.setSelectedLiveModel(modelId)
            _toastMessage.value = "Live Voice model set to $modelId"
        }
    }

    // ---- Conversations & AI Chat ----

    fun openConversation(conversationId: String) {
        _activeConversationId.value = conversationId
        viewModelScope.launch { prefsStore.setActiveConversationId(conversationId) }
        messageObserverJob?.cancel()
        messageObserverJob = viewModelScope.launch {
            db.messageDao().observeForConversation(conversationId).collect { list ->
                _messages.value = list
            }
        }
    }

    fun createNewChat(onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val id = createNewChatInternal(preferences.value.selectedChatModel, _activeProjectId.value.ifBlank { null })
            openConversation(id)
            onCreated(id)
        }
    }

    private suspend fun createNewChatInternal(modelId: String, projectId: String?): String {
        val id = fileManager.newId("chat")
        val entity = ConversationEntity(
            id = id,
            title = "New Chat",
            modelId = modelId.ifBlank { "gemini-3.5-flash-lite" },
            projectId = projectId
        )
        db.conversationDao().upsert(entity)
        syncConversationIfSignedIn(entity)
        return id
    }

    fun saveDraftForActiveChat(draft: String) {
        val id = _activeConversationId.value
        viewModelScope.launch {
            if (id.isNotBlank()) db.conversationDao().saveDraft(id, draft)
            prefsStore.setGlobalDraft(draft)
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            db.conversationDao().rename(id, clean)
            db.conversationDao().getById(id)?.let { syncConversationIfSignedIn(it) }
        }
    }

    fun setConversationArchived(id: String, archived: Boolean) {
        viewModelScope.launch {
            db.conversationDao().setArchived(id, archived)
            db.conversationDao().getById(id)?.let { syncConversationIfSignedIn(it) }
            _toastMessage.value = if (archived) "Chat archived" else "Chat restored"
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            db.conversationDao().deleteById(id)
            if (_activeConversationId.value == id) {
                val next = db.conversationDao().observeActive().first().firstOrNull()?.id
                    ?: createNewChatInternal(preferences.value.selectedChatModel, _activeProjectId.value.ifBlank { null })
                openConversation(next)
            }
            refreshStorageBreakdown()
        }
    }

    fun clearActiveChat() {
        val id = _activeConversationId.value
        if (id.isBlank()) return
        stopGeneration()
        viewModelScope.launch {
            db.messageDao().clearConversation(id)
            val convo = db.conversationDao().getById(id)
            if (convo != null) {
                val reset = convo.copy(lastMessagePreview = "", messageCount = 0, updatedAt = System.currentTimeMillis())
                db.conversationDao().upsert(reset)
                syncConversationIfSignedIn(reset)
            }
            _toastMessage.value = "Conversation cleared."
            refreshStorageBreakdown()
        }
    }

    fun attachImage(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read image stream.")
                if (bytes.size > 4 * 1024 * 1024) {
                    error("Image is larger than 4 MB. Please pick a smaller image.")
                }
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                _pendingAttachment.value = PendingAttachment(
                    name = uri.lastPathSegment?.substringAfterLast('/') ?: "image.jpg",
                    mimeType = mime,
                    base64Data = b64
                )
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Failed to attach image."
            }
        }
    }

    fun attachTextDocument(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "text/plain"
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read document.")
                _pendingAttachment.value = PendingAttachment(
                    name = uri.lastPathSegment?.substringAfterLast('/') ?: "file.txt",
                    mimeType = mime,
                    textSnippet = text.take(24_000)
                )
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Failed to attach file."
            }
        }
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun sendMessage(rawText: String, screenFrameJpeg: ByteArray? = null) {
        val text = rawText.trim()
        val attachment = _pendingAttachment.value
        if (text.isEmpty() && attachment == null && screenFrameJpeg == null) return
        val key = cachedApiKey
        if (key.isNullOrBlank()) {
            _toastMessage.value = "Please configure & test your Gemini API key first."
            return
        }
        val convoId = _activeConversationId.value
        if (convoId.isBlank()) return
        val modelId = preferences.value.selectedChatModel.ifBlank { "gemini-3.5-flash-lite" }

        activeGenerationJob?.cancel()
        _pendingAttachment.value = null

        val composedPrompt = buildString {
            if (!attachment?.textSnippet.isNullOrBlank()) {
                appendLine("Attached file (${attachment!!.name}):")
                appendLine("```")
                appendLine(attachment.textSnippet)
                appendLine("```")
                appendLine()
            }
            append(text.ifBlank { "Analyze the attached content." })
        }

        val attachmentLabel = when {
            screenFrameJpeg != null -> "Screen frame (${screenFrameJpeg.size / 1024} KB)"
            attachment != null -> "Attachment: ${attachment.name}"
            else -> ""
        }

        val inlineB64 = when {
            screenFrameJpeg != null -> Base64.encodeToString(screenFrameJpeg, Base64.NO_WRAP)
            else -> attachment?.base64Data
        }
        val inlineMime = when {
            screenFrameJpeg != null -> "image/jpeg"
            else -> attachment?.mimeType
        }

        activeGenerationJob = viewModelScope.launch {
            _isGenerating.value = true
            val userMsgId = fileManager.newId("msg")
            val modelMsgId = fileManager.newId("msg")
            val now = System.currentTimeMillis()
            val userMsg = MessageEntity(
                id = userMsgId,
                conversationId = convoId,
                role = "user",
                text = text.ifBlank { "Analyze the attached item." },
                attachmentsSummary = attachmentLabel,
                modelId = modelId,
                status = "DONE",
                createdAt = now
            )
            db.messageDao().upsert(userMsg)
            db.conversationDao().saveDraft(convoId, "")
            prefsStore.setGlobalDraft("")

            val historyTurns = db.messageDao().getForConversation(convoId)
                .filter { it.status == "DONE" && (it.role == "user" || it.role == "model") }
                .takeLast(16)
                .mapIndexed { idx, m ->
                    val isLast = m.id == userMsgId
                    ChatTurn(
                        role = m.role,
                        text = if (isLast) composedPrompt else m.text,
                        inlineImageBase64 = if (isLast) inlineB64 else null,
                        inlineImageMime = if (isLast) inlineMime else null
                    )
                }

            val assistantMsg = MessageEntity(
                id = modelMsgId,
                conversationId = convoId,
                role = "model",
                text = "",
                modelId = modelId,
                status = "STREAMING",
                createdAt = now + 1
            )
            db.messageDao().upsert(assistantMsg)

            val systemPrompt = buildSystemInstruction()
            val acc = StringBuilder()
            var finalStatus = "DONE"
            var errCategory: String? = null

            try {
                restClient.streamChat(key, modelId, historyTurns, systemPrompt).collect { chunk ->
                    when (chunk) {
                        is StreamChunk.Delta -> {
                            acc.append(chunk.text)
                            db.messageDao().upsert(
                                assistantMsg.copy(text = acc.toString(), status = "STREAMING")
                            )
                        }
                        is StreamChunk.Error -> {
                            finalStatus = "ERROR"
                            errCategory = chunk.category.title
                            acc.clear()
                            acc.append(chunk.message)
                        }
                        StreamChunk.Done -> {
                            finalStatus = "DONE"
                        }
                    }
                }
            } catch (e: CancellationException) {
                finalStatus = "STOPPED"
                db.messageDao().upsert(
                    assistantMsg.copy(
                        text = acc.toString().ifBlank { "Generation stopped." },
                        status = "STOPPED"
                    )
                )
                _isGenerating.value = false
                throw e
            }

            db.messageDao().upsert(
                assistantMsg.copy(
                    text = acc.toString(),
                    status = finalStatus,
                    errorCategory = errCategory
                )
            )
            val convo = db.conversationDao().getById(convoId)
            val totalCount = db.messageDao().getForConversation(convoId).size
            if (convo != null) {
                val updatedTitle = if (convo.title == "New Chat" && userMsg.text.isNotBlank()) {
                    userMsg.text.take(42)
                } else convo.title
                val updatedConvo = convo.copy(
                    title = updatedTitle,
                    modelId = modelId,
                    lastMessagePreview = acc.toString().take(120),
                    messageCount = totalCount,
                    updatedAt = System.currentTimeMillis()
                )
                db.conversationDao().upsert(updatedConvo)
                syncConversationIfSignedIn(updatedConvo)
            }
            _isGenerating.value = false
            refreshStorageBreakdown()
        }
    }

    fun retryMessage(failedModelMsg: MessageEntity) {
        val prevUser = _messages.value
            .takeWhile { it.id != failedModelMsg.id }
            .lastOrNull { it.role == "user" } ?: return
        viewModelScope.launch {
            db.messageDao().deleteById(failedModelMsg.id)
            sendMessage(prevUser.text)
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isGenerating.value = false
    }

    private fun buildSystemInstruction(): String {
        val profile = preferences.value.profile
        return buildString {
            appendLine("You are Maya, an expert Android, Kotlin, Jetpack Compose, and full-stack software engineering assistant inside Maya AI Studio.")
            appendLine("Provide crisp, accurate code and honest guidance. Never fabricate terminal output or build success.")
            appendLine(profile.preferredLanguage.instructionHint)
            if (profile.customInstructions.isNotBlank()) {
                appendLine("User custom instructions:")
                appendLine(profile.customInstructions)
            }
        }
    }

    // ---- Gemini Live Voice ----

    fun startLiveVoice() {
        val key = cachedApiKey.orEmpty()
        val liveModel = preferences.value.selectedLiveModel
        liveVoiceEngine.startSession(
            apiKey = key,
            modelId = liveModel,
            systemInstruction = buildSystemInstruction(),
            voiceSpeed = preferences.value.voiceSpeed,
            useBluetooth = preferences.value.preferBluetoothAudio
        )
    }

    fun stopLiveVoice() {
        liveVoiceEngine.stopSession()
    }

    // ---- Profile & Settings ----

    fun setThemeMode(mode: StudioThemeMode) {
        viewModelScope.launch {
            prefsStore.setThemeMode(mode)
            syncProfileIfSignedIn(preferences.value.profile, mode)
        }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch {
            prefsStore.setVoiceSpeed(speed)
            liveVoiceEngine.setVoiceSpeed(speed)
        }
    }

    fun setPreferBluetooth(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setPreferBluetooth(enabled) }
    }

    fun saveProfile(profile: UserProfileState) {
        viewModelScope.launch {
            prefsStore.saveProfile(profile)
            syncProfileIfSignedIn(profile, preferences.value.themeMode)
            _toastMessage.value = "Profile saved locally."
        }
    }

    fun setEditorPrefs(fontSizeSp: Float, wordWrap: Boolean, autoBackup: Boolean) {
        viewModelScope.launch { prefsStore.setEditorSettings(fontSizeSp, wordWrap, autoBackup) }
    }

    // ---- Projects & Workspace ----

    fun createProject(name: String, packageName: String, type: String) {
        val cleanName = name.trim().ifBlank { "New Project" }.take(60)
        val cleanPkg = packageName.trim().ifBlank { "com.maya.${cleanName.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "app" }}" }
        viewModelScope.launch {
            val id = createProjectInternal(cleanName, cleanPkg, type, if (type == "WEB_PREVIEW") "web" else "android")
            selectProject(id)
            _toastMessage.value = "Created project: $cleanName"
            refreshStorageBreakdown()
        }
    }

    private suspend fun createProjectInternal(name: String, pkg: String, type: String, iconKey: String): String {
        val id = fileManager.newId("proj")
        val root = fileManager.seedStarterProject(id, name, pkg, type)
        val entity = ProjectEntity(
            id = id,
            name = name,
            packageName = pkg,
            projectType = type,
            rootPath = root.absolutePath,
            iconKey = iconKey
        )
        db.projectDao().upsert(entity)
        syncProjectIfSignedIn(entity)
        return id
    }

    fun selectProject(projectId: String) {
        _activeProjectId.value = projectId
        _openTabs.value = emptyList()
        _activeTabPath.value = null
        _aiFileProposals.value = emptyList()
        viewModelScope.launch {
            prefsStore.setActiveProjectId(projectId)
            refreshWorkspaceTree()
            val tree = _workspaceTree.value
            val defaultFile = tree.firstOrNull { it.name == "index.html" }
                ?: tree.firstOrNull { it.name == "MainActivity.kt" }
                ?: tree.firstOrNull { !it.isDirectory }
            if (defaultFile != null) openFileInTab(defaultFile.relativePath)
        }
    }

    fun renameProject(id: String, newName: String) {
        val clean = newName.trim().take(80)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            db.projectDao().rename(id, clean)
            db.projectDao().getById(id)?.let { syncProjectIfSignedIn(it) }
            _toastMessage.value = "Project renamed."
        }
    }

    fun duplicateProject(source: ProjectEntity) {
        viewModelScope.launch {
            val newId = fileManager.newId("proj")
            fileManager.duplicateProjectFiles(source.id, newId).fold(
                onSuccess = { dir ->
                    val copy = source.copy(
                        id = newId,
                        name = "${source.name} Copy".take(80),
                        rootPath = dir.absolutePath,
                        isArchived = false,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    db.projectDao().upsert(copy)
                    syncProjectIfSignedIn(copy)
                    selectProject(newId)
                    _toastMessage.value = "Duplicated project."
                },
                onFailure = { _toastMessage.value = "Failed to duplicate: ${it.message}" }
            )
            refreshStorageBreakdown()
        }
    }

    fun setProjectArchived(id: String, archived: Boolean) {
        viewModelScope.launch {
            db.projectDao().setArchived(id, archived)
            db.projectDao().getById(id)?.let { syncProjectIfSignedIn(it) }
            _toastMessage.value = if (archived) "Project archived" else "Project restored"
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            fileManager.deleteProjectFiles(id)
            db.projectDao().deleteById(id)
            if (_activeProjectId.value == id) {
                val next = db.projectDao().observeActive().first().firstOrNull()?.id.orEmpty()
                if (next.isNotBlank()) selectProject(next) else _workspaceTree.value = emptyList()
            }
            _toastMessage.value = "Project deleted."
            refreshStorageBreakdown()
        }
    }

    fun refreshWorkspaceTree() {
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            _workspaceTree.value = fileManager.listTree(pid)
        }
    }

    fun openFileInTab(relativePath: String) {
        val existing = _openTabs.value.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _activeTabPath.value = relativePath
            return
        }
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            fileManager.readFile(pid, relativePath).fold(
                onSuccess = { content ->
                    val tab = EditorTab(relativePath = relativePath, content = content, savedContent = content)
                    _openTabs.value = _openTabs.value + tab
                    _activeTabPath.value = relativePath
                },
                onFailure = { _toastMessage.value = "Could not open file: ${it.message}" }
            )
        }
    }

    fun closeTab(relativePath: String) {
        val next = _openTabs.value.filterNot { it.relativePath == relativePath }
        _openTabs.value = next
        if (_activeTabPath.value == relativePath) {
            _activeTabPath.value = next.lastOrNull()?.relativePath
        }
    }

    fun updateActiveTabContent(newContent: String) {
        val active = _activeTabPath.value ?: return
        _openTabs.value = _openTabs.value.map { tab ->
            if (tab.relativePath == active && tab.content != newContent) {
                tab.copy(
                    content = newContent,
                    undoStack = (tab.undoStack + tab.content).takeLast(25),
                    redoStack = emptyList()
                )
            } else tab
        }
    }

    fun undoActiveTab() {
        val active = _activeTabPath.value ?: return
        _openTabs.value = _openTabs.value.map { tab ->
            if (tab.relativePath == active && tab.undoStack.isNotEmpty()) {
                val prev = tab.undoStack.last()
                tab.copy(
                    content = prev,
                    undoStack = tab.undoStack.dropLast(1),
                    redoStack = (tab.redoStack + tab.content).takeLast(25)
                )
            } else tab
        }
    }

    fun redoActiveTab() {
        val active = _activeTabPath.value ?: return
        _openTabs.value = _openTabs.value.map { tab ->
            if (tab.relativePath == active && tab.redoStack.isNotEmpty()) {
                val next = tab.redoStack.last()
                tab.copy(
                    content = next,
                    undoStack = (tab.undoStack + tab.content).takeLast(25),
                    redoStack = tab.redoStack.dropLast(1)
                )
            } else tab
        }
    }

    fun saveActiveTab() {
        val active = _activeTabPath.value ?: return
        val tab = _openTabs.value.firstOrNull { it.relativePath == active } ?: return
        val pid = _activeProjectId.value
        viewModelScope.launch {
            fileManager.writeFile(pid, tab.relativePath, tab.content).fold(
                onSuccess = {
                    _openTabs.value = _openTabs.value.map {
                        if (it.relativePath == tab.relativePath) it.copy(savedContent = it.content) else it
                    }
                    _toastMessage.value = "Saved ${tab.fileName}"
                    refreshStorageBreakdown()
                },
                onFailure = { _toastMessage.value = "Save failed: ${it.message}" }
            )
        }
    }

    fun formatActiveTabBasic() {
        val active = _activeTabPath.value ?: return
        val tab = _openTabs.value.firstOrNull { it.relativePath == active } ?: return
        val lines = tab.content.lines()
        var indent = 0
        val formatted = lines.joinToString("\n") { raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            val lineOut = "    ".repeat(indent) + trimmed
            if (trimmed.endsWith("{") || trimmed.endsWith("[") || trimmed.endsWith("(")) {
                indent++
            }
            lineOut
        }
        updateActiveTabContent(formatted)
        _toastMessage.value = "Formatted ${tab.fileName}"
    }

    fun replaceInActiveTab(find: String, replace: String) {
        if (find.isEmpty()) return
        val active = _activeTabPath.value ?: return
        val tab = _openTabs.value.firstOrNull { it.relativePath == active } ?: return
        val count = tab.content.split(find).size - 1
        if (count == 0) {
            _toastMessage.value = "No occurrences of '$find'"
            return
        }
        updateActiveTabContent(tab.content.replace(find, replace))
        _toastMessage.value = "Replaced $count occurrence(s)."
    }

    fun createWorkspaceFile(relativePath: String, initialContent: String = "") {
        val pid = _activeProjectId.value
        if (pid.isBlank() || relativePath.isBlank()) return
        viewModelScope.launch {
            fileManager.writeFile(pid, relativePath.trim(), initialContent).fold(
                onSuccess = {
                    refreshWorkspaceTree()
                    openFileInTab(relativePath.trim())
                    _toastMessage.value = "Created $relativePath"
                },
                onFailure = { _toastMessage.value = "Failed: ${it.message}" }
            )
        }
    }

    fun createWorkspaceFolder(relativePath: String) {
        val pid = _activeProjectId.value
        if (pid.isBlank() || relativePath.isBlank()) return
        viewModelScope.launch {
            fileManager.createFolder(pid, relativePath.trim()).fold(
                onSuccess = {
                    refreshWorkspaceTree()
                    _toastMessage.value = "Created folder $relativePath"
                },
                onFailure = { _toastMessage.value = "Failed: ${it.message}" }
            )
        }
    }

    fun renameWorkspaceEntry(fromRel: String, toRel: String) {
        val pid = _activeProjectId.value
        viewModelScope.launch {
            fileManager.renameOrMove(pid, fromRel, toRel).fold(
                onSuccess = {
                    _openTabs.value = _openTabs.value.map {
                        if (it.relativePath == fromRel) it.copy(relativePath = toRel) else it
                    }
                    if (_activeTabPath.value == fromRel) _activeTabPath.value = toRel
                    refreshWorkspaceTree()
                    _toastMessage.value = "Moved/renamed to $toRel"
                },
                onFailure = { _toastMessage.value = "Failed: ${it.message}" }
            )
        }
    }

    fun copyWorkspaceEntry(fromRel: String) {
        val pid = _activeProjectId.value
        val dest = if (fromRel.contains('.')) {
            "${fromRel.substringBeforeLast('.')}_copy.${fromRel.substringAfterLast('.')}"
        } else "${fromRel}_copy"
        viewModelScope.launch {
            fileManager.copyEntry(pid, fromRel, dest).fold(
                onSuccess = {
                    refreshWorkspaceTree()
                    _toastMessage.value = "Copied to $dest"
                },
                onFailure = { _toastMessage.value = "Failed: ${it.message}" }
            )
        }
    }

    fun deleteWorkspaceEntry(relativePath: String) {
        val pid = _activeProjectId.value
        viewModelScope.launch {
            fileManager.deleteEntry(pid, relativePath).fold(
                onSuccess = {
                    closeTab(relativePath)
                    refreshWorkspaceTree()
                    _toastMessage.value = "Deleted $relativePath"
                    refreshStorageBreakdown()
                },
                onFailure = { _toastMessage.value = "Failed: ${it.message}" }
            )
        }
    }

    fun importBinaryAsset(relativePath: String, bytes: ByteArray) {
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            fileManager.writeBinaryFile(pid, relativePath, bytes).fold(
                onSuccess = {
                    refreshWorkspaceTree()
                    _toastMessage.value = "Imported asset: $relativePath"
                    refreshStorageBreakdown()
                },
                onFailure = { _toastMessage.value = "Import failed: ${it.message}" }
            )
        }
    }

    fun searchCodeInProject(query: String) {
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            _contentSearchHits.value = fileManager.searchInFiles(pid, query)
        }
    }

    // ---- AI Coding Assistant (proposes REAL file changes with backup!) ----

    fun requestAiCodeEdit(instruction: String) {
        val key = cachedApiKey
        if (key.isNullOrBlank()) {
            _toastMessage.value = "Configure your Gemini API key first."
            return
        }
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        val activeTab = _openTabs.value.firstOrNull { it.relativePath == _activeTabPath.value }
        viewModelScope.launch {
            _isAiCodingBusy.value = true
            val treeSummary = _workspaceTree.value.take(60).joinToString("\n") {
                "${if (it.isDirectory) "DIR" else "FILE"} ${it.relativePath}"
            }
            val prompt = buildString {
                appendLine("User coding request: $instruction")
                appendLine()
                appendLine("Project file tree:")
                appendLine(treeSummary)
                if (activeTab != null) {
                    appendLine()
                    appendLine("Currently open file (${activeTab.relativePath}):")
                    appendLine("```")
                    appendLine(activeTab.content.take(16_000))
                    appendLine("```")
                }
                appendLine()
                appendLine(
                    "Respond ONLY with valid JSON matching: " +
                        """{"changes":[{"relativePath":"path/to/file","action":"MODIFY","content":"full new file text","explanation":"short summary"}]}"""
                )
            }
            val res = restClient.generateOnce(
                apiKey = key,
                modelId = preferences.value.selectedChatModel.ifBlank { "gemini-3.5-flash-lite" },
                prompt = prompt,
                systemInstruction = "You are Maya Code Engine. Return valid JSON listing exact file changes. Never output prose outside JSON.",
                responseMimeType = "application/json"
            )
            res.fold(
                onSuccess = { jsonText ->
                    val parsed = runCatching {
                        val root = JSONObject(jsonText)
                        val arr = root.optJSONArray("changes") ?: JSONArray()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                val path = o.optString("relativePath").trim()
                                val action = o.optString("action", "MODIFY").uppercase()
                                val content = o.optString("content")
                                val exp = o.optString("explanation")
                                if (path.isNotBlank()) add(AiFileProposal(path, action, content, exp))
                            }
                        }
                    }.getOrDefault(emptyList())
                    if (parsed.isEmpty()) {
                        _toastMessage.value = "AI returned no structured file changes."
                    } else {
                        _aiFileProposals.value = parsed
                    }
                },
                onFailure = { _toastMessage.value = it.message ?: "AI code edit failed." }
            )
            _isAiCodingBusy.value = false
        }
    }

    fun applyAiProposal(proposal: AiFileProposal) {
        val pid = _activeProjectId.value
        val backup = preferences.value.autoBackupBeforeAiEdit
        viewModelScope.launch {
            val result = if (proposal.action == "DELETE") {
                fileManager.deleteEntry(pid, proposal.relativePath)
            } else {
                fileManager.writeFile(pid, proposal.relativePath, proposal.content, createBackup = backup)
            }
            result.fold(
                onSuccess = {
                    _aiFileProposals.value = _aiFileProposals.value.filterNot { it == proposal }
                    refreshWorkspaceTree()
                    if (proposal.action == "DELETE") {
                        closeTab(proposal.relativePath)
                    } else {
                        _openTabs.value = _openTabs.value.filterNot { it.relativePath == proposal.relativePath }
                        openFileInTab(proposal.relativePath)
                    }
                    _toastMessage.value = "Applied ${proposal.action} to ${proposal.relativePath}${if (backup) " (backup saved)" else ""}"
                },
                onFailure = { _toastMessage.value = "Failed to apply change: ${it.message}" }
            )
        }
    }

    fun dismissAiProposals() {
        _aiFileProposals.value = emptyList()
    }

    // ---- ZIP Export & Import ----

    suspend fun exportActiveProjectZip(): Result<File> {
        val pid = _activeProjectId.value
        val proj = db.projectDao().getById(pid)
            ?: return Result.failure(IllegalStateException("No active project selected."))
        val safeName = proj.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "project" }
        val out = File(fileManager.exportsDir, "${safeName}.zip")
        return ProjectZipManager.exportProjectToZip(fileManager.getProjectRoot(pid), out)
            .also { refreshStorageBreakdown() }
    }

    fun importZipAsNewProject(projectName: String, inputStream: InputStream) {
        viewModelScope.launch {
            val id = fileManager.newId("proj")
            val dest = fileManager.getProjectRoot(id)
            val result = ProjectZipManager.importZipSafely(inputStream, dest)
            result.fold(
                onSuccess = { summary: ZipImportSummary ->
                    val isWeb = File(dest, "index.html").exists() && !File(dest, "settings.gradle.kts").exists()
                    val cleanName = projectName.trim().ifBlank { "Imported Project" }.take(60)
                    val entity = ProjectEntity(
                        id = id,
                        name = cleanName,
                        packageName = "com.maya.imported",
                        projectType = if (isWeb) "WEB_PREVIEW" else "ANDROID_COMPOSE",
                        rootPath = dest.absolutePath,
                        iconKey = if (isWeb) "web" else "android"
                    )
                    db.projectDao().upsert(entity)
                    syncProjectIfSignedIn(entity)
                    selectProject(id)
                    _toastMessage.value = "Imported ${summary.extractedFiles} files (${summary.extractedBytes / 1024} KB)."
                    refreshStorageBreakdown()
                },
                onFailure = { err ->
                    dest.deleteRecursively()
                    _toastMessage.value = "ZIP import blocked: ${err.message}"
                }
            )
        }
    }

    // ---- Built-in Terminal & Build Engine ----

    fun runTerminalCommand(command: String) {
        val pid = _activeProjectId.value
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.equals("clear", ignoreCase = true)) {
            viewModelScope.launch { db.terminalSessionDao().clearForProject(pid) }
            return
        }
        activeTerminalJob?.cancel()
        activeTerminalJob = viewModelScope.launch {
            _terminalRunning.value = true
            val project = db.projectDao().getById(pid)
            val res = terminalEngine.execute(
                projectId = pid.ifBlank { "default" },
                projectName = project?.name ?: "Workspace",
                packageName = project?.packageName ?: "com.maya.app",
                rawCommand = trimmed
            )
            db.terminalSessionDao().insert(
                TerminalSessionEntity(
                    id = fileManager.newId("term"),
                    projectId = pid,
                    command = res.command,
                    stdout = res.stdout,
                    stderr = res.stderr,
                    exitCode = res.exitCode,
                    durationMs = res.durationMs
                )
            )
            refreshWorkspaceTree()
            _terminalRunning.value = false
        }
    }

    fun stopTerminalProcess() {
        activeTerminalJob?.cancel()
        activeTerminalJob = null
        _terminalRunning.value = false
        _toastMessage.value = "Active process stopped."
    }

    fun clearTerminalOutput() {
        viewModelScope.launch { db.terminalSessionDao().clearAll() }
    }

    fun runProjectValidation() {
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            val proj = db.projectDao().getById(pid) ?: return@launch
            val v = buildManager.validateProject(pid, proj.packageName)
            _lastValidation.value = v
            val status = if (v.isValid) "VALIDATED" else "VALIDATION_FAILED"
            db.projectDao().updateBuildStatus(pid, status)
            db.buildRecordDao().insert(
                BuildRecordEntity(
                    id = fileManager.newId("bld"),
                    projectId = pid,
                    buildType = "VALIDATE",
                    status = if (v.isValid) "SUCCESS" else "FAILED",
                    stageSummary = "${v.passedChecks.size} passed, ${v.warnings.size} warnings, ${v.errors.size} errors",
                    logText = v.formatText()
                )
            )
            _toastMessage.value = if (v.isValid) "Project structure valid." else "Validation found ${v.errors.size} error(s)."
        }
    }

    fun generateCiWorkflow() {
        val pid = _activeProjectId.value
        if (pid.isBlank()) return
        viewModelScope.launch {
            val proj = db.projectDao().getById(pid) ?: return@launch
            buildManager.generateGitHubActionsWorkflow(pid, proj.name, proj.packageName).fold(
                onSuccess = { file ->
                    db.projectDao().updateBuildStatus(pid, "CI_READY")
                    db.buildRecordDao().insert(
                        BuildRecordEntity(
                            id = fileManager.newId("bld"),
                            projectId = pid,
                            buildType = "CI_WORKFLOW",
                            status = "SUCCESS",
                            stageSummary = "Generated GitHub Actions APK workflow",
                            logText = "Created ${file.absolutePath}\nPush to GitHub Actions to run real JDK 17 + Gradle APK compilation.",
                            outputPath = file.absolutePath
                        )
                    )
                    refreshWorkspaceTree()
                    _toastMessage.value = "Generated .github/workflows/android-build.yml"
                },
                onFailure = { _toastMessage.value = "CI generation failed: ${it.message}" }
            )
        }
    }

    fun importAndSaveApkToDownloads(fileName: String, inputStream: InputStream) {
        val pid = _activeProjectId.value
        viewModelScope.launch {
            buildManager.importVerifyAndSaveApkToDownloads(inputStream, fileName).fold(
                onSuccess = { saved ->
                    _savedApks.value = listOf(saved) + _savedApks.value
                    if (pid.isNotBlank()) {
                        db.projectDao().updateBuildStatus(pid, "APK_SAVED")
                        db.buildRecordDao().insert(
                            BuildRecordEntity(
                                id = fileManager.newId("bld"),
                                projectId = pid,
                                buildType = "APK_SAVED",
                                status = "SUCCESS",
                                stageSummary = "Verified & saved ${saved.displayName}",
                                logText = "Package: ${saved.packageName}\nVersion: ${saved.versionName}\nLocation: ${saved.relativePath}\nSize: ${saved.sizeBytes} bytes",
                                outputPath = saved.relativePath,
                                fileSizeBytes = saved.sizeBytes,
                                packageName = saved.packageName
                            )
                        )
                    }
                    _toastMessage.value = "Verified & saved to ${saved.relativePath}"
                    refreshStorageBreakdown()
                },
                onFailure = { err ->
                    _toastMessage.value = "APK verification failed: ${err.message}"
                }
            )
        }
    }

    // ---- Storage Management ----

    fun refreshStorageBreakdown() {
        viewModelScope.launch {
            val projectsBytes = fileManager.calculateStorageBytes(fileManager.projectsRoot)
            val exportsBytes = fileManager.calculateStorageBytes(fileManager.exportsDir)
            val chatsBytes = db.messageDao().estimateStorageBytes()
            val cacheBytes = fileManager.calculateStorageBytes(File(fileManager.exportsDir.parentFile ?: fileManager.exportsDir, "."))
            _storageBreakdown.value = StorageBreakdown(
                projectsBytes = projectsBytes,
                exportsBytes = exportsBytes,
                chatsEstimatedBytes = chatsBytes,
                cacheBytes = (cacheBytes - exportsBytes).coerceAtLeast(0L)
            )
        }
    }

    fun clearExportCache() {
        viewModelScope.launch(Dispatchers.IO) {
            fileManager.exportsDir.listFiles()?.forEach { it.deleteRecursively() }
            refreshStorageBreakdown()
            _toastMessage.value = "Export cache cleared. Source projects preserved."
        }
    }

    // ---- Optional Firebase Cloud Sync ----

    fun syncAllToCloud() {
        if (Firebase.auth.currentUser == null) {
            _syncStatusMessage.value = "Sign in with Google first to sync to Firestore."
            return
        }
        viewModelScope.launch {
            _syncStatusMessage.value = "Syncing to Firebase Firestore…"
            var synced = 0
            var failures = 0
            val convos = db.conversationDao().observeAll().first()
            convos.forEach {
                cloudSync.upsertConversation(it).onSuccess { synced++ }.onFailure { failures++ }
            }
            val projs = db.projectDao().observeAll().first()
            projs.forEach {
                cloudSync.upsertProject(it).onSuccess { synced++ }.onFailure { failures++ }
            }
            cloudSync.upsertProfile(preferences.value.profile, preferences.value.themeMode)
                .onSuccess { synced++ }
                .onFailure { failures++ }
            _syncStatusMessage.value = if (failures == 0) {
                "Synced $synced records to Firestore (API keys never uploaded)."
            } else {
                "Synced $synced records with $failures error(s)."
            }
        }
    }

    private suspend fun syncConversationIfSignedIn(entity: ConversationEntity) {
        if (Firebase.auth.currentUser != null) {
            cloudSync.upsertConversation(entity)
        }
    }

    private suspend fun syncProjectIfSignedIn(entity: ProjectEntity) {
        if (Firebase.auth.currentUser != null) {
            cloudSync.upsertProject(entity)
        }
    }

    private suspend fun syncProfileIfSignedIn(profile: UserProfileState, mode: StudioThemeMode) {
        if (Firebase.auth.currentUser != null) {
            cloudSync.upsertProfile(profile, mode)
        }
    }

    fun buildPreviewHtmlForActiveProject(onReady: (String, String?) -> Unit) {
        val pid = _activeProjectId.value
        if (pid.isBlank()) {
            onReady("<html><body style='background:#07090f;color:#94a3b8;font-family:sans-serif;padding:24px'>No active project selected.</body></html>", null)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val root = fileManager.getProjectRoot(pid)
            val indexFile = File(root, "index.html")
            val result = if (indexFile.exists()) {
                var html = indexFile.readText(Charsets.UTF_8)
                val cssFile = File(root, "styles.css")
                if (cssFile.exists() && html.contains("styles.css")) {
                    html = html.replace(
                        Regex("""<link[^>]*styles\.css[^>]*>"""),
                        "<style>\n${cssFile.readText(Charsets.UTF_8)}\n</style>"
                    )
                }
                val jsFile = File(root, "app.js")
                if (jsFile.exists() && html.contains("app.js")) {
                    html = html.replace(
                        Regex("""<script[^>]*app\.js[^>]*></script>"""),
                        "<script>\n${jsFile.readText(Charsets.UTF_8)}\n</script>"
                    )
                }
                html to "WEB_PREVIEW"
            } else {
                val proj = db.projectDao().getById(pid)
                val files = root.walkTopDown().filter { it.isFile && !it.path.contains(".maya_backups") }.take(40).toList()
                val fileItems = files.joinToString("") { f ->
                    val rel = f.relativeTo(root).path
                    "<li><code>$rel</code> <span>${f.length()} B</span></li>"
                }
                """
                <!DOCTYPE html>
                <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                <style>
                  body{background:#07090f;color:#f1f5f9;font-family:system-ui,sans-serif;margin:0;padding:20px;}
                  .pill{display:inline-block;padding:5px 10px;border-radius:999px;font-size:11px;color:#fbbf24;border:1px solid rgba(251,191,36,.4);}
                  h2{margin:12px 0 6px;}
                  p{color:#94a3b8;font-size:13px;line-height:1.5;}
                  ul{list-style:none;padding:0;margin:14px 0;}
                  li{display:flex;justify-content:space-between;background:#0f1420;border:1px solid #222d42;border-radius:10px;padding:10px 12px;margin-bottom:8px;font-size:12px;}
                  code{color:#22d3ee;}
                  span{color:#64748b;}
                </style></head>
                <body>
                  <div class="pill">NATIVE ANDROID PROJECT (NOT EMULATED)</div>
                  <h2>${proj?.name ?: "Android Project"}</h2>
                  <p>Package: <code>${proj?.packageName ?: "com.maya.app"}</code><br/>
                  WebView cannot execute compiled Kotlin/Compose APKs natively. Use <b>Terminal → Generate CI Workflow</b> to compile a real APK on GitHub Actions, then install on an emulator or physical device.</p>
                  <ul>$fileItems</ul>
                </body></html>
                """.trimIndent() to "NATIVE_ANDROID_INFO"
            }
            withContext(Dispatchers.Main) {
                onReady(result.first, result.second)
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(container) as T
        }
    }
}
