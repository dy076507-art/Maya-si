package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val modelId: String,
    val projectId: String? = null,
    val isArchived: Boolean = false,
    val lastMessagePreview: String = "",
    val messageCount: Int = 0,
    val draftText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user" | "model" | "system"
    val text: String,
    val attachmentsSummary: String = "",
    val modelId: String = "",
    val status: String = "DONE", // "STREAMING" | "DONE" | "ERROR" | "STOPPED"
    val errorCategory: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val projectType: String, // "ANDROID_COMPOSE" | "WEB_PREVIEW"
    val rootPath: String,
    val iconKey: String = "android",
    val isArchived: Boolean = false,
    val lastBuildStatus: String = "NOT_BUILT",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "build_records",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class BuildRecordEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val buildType: String, // "VALIDATE" | "CI_WORKFLOW" | "APK_IMPORT" | "APK_SAVED"
    val status: String, // "SUCCESS" | "FAILED" | "CANCELLED" | "WARNING"
    val stageSummary: String,
    val logText: String,
    val outputPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val packageName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "terminal_sessions",
    indices = [Index("projectId")]
)
data class TerminalSessionEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val command: String,
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)
