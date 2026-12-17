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
    val accountStatus: String = "active",
    val sessionVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

const val DEFAULT_ASSISTANT_NAME = "Aaiyra"
const val DEFAULT_WAKE_PHRASE = "Hey Aaiyra"

@Keep
@IgnoreExtraProperties
data class VoiceSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assistantName: String = DEFAULT_ASSISTANT_NAME,
    val userPreferredName: String = "",
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = DEFAULT_WAKE_PHRASE,
    val autoListenLoop: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.08,
    val voiceProfile: String = "female_warm",
    val speakingStyle: String = "warm",
    val languageMode: String = "auto",
    val personaPrompt: String = "Be warm, expressive, and concise for natural voice conversation.",
    val preferredModel: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveAssistantName(): String =
        assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }

    fun effectiveUserName(): String =
        userPreferredName.trim()
}

fun buildPersonalizedGreeting(
    assistantName: String,
    userPreferredName: String,
    languageMode: String = "auto",
): String {
    val safeAssistant = assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }
    val safeUser = userPreferredName.trim()
    return when (languageMode) {
        "urdu" -> if (safeUser.isNotEmpty()) {
            "السلام علیکم $safeUser! میں $safeAssistant ہوں، آپ کی آواز اور کاموں کے لیے حاضر ہوں۔ بتائیے آج کیا مدد کروں؟"
        } else {
            "السلام علیکم! میں $safeAssistant ہوں، آپ کی آواز اور کاموں کے لیے حاضر ہوں۔ بتائیے آج کیا مدد کروں؟"
        }
        "roman_urdu" -> if (safeUser.isNotEmpty()) {
            "Assalam-o-Alaikum $safeUser! Main $safeAssistant hoon, aap ki madad ke liye tayyar hoon. Batayein aaj kya karna hai?"
        } else {
            "Assalam-o-Alaikum! Main $safeAssistant hoon, aap ki madad ke liye tayyar hoon. Batayein aaj kya karna hai?"
        }
        else -> if (safeUser.isNotEmpty()) {
            "Hello $safeUser, I'm $safeAssistant. I'm listening and ready whenever you are—how can I help today?"
        } else {
            "Hello! I'm $safeAssistant. I'm listening and ready whenever you are—how can I help today?"
        }
    }
}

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
    val ownerEmail: String = "alialvvi28@gmail.com",
    val maintenanceMode: Boolean = false,
    val wakeWordGlobalEnabled: Boolean = true,
    val defaultPrimaryModel: String = "gemini-4-hydrogen",
    val defaultFallbackModel: String = "gemini-3.5-flash-lite",
    val defaultVoiceProfile: String = "female_warm",
    val defaultSpeakingStyle: String = "warm",
    val maxDailyRequestsPerUser: Long = 250L,
    val minimumSupportedVersion: String = "1.0.0",
    val latestReleaseTag: String = "v1.0.0",
    val releaseNotes: String = "Aaiyra real-time Gemini Live voice and Super Owner Dashboard.",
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

data class GeminiHealthResult(
    val healthy: Boolean,
    val modelUsed: String,
    val latencyMs: Long,
    val message: String,
)

enum class NativeActionType {
    LAUNCH_APP,
    DIAL_CONTACT,
    WHATSAPP_MESSAGE,
    GMAIL_COMPOSE,
}

data class PendingNativeAction(
    val type: NativeActionType,
    val title: String,
    val summary: String,
    val target: String,
    val body: String = "",
)
