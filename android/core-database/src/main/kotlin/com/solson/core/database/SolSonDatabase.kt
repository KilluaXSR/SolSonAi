package com.solson.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * App-private SQLite storage managed by Android Room.
 * Protected by Android OS app-sandbox directory permissions (with allowBackup="false").
 * Note: This is standard app-private storage, not SQLCipher application-level encryption.
 */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        UserMemoryProfileEntity::class,
        MemoryNoteEntity::class,
        ModelRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SolSonDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun modelRecordDao(): ModelRecordDao

    companion object {
        @Volatile
        private var instance: SolSonDatabase? = null

        fun getInstance(context: Context): SolSonDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SolSonDatabase::class.java,
                    "solson_private.db"
                ).build().also { instance = it }
            }
        }
    }
}
