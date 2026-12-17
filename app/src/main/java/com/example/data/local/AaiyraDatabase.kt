package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "voice_settings")
data class VoiceSettingsEntity(
    @PrimaryKey val id: String = "default",
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hey Aaiyra",
    val autoListenLoop: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.08,
    val voiceProfile: String = "female_warm",
    val speakingStyle: String = "warm",
    val languageMode: String = "auto",
    val personaPrompt: String = "Be warm, expressive, and concise for natural voice conversation.",
    val preferredModel: String = "gemini-4-hydrogen",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val messageCount: Long,
    val lastMessagePreview: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val sender: String,
    val text: String,
    val modelUsed: String?,
    val latencyMs: Long,
    val voiceInput: Boolean,
    val createdAtMs: Long,
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val action: String,
    val detail: String,
    val status: String,
    val createdAtMs: Long,
)

@Dao
interface VoiceSettingsDao {
    @Query("SELECT * FROM voice_settings WHERE id = 'default' LIMIT 1")
    fun observeDefaultSettings(): Flow<VoiceSettingsEntity?>

    @Query("SELECT * FROM voice_settings WHERE id = 'default' LIMIT 1")
    suspend fun getDefaultSettingsOnce(): VoiceSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: VoiceSettingsEntity)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY updatedAtMs DESC LIMIT 50")
    fun observeSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(entity: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC LIMIT 200")
    fun observeMessagesForSession(sessionId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(entity: MessageEntity)

    @Query("DELETE FROM messages WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: String)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtMs DESC LIMIT 100")
    fun observeLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entity: AuditLogEntity)
}

@Database(
    entities = [
        VoiceSettingsEntity::class,
        SessionEntity::class,
        MessageEntity::class,
        AuditLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AaiyraDatabase : RoomDatabase() {
    abstract fun voiceSettingsDao(): VoiceSettingsDao
    abstract fun sessionDao(): SessionDao
    abstract fun messageDao(): MessageDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AaiyraDatabase? = null

        fun getInstance(context: Context): AaiyraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AaiyraDatabase::class.java,
                    "aaiyra_local_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
