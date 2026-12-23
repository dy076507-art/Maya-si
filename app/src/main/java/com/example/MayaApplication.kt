package com.example

import android.app.Application
import com.example.core.builder.BuildAndDownloadsManager
import com.example.core.database.MayaDatabase
import com.example.core.firebase.FirestoreSyncRepository
import com.example.core.network.GeminiRestClient
import com.example.core.prefs.PreferencesStore
import com.example.core.security.KeystoreVault
import com.example.core.terminal.WorkspaceTerminalEngine
import com.example.core.voice.GeminiLiveVoiceEngine
import com.example.core.workspace.WorkspaceFileManager

class AppContainer(app: Application) {
    val database: MayaDatabase by lazy { MayaDatabase.getInstance(app) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(app) }
    val keystoreVault: KeystoreVault by lazy { KeystoreVault(app) }
    val geminiRestClient: GeminiRestClient by lazy { GeminiRestClient() }
    val liveVoiceEngine: GeminiLiveVoiceEngine by lazy { GeminiLiveVoiceEngine(app) }
    val workspaceFileManager: WorkspaceFileManager by lazy { WorkspaceFileManager(app) }
    val buildManager: BuildAndDownloadsManager by lazy { BuildAndDownloadsManager(app, workspaceFileManager) }
    val terminalEngine: WorkspaceTerminalEngine by lazy { WorkspaceTerminalEngine(workspaceFileManager, buildManager) }
    val firestoreSyncRepository: FirestoreSyncRepository by lazy { FirestoreSyncRepository(app) }
}

class MayaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
