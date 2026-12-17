package com.example.data

import android.content.Context
import com.example.data.local.AaiyraDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SessionEntity
import com.example.data.local.VoiceSettingsEntity
import com.example.model.AssistantMessage
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.DEFAULT_WAKE_PHRASE
import com.example.model.OwnerConfig
import com.example.model.UserProfile
import com.example.model.VoiceSettings
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

const val LOCAL_PROFILE_ID = "local_device_profile"

class AaiyraRepository(
    private val database: AaiyraDatabase,
) {
    constructor(context: Context) : this(AaiyraDatabase.getInstance(context))

    suspend fun ensureLocalDefaults(): Result<Unit> {
        return try {
            val existing = database.voiceSettingsDao().getDefaultSettingsOnce()
            if (existing == null) {
                database.voiceSettingsDao().upsertSettings(VoiceSettingsEntity())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeUserProfile(): Flow<UserProfile?> = observeVoiceSettings().map { settings ->
        UserProfile(
            id = LOCAL_PROFILE_ID,
            userId = LOCAL_PROFILE_ID,
            displayName = "${settings.effectiveAssistantName()} Assistant",
            email = if (settings.effectiveUserName().isNotEmpty()) {
                "Personalized for ${settings.effectiveUserName()}"
            } else {
                "Direct Local Mode"
            },
            role = "member",
            accountStatus = "active",
            sessionVersion = 1L,
        )
    }

    fun observeVoiceSettings(): Flow<VoiceSettings> =
        database.voiceSettingsDao().observeDefaultSettings().map { entity ->
            if (entity == null) {
                VoiceSettings(id = "default", userId = LOCAL_PROFILE_ID)
            } else {
                VoiceSettings(
                    id = entity.id,
                    userId = LOCAL_PROFILE_ID,
                    assistantName = entity.assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME },
                    userPreferredName = entity.userPreferredName.trim(),
                    wakeWordEnabled = entity.wakeWordEnabled,
                    wakePhrase = entity.wakePhrase,
                    autoListenLoop = entity.autoListenLoop,
                    voiceSpeed = entity.voiceSpeed,
                    voicePitch = entity.voicePitch,
                    voiceProfile = entity.voiceProfile,
                    speakingStyle = entity.speakingStyle,
                    languageMode = entity.languageMode,
                    personaPrompt = entity.personaPrompt,
                    preferredModel = entity.preferredModel,
                    updatedAt = Timestamp(Date(entity.updatedAtMs)),
                )
            }
        }

    suspend fun updateVoiceSettings(settings: VoiceSettings): Result<Unit> {
        return try {
            val assistantName = settings.assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }.take(32)
            val userPreferredName = settings.userPreferredName.trim().take(32)
            val wakePhrase = settings.wakePhrase.trim().ifBlank { DEFAULT_WAKE_PHRASE }.take(40)
            require(wakePhrase.length >= 2) { "Wake phrase must be at least 2 characters." }
            val speed = settings.voiceSpeed.coerceIn(0.5, 2.0)
            val pitch = settings.voicePitch.coerceIn(0.5, 2.0)
            val voiceProfile = when (settings.voiceProfile) {
                "female_crisp", "female_calm" -> settings.voiceProfile
                else -> "female_warm"
            }
            val speakingStyle = when (settings.speakingStyle) {
                "professional", "energetic", "calm" -> settings.speakingStyle
                else -> "warm"
            }
            val languageMode = when (settings.languageMode) {
                "english", "urdu", "roman_urdu" -> settings.languageMode
                else -> "auto"
            }
            val persona = settings.personaPrompt.take(1000)
            val model = if (settings.preferredModel == MODEL_FALLBACK) MODEL_FALLBACK else MODEL_PRIMARY

            database.voiceSettingsDao().upsertSettings(
                VoiceSettingsEntity(
                    id = "default",
                    assistantName = assistantName,
                    userPreferredName = userPreferredName,
                    wakeWordEnabled = settings.wakeWordEnabled,
                    wakePhrase = wakePhrase,
                    autoListenLoop = settings.autoListenLoop,
                    voiceSpeed = speed,
                    voicePitch = pitch,
                    voiceProfile = voiceProfile,
                    speakingStyle = speakingStyle,
                    languageMode = languageMode,
                    personaPrompt = persona,
                    preferredModel = model,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeSessions(): Flow<List<AssistantSession>> =
        database.sessionDao().observeSessions().map { list ->
            list.map { entity ->
                AssistantSession(
                    id = entity.id,
                    userId = LOCAL_PROFILE_ID,
                    title = entity.title,
                    mode = entity.mode,
                    messageCount = entity.messageCount,
                    lastMessagePreview = entity.lastMessagePreview,
                    createdAt = Timestamp(Date(entity.createdAtMs)),
                    updatedAt = Timestamp(Date(entity.updatedAtMs)),
                )
            }
        }

    suspend fun createSession(title: String, mode: String): Result<String> {
        return try {
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val safeTitle = title.trim().ifBlank { "Live Voice Session" }.take(120)
            val safeMode = if (mode == "chat") "chat" else "voice"
            database.sessionDao().upsertSession(
                SessionEntity(
                    id = id,
                    title = safeTitle,
                    mode = safeMode,
                    messageCount = 0L,
                    lastMessagePreview = "",
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        return try {
            database.messageDao().deleteMessagesForSession(sessionId)
            database.sessionDao().deleteSession(sessionId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMessages(sessionId: String): Flow<List<AssistantMessage>> =
        database.messageDao().observeMessagesForSession(sessionId).map { list ->
            list.map { entity ->
                AssistantMessage(
                    id = entity.id,
                    userId = LOCAL_PROFILE_ID,
                    sessionId = entity.sessionId,
                    sender = entity.sender,
                    text = entity.text,
                    modelUsed = entity.modelUsed,
                    latencyMs = entity.latencyMs,
                    voiceInput = entity.voiceInput,
                    createdAt = Timestamp(Date(entity.createdAtMs)),
                )
            }
        }

    suspend fun appendMessage(
        sessionId: String,
        sender: String,
        text: String,
        modelUsed: String?,
        latencyMs: Long,
        voiceInput: Boolean,
        sessionMode: String,
    ): Result<Unit> {
        return try {
            val cleanText = text.trim().take(8000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
            val safeSender = if (sender == "aaiyra") "aaiyra" else "user"
            val safeLatency = latencyMs.coerceIn(0L, 120_000L)
            val now = System.currentTimeMillis()

            database.messageDao().insertMessage(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    sender = safeSender,
                    text = cleanText,
                    modelUsed = modelUsed?.take(64),
                    latencyMs = safeLatency,
                    voiceInput = voiceInput,
                    createdAtMs = now,
                )
            )

            val existing = database.sessionDao().getSessionById(sessionId)
            val preview = cleanText.take(300)
            val updatedTitle = if (safeSender == "user" && existing != null && existing.messageCount == 0L) {
                cleanText.take(48)
            } else {
                existing?.title ?: cleanText.take(48)
            }
            database.sessionDao().upsertSession(
                SessionEntity(
                    id = sessionId,
                    title = updatedTitle,
                    mode = if (sessionMode == "chat") "chat" else "voice",
                    messageCount = (existing?.messageCount ?: 0L) + 1L,
                    lastMessagePreview = preview,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        database.auditLogDao().observeLogs().map { list ->
            list.map { entity ->
                AuditLog(
                    id = entity.id,
                    userId = LOCAL_PROFILE_ID,
                    action = entity.action,
                    detail = entity.detail,
                    status = entity.status,
                    createdAt = Timestamp(Date(entity.createdAtMs)),
                )
            }
        }

    suspend fun recordAuditLog(
        action: String,
        detail: String,
        status: String = "success",
    ): Result<Unit> {
        return try {
            val safeStatus = when (status) {
                "warning", "error", "security" -> status
                else -> "success"
            }
            database.auditLogDao().insertLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    action = action.trim().ifBlank { "event" }.take(80),
                    detail = detail.trim().take(500),
                    status = safeStatus,
                    createdAtMs = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun defaultOwnerConfig(): OwnerConfig = OwnerConfig()
}
