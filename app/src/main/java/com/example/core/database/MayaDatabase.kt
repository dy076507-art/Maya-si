package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProjectEntity::class,
        BuildRecordEntity::class,
        TerminalSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MayaDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun projectDao(): ProjectDao
    abstract fun buildRecordDao(): BuildRecordDao
    abstract fun terminalSessionDao(): TerminalSessionDao

    companion object {
        @Volatile
        private var instance: MayaDatabase? = null

        fun getInstance(context: Context): MayaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MayaDatabase::class.java,
                    "maya_ai_studio.db"
                )
                    // Version 1 initial schema; explicit migrations should be added before bumping version
                    .build()
                    .also { instance = it }
            }
        }
    }
}
