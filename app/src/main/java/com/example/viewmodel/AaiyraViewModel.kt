package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AaiyraRepository
import com.example.data.AiRepository
import com.example.model.AssistantMessage
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.OwnerConfig
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceOrbPhase
import com.example.model.VoiceSettings
import com.example.voice.VoiceEngine
import com.example.voice.VoiceSessionBridge
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AaiyraViewModel"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class AaiyraViewModel(
    private val repository: AaiyraRepository,
    private val aiRepository: AiRepository,
    private val voiceEngine: VoiceEngine,
    private val currentUserId: String,
    val isOwner: Boolean,
) : ViewModel() {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _orbPhase = MutableStateFlow(VoiceOrbPhase.IDLE)
    val orbPhase: StateFlow<VoiceOrbPhase> = _orbPhase.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val wakeServiceActive: StateFlow<Boolean> = VoiceSessionBridge.wakeServiceActive
    val wakeHeardPreview: StateFlow<String> = VoiceSessionBridge.wakeHeardText

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to observe user profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val voiceSettingsState: StateFlow<UiState<VoiceSettings>> = repository.observeVoiceSettings(currentUserId)
        .map<VoiceSettings, UiState<VoiceSettings>> { settings ->
            voiceEngine.updateVoiceParams(settings.voiceSpeed.toFloat(), settings.voicePitch.toFloat())
            VoiceSessionBridge.updateWakePhrase(settings.wakePhrase)
            UiState.Success(settings)
        }
        .catch { emit(unwrapFirestoreError(it, "Failed to load voice settings")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sessionsState: StateFlow<UiState<List<AssistantSession>>> = repository.observeSessions(currentUserId)
        .map<List<AssistantSession>, UiState<List<AssistantSession>>> { sessions ->
            if (_activeSessionId.value == null && sessions.isNotEmpty()) {
                _activeSessionId.value = sessions.first().id
            }
            UiState.Success(sessions)
        }
        .catch { emit(unwrapFirestoreError(it, "Failed to load sessions")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<AssistantMessage>>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, sessionId)
                    .map<List<AssistantMessage>, UiState<List<AssistantMessage>>> { UiState.Success(it) }
                    .catch { emit(unwrapFirestoreError(it, "Failed to load messages")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = repository.observeAuditLogs(currentUserId)
        .map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load audit logs")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ownerConfigState: StateFlow<UiState<OwnerConfig>> = if (isOwner) {
        repository.observeOwnerConfig()
            .map<OwnerConfig, UiState<OwnerConfig>> { UiState.Success(it) }
            .catch { emit(unwrapFirestoreError(it, "Failed to load owner config")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        MutableStateFlow(UiState.Success(OwnerConfig())).asStateFlow()
    }

    private var activeInferenceJob: Job? = null

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfileAndDefaults(user)
                    .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Profile sync failed" }
            }
        }

        viewModelScope.launch {
            VoiceSessionBridge.wakeTriggerEvents.collect { remainderPrompt ->
                if (remainderPrompt.isNotBlank()) {
                    sendPrompt(remainderPrompt, voiceInput = true)
                } else {
                    startVoiceTurn()
                }
            }
        }

        voiceEngine.setOnSpeechCompleted {
            val settings = (voiceSettingsState.value as? UiState.Success)?.data
            if (_orbPhase.value == VoiceOrbPhase.SPEAKING) {
                if (settings?.autoListenLoop == true) {
                    startVoiceTurn()
                } else {
                    _orbPhase.value = VoiceOrbPhase.IDLE
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
    }

    fun startNewSession(mode: String = "voice") {
        viewModelScope.launch {
            val title = if (mode == "voice") "Live Voice Session" else "New Chat"
            repository.createSession(currentUserId, title, mode)
                .onSuccess { newId -> _activeSessionId.value = newId }
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Could not create session" }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(currentUserId, sessionId)
                .onSuccess {
                    if (_activeSessionId.value == sessionId) {
                        _activeSessionId.value = null
                    }
                }
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Could not delete session" }
        }
    }

    fun startVoiceTurn() {
        activeInferenceJob?.cancel()
        voiceEngine.stopSpeaking()
        _streamingReply.value = ""
        _statusBanner.value = null
        _orbPhase.value = VoiceOrbPhase.LISTENING

        voiceEngine.startListening(
            onFinalResult = { spokenText ->
                sendPrompt(spokenText, voiceInput = true)
            },
            onError = { errMsg ->
                _orbPhase.value = VoiceOrbPhase.IDLE
                _statusBanner.value = errMsg
            }
        )
    }

    fun stopVoiceActivity() {
        activeInferenceJob?.cancel()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        _orbPhase.value = VoiceOrbPhase.IDLE
    }

    fun sendPrompt(rawPrompt: String, voiceInput: Boolean) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        activeInferenceJob?.cancel()
        voiceEngine.stopSpeaking()
        _statusBanner.value = null
        _orbPhase.value = VoiceOrbPhase.THINKING
        _streamingReply.value = ""

        activeInferenceJob = viewModelScope.launch {
            try {
                val sessionMode = if (voiceInput) "voice" else "chat"
                val sessionId = _activeSessionId.value ?: run {
                    val created = repository.createSession(currentUserId, prompt.take(48), sessionMode)
                    created.getOrElse { err ->
                        _orbPhase.value = VoiceOrbPhase.ERROR
                        _statusBanner.value = err.localizedMessage ?: "Session error"
                        return@launch
                    }.also { _activeSessionId.value = it }
                }

                val currentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
                repository.appendMessage(
                    userId = currentUserId,
                    sessionId = sessionId,
                    sender = "user",
                    text = prompt,
                    modelUsed = null,
                    latencyMs = 0L,
                    voiceInput = voiceInput,
                    sessionMode = sessionMode,
                )

                val settings = (voiceSettingsState.value as? UiState.Success)?.data
                    ?: VoiceSettings(userId = currentUserId)

                var finalReply = ""
                var modelUsed = settings.preferredModel
                var latencyMs = 0L
                val speechSentenceBuffer = StringBuilder()
                var firstChunkSpoken = false

                aiRepository.streamAssistantReply(
                    userPrompt = prompt,
                    historyMessages = currentHistory,
                    personaPrompt = settings.personaPrompt,
                    preferredModel = settings.preferredModel,
                ).collect { chunk ->
                    _streamingReply.value = chunk.accumulatedText
                    modelUsed = chunk.modelUsed
                    latencyMs = chunk.latencyMs

                    if (voiceInput && chunk.newDelta.isNotEmpty()) {
                        speechSentenceBuffer.append(chunk.newDelta)
                        val buffered = speechSentenceBuffer.toString()
                        val boundaryIdx = findSentenceBoundary(buffered)
                        if (boundaryIdx > 0) {
                            val readySentence = buffered.substring(0, boundaryIdx).trim()
                            speechSentenceBuffer.delete(0, boundaryIdx)
                            if (readySentence.isNotEmpty()) {
                                _orbPhase.value = VoiceOrbPhase.SPEAKING
                                voiceEngine.enqueueSpeechSentence(
                                    readySentence,
                                    flushExisting = !firstChunkSpoken
                                )
                                firstChunkSpoken = true
                            }
                        }
                    }

                    if (chunk.completed) {
                        finalReply = chunk.accumulatedText.trim()
                    }
                }

                if (voiceInput) {
                    val remaining = speechSentenceBuffer.toString().trim()
                    if (remaining.isNotEmpty()) {
                        _orbPhase.value = VoiceOrbPhase.SPEAKING
                        voiceEngine.enqueueSpeechSentence(
                            remaining,
                            flushExisting = !firstChunkSpoken
                        )
                    } else if (!firstChunkSpoken) {
                        _orbPhase.value = VoiceOrbPhase.IDLE
                    }
                } else {
                    _orbPhase.value = VoiceOrbPhase.IDLE
                }

                if (finalReply.isNotBlank()) {
                    repository.appendMessage(
                        userId = currentUserId,
                        sessionId = sessionId,
                        sender = "aaiyra",
                        text = finalReply,
                        modelUsed = modelUsed,
                        latencyMs = latencyMs,
                        voiceInput = voiceInput,
                        sessionMode = sessionMode,
                    )
                    repository.recordAuditLog(
                        userId = currentUserId,
                        action = if (voiceInput) "Live Voice Turn" else "Chat Turn",
                        detail = "$modelUsed responded in ${latencyMs}ms",
                        status = "success",
                    )
                }
                _streamingReply.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini streaming timed out", e)
                _orbPhase.value = VoiceOrbPhase.ERROR
                _statusBanner.value = "Aaiyra timed out waiting for Gemini. Please try again."
                repository.recordAuditLog(currentUserId, "AI Timeout", e.message ?: "Timed out", "warning")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini inference failed", e)
                _orbPhase.value = VoiceOrbPhase.ERROR
                _statusBanner.value = e.localizedMessage ?: "Failed to reach Gemini AI."
                repository.recordAuditLog(currentUserId, "AI Failure", e.localizedMessage ?: "Unknown", "error")
            }
        }
    }

    fun saveVoiceSettings(updated: VoiceSettings) {
        viewModelScope.launch {
            repository.updateVoiceSettings(currentUserId, updated)
                .onSuccess {
                    voiceEngine.updateVoiceParams(updated.voiceSpeed.toFloat(), updated.voicePitch.toFloat())
                    VoiceSessionBridge.updateWakePhrase(updated.wakePhrase)
                    _statusBanner.value = "Voice settings synced to cloud."
                    repository.recordAuditLog(
                        currentUserId,
                        "Voice Settings Updated",
                        "Model: ${updated.preferredModel}, Wake: ${updated.wakeWordEnabled}",
                        "success",
                    )
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage ?: "Failed to save settings"
                }
        }
    }

    fun saveOwnerConfig(updated: OwnerConfig) {
        if (!isOwner) return
        viewModelScope.launch {
            repository.saveOwnerConfig(updated)
                .onSuccess {
                    _statusBanner.value = "Owner system controls updated."
                    repository.recordAuditLog(
                        currentUserId,
                        "Owner Config Updated",
                        "Primary: ${updated.defaultPrimaryModel}, Quota: ${updated.maxDailyRequestsPerUser}",
                        "success",
                    )
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage ?: "Owner config save failed"
                }
        }
    }

    private fun findSentenceBoundary(text: String): Int {
        for (i in text.indices) {
            val ch = text[i]
            if ((ch == '.' || ch == '!' || ch == '?' || ch == '\n') && i >= 12) {
                return i + 1
            }
        }
        return -1
    }

    private fun unwrapFirestoreError(error: Throwable, fallbackMsg: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMsg, rootError)
        return UiState.Error(rootError.message ?: fallbackMsg)
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
