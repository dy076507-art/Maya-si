package com.example.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "maya_studio_prefs")

enum class PreferredLanguage(val label: String, val instructionHint: String) {
    AUTO("Auto", "Respond in the same language the user uses."),
    ENGLISH("English", "Respond clearly in natural English."),
    HINDI("Hindi", "Respond naturally in Hindi using Devanagari script."),
    HINGLISH("Hinglish", "Respond naturally in Hinglish (Hindi mixed with English in Latin script).")
}

data class UserProfileState(
    val fullName: String = "",
    val displayName: String = "Developer",
    val aboutMe: String = "",
    val customInstructions: String = "",
    val preferredLanguage: PreferredLanguage = PreferredLanguage.AUTO,
    val avatarUri: String = ""
)

data class AppPreferences(
    val themeMode: StudioThemeMode = StudioThemeMode.OBSIDIAN_CYAN,
    val apiSetupCompleted: Boolean = false,
    val apiKeyMasked: String = "",
    val selectedChatModel: String = "gemini-3.5-flash-lite",
    val selectedLiveModel: String = "",
    val voiceSpeed: Float = 1.0f,
    val preferBluetoothAudio: Boolean = true,
    val screenShareConsentNotified: Boolean = false,
    val activeProjectId: String = "",
    val activeConversationId: String = "",
    val globalDraft: String = "",
    val profile: UserProfileState = UserProfileState(),
    val editorFontSizeSp: Float = 13f,
    val editorWordWrap: Boolean = false,
    val autoBackupBeforeAiEdit: Boolean = true,
    val cachedModelsJson: String = "",
    val lastModelsVerifiedAt: Long = 0L
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val API_SETUP_COMPLETED = booleanPreferencesKey("api_setup_completed")
        val API_KEY_MASKED = stringPreferencesKey("api_key_masked")
        val SELECTED_CHAT_MODEL = stringPreferencesKey("selected_chat_model")
        val SELECTED_LIVE_MODEL = stringPreferencesKey("selected_live_model")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val PREFER_BLUETOOTH = booleanPreferencesKey("prefer_bluetooth")
        val SCREEN_SHARE_NOTIFIED = booleanPreferencesKey("screen_share_notified")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val ACTIVE_CONVERSATION_ID = stringPreferencesKey("active_conversation_id")
        val GLOBAL_DRAFT = stringPreferencesKey("global_draft")
        val PROFILE_FULL_NAME = stringPreferencesKey("profile_full_name")
        val PROFILE_DISPLAY_NAME = stringPreferencesKey("profile_display_name")
        val PROFILE_ABOUT = stringPreferencesKey("profile_about")
        val PROFILE_INSTRUCTIONS = stringPreferencesKey("profile_instructions")
        val PROFILE_LANGUAGE = stringPreferencesKey("profile_language")
        val PROFILE_AVATAR = stringPreferencesKey("profile_avatar")
        val EDITOR_FONT_SIZE = floatPreferencesKey("editor_font_size")
        val EDITOR_WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        val AUTO_BACKUP_EDIT = booleanPreferencesKey("auto_backup_edit")
        val CACHED_MODELS_JSON = stringPreferencesKey("cached_models_json")
        val LAST_MODELS_VERIFIED = stringPreferencesKey("last_models_verified_at")
    }

    val preferences: Flow<AppPreferences> = context.mayaDataStore.data.map { p ->
        val theme = enumValues<StudioThemeMode>().firstOrNull { it.name == p[Keys.THEME_MODE] }
            ?: StudioThemeMode.OBSIDIAN_CYAN
        val lang = enumValues<PreferredLanguage>().firstOrNull { it.name == p[Keys.PROFILE_LANGUAGE] }
            ?: PreferredLanguage.AUTO
        AppPreferences(
            themeMode = theme,
            apiSetupCompleted = p[Keys.API_SETUP_COMPLETED] ?: false,
            apiKeyMasked = p[Keys.API_KEY_MASKED].orEmpty(),
            selectedChatModel = p[Keys.SELECTED_CHAT_MODEL] ?: "gemini-3.5-flash-lite",
            selectedLiveModel = p[Keys.SELECTED_LIVE_MODEL].orEmpty(),
            voiceSpeed = (p[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.6f, 2.0f),
            preferBluetoothAudio = p[Keys.PREFER_BLUETOOTH] ?: true,
            screenShareConsentNotified = p[Keys.SCREEN_SHARE_NOTIFIED] ?: false,
            activeProjectId = p[Keys.ACTIVE_PROJECT_ID].orEmpty(),
            activeConversationId = p[Keys.ACTIVE_CONVERSATION_ID].orEmpty(),
            globalDraft = p[Keys.GLOBAL_DRAFT].orEmpty(),
            profile = UserProfileState(
                fullName = p[Keys.PROFILE_FULL_NAME].orEmpty(),
                displayName = p[Keys.PROFILE_DISPLAY_NAME].orEmpty().ifBlank { "Developer" },
                aboutMe = p[Keys.PROFILE_ABOUT].orEmpty(),
                customInstructions = p[Keys.PROFILE_INSTRUCTIONS].orEmpty(),
                preferredLanguage = lang,
                avatarUri = p[Keys.PROFILE_AVATAR].orEmpty()
            ),
            editorFontSizeSp = (p[Keys.EDITOR_FONT_SIZE] ?: 13f).coerceIn(10f, 22f),
            editorWordWrap = p[Keys.EDITOR_WORD_WRAP] ?: false,
            autoBackupBeforeAiEdit = p[Keys.AUTO_BACKUP_EDIT] ?: true,
            cachedModelsJson = p[Keys.CACHED_MODELS_JSON].orEmpty(),
            lastModelsVerifiedAt = (p[Keys.LAST_MODELS_VERIFIED]?.toLongOrNull() ?: 0L)
        )
    }

    suspend fun setThemeMode(mode: StudioThemeMode) {
        context.mayaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setApiSetupCompleted(completed: Boolean, maskedHint: String) {
        context.mayaDataStore.edit {
            it[Keys.API_SETUP_COMPLETED] = completed
            it[Keys.API_KEY_MASKED] = maskedHint
        }
    }

    suspend fun setSelectedChatModel(modelId: String) {
        context.mayaDataStore.edit { it[Keys.SELECTED_CHAT_MODEL] = modelId }
    }

    suspend fun setSelectedLiveModel(modelId: String) {
        context.mayaDataStore.edit { it[Keys.SELECTED_LIVE_MODEL] = modelId }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.mayaDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 2.0f) }
    }

    suspend fun setPreferBluetooth(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.PREFER_BLUETOOTH] = enabled }
    }

    suspend fun setActiveProjectId(projectId: String) {
        context.mayaDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = projectId }
    }

    suspend fun setActiveConversationId(conversationId: String) {
        context.mayaDataStore.edit { it[Keys.ACTIVE_CONVERSATION_ID] = conversationId }
    }

    suspend fun setGlobalDraft(draft: String) {
        context.mayaDataStore.edit { it[Keys.GLOBAL_DRAFT] = draft }
    }

    suspend fun saveProfile(profile: UserProfileState) {
        context.mayaDataStore.edit {
            it[Keys.PROFILE_FULL_NAME] = profile.fullName.take(100)
            it[Keys.PROFILE_DISPLAY_NAME] = profile.displayName.trim().ifBlank { "Developer" }.take(60)
            it[Keys.PROFILE_ABOUT] = profile.aboutMe.take(500)
            it[Keys.PROFILE_INSTRUCTIONS] = profile.customInstructions.take(4000)
            it[Keys.PROFILE_LANGUAGE] = profile.preferredLanguage.name
            it[Keys.PROFILE_AVATAR] = profile.avatarUri
        }
    }

    suspend fun setEditorSettings(fontSizeSp: Float, wordWrap: Boolean, autoBackup: Boolean) {
        context.mayaDataStore.edit {
            it[Keys.EDITOR_FONT_SIZE] = fontSizeSp.coerceIn(10f, 22f)
            it[Keys.EDITOR_WORD_WRAP] = wordWrap
            it[Keys.AUTO_BACKUP_EDIT] = autoBackup
        }
    }

    suspend fun saveCachedModels(json: String, verifiedAtMillis: Long) {
        context.mayaDataStore.edit {
            it[Keys.CACHED_MODELS_JSON] = json
            it[Keys.LAST_MODELS_VERIFIED] = verifiedAtMillis.toString()
        }
    }
}
