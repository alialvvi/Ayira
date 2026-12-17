package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "member",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hey Aaiyra",
    val autoListenLoop: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.0,
    val personaPrompt: String = "Be warm, sharp, and concise for natural voice conversation.",
    val preferredModel: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AssistantSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Live Voice Session",
    val mode: String = "voice",
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AssistantMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sender: String = "user",
    val text: String = "",
    val modelUsed: String? = null,
    val latencyMs: Long = 0L,
    val voiceInput: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val detail: String = "",
    val status: String = "success",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OwnerConfig(
    @DocumentId val id: String = "",
    val ownerEmail: String = "alialvvi27@gmail.com",
    val maintenanceMode: Boolean = false,
    val wakeWordGlobalEnabled: Boolean = true,
    val defaultPrimaryModel: String = "gemini-4-hydrogen",
    val defaultFallbackModel: String = "gemini-3.5-flash-lite",
    val maxDailyRequestsPerUser: Long = 250L,
    val systemNotice: String = "Aaiyra Neural Voice Studio online.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VoiceOrbPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

data class AiStreamChunk(
    val accumulatedText: String,
    val newDelta: String,
    val modelUsed: String,
    val completed: Boolean,
    val latencyMs: Long,
)
