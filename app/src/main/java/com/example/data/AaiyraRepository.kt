package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AssistantMessage
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.OwnerConfig
import com.example.model.UserProfile
import com.example.model.VoiceSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

const val OWNER_BOOTSTRAP_EMAIL = "alialvvi28@gmail.com"
val OWNER_BOOTSTRAP_EMAILS = setOf("alialvvi27@gmail.com", "alialvvi28@gmail.com")

class AaiyraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    fun isBootstrapOwner(user: FirebaseUser? = auth.currentUser): Boolean {
        val email = user?.email?.lowercase() ?: return false
        return user.isEmailVerified && email in OWNER_BOOTSTRAP_EMAILS
    }

    suspend fun ensureUserProfileAndDefaults(user: FirebaseUser): Result<UserProfile> {
        val uid = user.uid
        val userDocRef = db.collection("users").document(uid)
        val settingsDocRef = userDocRef.collection("voice_settings").document("default")
        return try {
            val existingUser = userDocRef.get().await()
            val expectedRole = if (isBootstrapOwner(user)) "owner" else "member"
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Aaiyra User").take(80)
            val email = (user.email?.takeIf { it.isNotBlank() } ?: "$uid@users.aaiyra.local").take(160)
            val photoUrl = user.photoUrl?.toString()?.take(500)

            if (!existingUser.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "role" to expectedRole,
                    "accountStatus" to "active",
                    "sessionVersion" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) {
                    createMap["photoUrl"] = photoUrl
                }
                userDocRef.set(createMap).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) {
                    updateMap["photoUrl"] = photoUrl
                }
                userDocRef.update(updateMap).await()
            }

            val existingSettings = settingsDocRef.get().await()
            if (!existingSettings.exists()) {
                settingsDocRef.set(
                    mapOf(
                        "userId" to uid,
                        "wakeWordEnabled" to false,
                        "wakePhrase" to "Hey Aaiyra",
                        "autoListenLoop" to true,
                        "voiceSpeed" to 1.0,
                        "voicePitch" to 1.08,
                        "voiceProfile" to "female_warm",
                        "speakingStyle" to "warm",
                        "languageMode" to "auto",
                        "personaPrompt" to "Be warm, expressive, and concise for natural voice conversation.",
                        "preferredModel" to MODEL_PRIMARY,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val profile = userDocRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl,
                    role = expectedRole,
                    accountStatus = "active",
                    sessionVersion = 1L,
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.GET, path, userId)
                }
        )
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val path = "users"
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun updateUserAccountStatus(targetUserId: String, newStatus: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val safeStatus = if (newStatus == "suspended") "suspended" else "active"
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "accountStatus" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeUserSession(targetUserId: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "sessionVersion" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeVoiceSettings(userId: String): Flow<VoiceSettings> = flow {
        val path = "users/$userId/voice_settings/default"
        emitAll(
            db.collection("users").document(userId)
                .collection("voice_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(VoiceSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: VoiceSettings(id = "default", userId = userId)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.GET, path, userId)
                }
        )
    }

    suspend fun updateVoiceSettings(userId: String, settings: VoiceSettings): Result<Unit> {
        val docPath = "users/$userId/voice_settings/default"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val wakePhrase = settings.wakePhrase.trim().ifBlank { "Hey Aaiyra" }.take(40)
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

            db.collection("users").document(userId)
                .collection("voice_settings").document("default")
                .update(
                    mapOf(
                        "wakeWordEnabled" to settings.wakeWordEnabled,
                        "wakePhrase" to wakePhrase,
                        "autoListenLoop" to settings.autoListenLoop,
                        "voiceSpeed" to speed,
                        "voicePitch" to pitch,
                        "voiceProfile" to voiceProfile,
                        "speakingStyle" to speakingStyle,
                        "languageMode" to languageMode,
                        "personaPrompt" to persona,
                        "preferredModel" to model,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSessions(userId: String): Flow<List<AssistantSession>> = flow {
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId)
                .collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AssistantSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun createSession(userId: String, title: String, mode: String): Result<String> {
        val sessionsPath = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(userId).collection("sessions").document()
            val safeTitle = title.trim().ifBlank { "Live Voice Session" }.take(120)
            val safeMode = if (mode == "chat") "chat" else "voice"
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "mode" to safeMode,
                    "messageCount" to 0L,
                    "lastMessagePreview" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, sessionsPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val sessionPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val sessionRef = db.collection("users").document(userId).collection("sessions").document(sessionId)
            val messages = sessionRef.collection("messages").limit(50).get().await()
            messages.documents.forEach { it.reference.delete().await() }
            sessionRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, sessionPath)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String, sessionId: String): Flow<List<AssistantMessage>> = flow {
        val path = "users/$userId/sessions/$sessionId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("sessions").document(sessionId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AssistantMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun appendMessage(
        userId: String,
        sessionId: String,
        sender: String,
        text: String,
        modelUsed: String?,
        latencyMs: Long,
        voiceInput: Boolean,
        sessionMode: String,
    ): Result<Unit> {
        val messageCollectionPath = "users/$userId/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanText = text.trim().take(8000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
            val safeSender = if (sender == "aaiyra") "aaiyra" else "user"
            val safeLatency = latencyMs.coerceIn(0L, 120_000L)

            val sessionRef = db.collection("users").document(userId).collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document()

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "sessionId" to sessionId,
                "sender" to safeSender,
                "text" to cleanText,
                "latencyMs" to safeLatency,
                "voiceInput" to voiceInput,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!modelUsed.isNullOrBlank()) {
                payload["modelUsed"] = modelUsed.take(64)
            }
            msgRef.set(payload).await()

            val preview = cleanText.take(300)
            val sessionTitleUpdate = if (safeSender == "user") cleanText.take(48) else null
            val sessionUpdate = mutableMapOf<String, Any>(
                "mode" to if (sessionMode == "chat") "chat" else "voice",
                "messageCount" to FieldValue.increment(1L),
                "lastMessagePreview" to preview,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (sessionTitleUpdate != null && sessionTitleUpdate.isNotBlank()) {
                sessionUpdate["title"] = sessionTitleUpdate
            }
            sessionRef.update(sessionUpdate).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, messageCollectionPath)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(userId: String): Flow<List<AuditLog>> = flow {
        val path = "users/$userId/audit_logs"
        emitAll(
            db.collection("users").document(userId)
                .collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun recordAuditLog(
        userId: String,
        action: String,
        detail: String,
        status: String = "success",
    ): Result<Unit> {
        val path = "users/$userId/audit_logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeStatus = when (status) {
                "warning", "error", "security" -> status
                else -> "success"
            }
            db.collection("users").document(userId)
                .collection("audit_logs")
                .document()
                .set(
                    mapOf(
                        "userId" to uid,
                        "action" to action.trim().ifBlank { "event" }.take(80),
                        "detail" to detail.trim().take(500),
                        "status" to safeStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeOwnerConfig(): Flow<OwnerConfig> = flow {
        val path = "owner_configs/system"
        emitAll(
            db.collection("owner_configs").document("system")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(OwnerConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: OwnerConfig(id = "system")
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.GET, path, auth.currentUser?.uid ?: "")
                }
        )
    }

    suspend fun saveOwnerConfig(config: OwnerConfig): Result<Unit> {
        val path = "owner_configs/system"
        return try {
            val docRef = db.collection("owner_configs").document("system")
            val existing = docRef.get().await()
            val primary = when (config.defaultPrimaryModel) {
                "gemini-3.8-flash", MODEL_FALLBACK -> config.defaultPrimaryModel
                else -> MODEL_PRIMARY
            }
            val voiceProfile = when (config.defaultVoiceProfile) {
                "female_crisp", "female_calm" -> config.defaultVoiceProfile
                else -> "female_warm"
            }
            val speakingStyle = when (config.defaultSpeakingStyle) {
                "professional", "energetic", "calm" -> config.defaultSpeakingStyle
                else -> "warm"
            }
            val quota = config.maxDailyRequestsPerUser.coerceIn(1L, 10_000L)
            val minVersion = config.minimumSupportedVersion.trim().ifBlank { "1.0.0" }.take(24)
            val releaseTag = config.latestReleaseTag.trim().ifBlank { "v1.0.0" }.take(32)
            val releaseNotes = config.releaseNotes.take(1000)
            val notice = config.systemNotice.take(500)
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "ownerEmail" to (auth.currentUser?.email ?: OWNER_BOOTSTRAP_EMAIL),
                        "maintenanceMode" to config.maintenanceMode,
                        "wakeWordGlobalEnabled" to config.wakeWordGlobalEnabled,
                        "defaultPrimaryModel" to primary,
                        "defaultFallbackModel" to MODEL_FALLBACK,
                        "defaultVoiceProfile" to voiceProfile,
                        "defaultSpeakingStyle" to speakingStyle,
                        "maxDailyRequestsPerUser" to quota,
                        "minimumSupportedVersion" to minVersion,
                        "latestReleaseTag" to releaseTag,
                        "releaseNotes" to releaseNotes,
                        "systemNotice" to notice,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "maintenanceMode" to config.maintenanceMode,
                        "wakeWordGlobalEnabled" to config.wakeWordGlobalEnabled,
                        "defaultPrimaryModel" to primary,
                        "defaultFallbackModel" to MODEL_FALLBACK,
                        "defaultVoiceProfile" to voiceProfile,
                        "defaultSpeakingStyle" to speakingStyle,
                        "maxDailyRequestsPerUser" to quota,
                        "minimumSupportedVersion" to minVersion,
                        "latestReleaseTag" to releaseTag,
                        "releaseNotes" to releaseNotes,
                        "systemNotice" to notice,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun rethrowOrLogFirestore(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
