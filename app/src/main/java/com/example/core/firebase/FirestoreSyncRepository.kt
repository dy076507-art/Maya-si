package com.example.core.firebase

import android.content.Context
import com.example.R
import com.example.core.database.ConversationEntity
import com.example.core.database.ProjectEntity
import com.example.core.prefs.UserProfileState
import com.example.ui.theme.StudioThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Optional cloud sync repository backed by the provisioned named Firestore database.
 * NEVER stores or transmits the user's Gemini API key.
 */
class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Sign in with Google to sync data with Firebase.")
        }
        return uid
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    fun observeCloudConversations(): Flow<List<CloudConversation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertConversation(entity: ConversationEntity): Result<Unit> {
        val docId = sanitizeDocId(entity.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(docId)
            docPath = ref.path
            val existing = ref.get().await()
            val safeTitle = entity.title.trim().ifBlank { "New Chat" }.take(120)
            val safeModel = entity.modelId.trim().ifBlank { "gemini-3.5-flash-lite" }.take(120)
            val safePreview = entity.lastMessagePreview.take(500)
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "title" to safeTitle,
                    "modelId" to safeModel,
                    "projectId" to entity.projectId?.let { sanitizeDocId(it) },
                    "archived" to entity.isArchived,
                    "lastMessagePreview" to safePreview,
                    "messageCount" to entity.messageCount.coerceIn(0, 100000),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                ref.update(updates as Map<String, Any>).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to safeTitle,
                    "modelId" to safeModel,
                    "projectId" to entity.projectId?.let { sanitizeDocId(it) },
                    "archived" to entity.isArchived,
                    "lastMessagePreview" to safePreview,
                    "messageCount" to entity.messageCount.coerceIn(0, 100000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProject(entity: ProjectEntity): Result<Unit> {
        val docId = sanitizeDocId(entity.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("projects").document(docId)
            docPath = ref.path
            val existing = ref.get().await()
            val safeType = if (entity.projectType == "WEB_PREVIEW") "WEB_PREVIEW" else "ANDROID_COMPOSE"
            val safeName = entity.name.trim().ifBlank { "Untitled Project" }.take(80)
            val safePkg = entity.packageName.trim().ifBlank { "com.maya.app" }.take(120)
            val safeStatus = entity.lastBuildStatus.take(60)
            if (existing.exists()) {
                val updates = mapOf(
                    "name" to safeName,
                    "packageName" to safePkg,
                    "projectType" to safeType,
                    "iconKey" to entity.iconKey.take(40),
                    "archived" to entity.isArchived,
                    "lastBuildStatus" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "packageName" to safePkg,
                    "projectType" to safeType,
                    "iconKey" to entity.iconKey.take(40),
                    "archived" to entity.isArchived,
                    "lastBuildStatus" to safeStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProfile(profile: UserProfileState, themeMode: StudioThemeMode): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/main"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("profile").document("main")
            docPath = ref.path
            val existing = ref.get().await()
            val safeDisplay = profile.displayName.trim().ifBlank { "Developer" }.take(60)
            if (existing.exists()) {
                val updates = mapOf(
                    "fullName" to profile.fullName.take(100),
                    "displayName" to safeDisplay,
                    "aboutMe" to profile.aboutMe.take(500),
                    "customInstructions" to profile.customInstructions.take(4000),
                    "preferredLanguage" to profile.preferredLanguage.name,
                    "themeMode" to themeMode.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to profile.fullName.take(100),
                    "displayName" to safeDisplay,
                    "aboutMe" to profile.aboutMe.take(500),
                    "customInstructions" to profile.customInstructions.take(4000),
                    "preferredLanguage" to profile.preferredLanguage.name,
                    "themeMode" to themeMode.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
