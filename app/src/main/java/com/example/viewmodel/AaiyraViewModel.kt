package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.NativeActionExecutor
import com.example.data.AaiyraRepository
import com.example.data.AiRepository
import com.example.data.LOCAL_PROFILE_ID
import com.example.model.AssistantMessage
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.GeminiHealthResult
import com.example.model.OwnerConfig
import com.example.model.PendingNativeAction
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceOrbPhase
import com.example.model.VoiceSettings
import com.example.model.buildPersonalizedGreeting
import com.example.voice.NetworkMonitor
import com.example.voice.VoiceEngine
import com.example.voice.VoiceSessionBridge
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
    private val networkMonitor: NetworkMonitor,
    val isOwner: Boolean = false,
) : ViewModel() {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _orbPhase = MutableStateFlow(VoiceOrbPhase.IDLE)
    val orbPhase: StateFlow<VoiceOrbPhase> = _orbPhase.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingNativeAction?>(null)
    val pendingAction: StateFlow<PendingNativeAction?> = _pendingAction.asStateFlow()

    private val _geminiHealth = MutableStateFlow<GeminiHealthResult?>(null)
    val geminiHealth: StateFlow<GeminiHealthResult?> = _geminiHealth.asStateFlow()

    private val _testingGemini = MutableStateFlow(false)
    val testingGemini: StateFlow<Boolean> = _testingGemini.asStateFlow()

    private val _greetingPreview = MutableStateFlow<String?>(null)
    val greetingPreview: StateFlow<String?> = _greetingPreview.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val wakeServiceActive: StateFlow<Boolean> = VoiceSessionBridge.wakeServiceActive
    val wakeHeardPreview: StateFlow<String> = VoiceSessionBridge.wakeHeardText

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapError(it, "Failed to load local assistant profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()

    val voiceSettingsState: StateFlow<UiState<VoiceSettings>> = repository.observeVoiceSettings()
        .map<VoiceSettings, UiState<VoiceSettings>> { settings ->
            voiceEngine.updateVoiceParams(
                speed = settings.voiceSpeed.toFloat(),
                pitch = settings.voicePitch.toFloat(),
                profile = settings.voiceProfile,
                style = settings.speakingStyle,
                language = settings.languageMode,
            )
            VoiceSessionBridge.updateWakePhrase(settings.wakePhrase)
            VoiceSessionBridge.updateAssistantName(settings.effectiveAssistantName())
            UiState.Success(settings)
        }
        .catch { emit(unwrapError(it, "Failed to load voice settings")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sessionsState: StateFlow<UiState<List<AssistantSession>>> = repository.observeSessions()
        .map<List<AssistantSession>, UiState<List<AssistantSession>>> { sessions ->
            if (_activeSessionId.value == null && sessions.isNotEmpty()) {
                _activeSessionId.value = sessions.first().id
            }
            UiState.Success(sessions)
        }
        .catch { emit(unwrapError(it, "Failed to load sessions")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<AssistantMessage>>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf<UiState<List<AssistantMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(sessionId)
                    .map<List<AssistantMessage>, UiState<List<AssistantMessage>>> { UiState.Success(it) }
                    .catch { emit(unwrapError(it, "Failed to load messages")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = repository.observeAuditLogs()
        .map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
        .catch { emit(unwrapError(it, "Failed to load activity logs")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ownerConfigState: StateFlow<UiState<OwnerConfig>> =
        MutableStateFlow<UiState<OwnerConfig>>(UiState.Success(repository.defaultOwnerConfig())).asStateFlow()

    private var activeInferenceJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureLocalDefaults()
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Settings initialization failed" }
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
            repository.createSession(title, mode)
                .onSuccess { newId -> _activeSessionId.value = newId }
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Could not create session" }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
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

    fun confirmPendingAction(context: Context) {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        NativeActionExecutor.execute(context, action)
            .onSuccess { msg ->
                _statusBanner.value = msg
                viewModelScope.launch {
                    repository.recordAuditLog("Native Action Executed", msg, "success")
                }
            }
            .onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not execute action"
                viewModelScope.launch {
                    repository.recordAuditLog("Native Action Failed", e.localizedMessage ?: "Error", "warning")
                }
            }
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    private fun currentAssistantName(): String =
        (voiceSettingsState.value as? UiState.Success)?.data?.effectiveAssistantName()
            ?: DEFAULT_ASSISTANT_NAME

    fun sendPrompt(rawPrompt: String, voiceInput: Boolean) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        val activeAssistantName = currentAssistantName()

        if (!isOnline.value) {
            _orbPhase.value = VoiceOrbPhase.ERROR
            _statusBanner.value = "You are offline. $activeAssistantName will reconnect automatically when internet returns."
            return
        }

        // Detect Android native actions (app launch, call, WhatsApp, Gmail) and ask explicit confirmation
        NativeActionExecutor.detectActionFromPrompt(prompt)?.let { detected ->
            _pendingAction.value = detected
            if (voiceInput) {
                _orbPhase.value = VoiceOrbPhase.SPEAKING
                voiceEngine.enqueueSpeechSentence("${detected.title}. ${detected.summary}. Please tap confirm to proceed.", flushExisting = true)
            }
            return
        }

        activeInferenceJob?.cancel()
        voiceEngine.stopSpeaking()
        _statusBanner.value = null
        _orbPhase.value = VoiceOrbPhase.THINKING
        _streamingReply.value = ""

        activeInferenceJob = viewModelScope.launch {
            try {
                val sessionMode = if (voiceInput) "voice" else "chat"
                val sessionId = _activeSessionId.value ?: run {
                    val created = repository.createSession(prompt.take(48), sessionMode)
                    created.getOrElse { err ->
                        _orbPhase.value = VoiceOrbPhase.ERROR
                        _statusBanner.value = err.localizedMessage ?: "Session error"
                        return@launch
                    }.also { _activeSessionId.value = it }
                }

                val currentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
                repository.appendMessage(
                    sessionId = sessionId,
                    sender = "user",
                    text = prompt,
                    modelUsed = null,
                    latencyMs = 0L,
                    voiceInput = voiceInput,
                    sessionMode = sessionMode,
                )

                val settings = (voiceSettingsState.value as? UiState.Success)?.data
                    ?: VoiceSettings(userId = LOCAL_PROFILE_ID)

                var finalReply = ""
                var modelUsed = settings.preferredModel
                var latencyMs = 0L
                val speechSentenceBuffer = StringBuilder()
                var firstChunkSpoken = false

                aiRepository.streamAssistantReply(
                    userPrompt = prompt,
                    historyMessages = currentHistory,
                    personaPrompt = settings.personaPrompt,
                    speakingStyle = settings.speakingStyle,
                    languageMode = settings.languageMode,
                    preferredModel = settings.preferredModel,
                    assistantName = settings.effectiveAssistantName(),
                    userPreferredName = settings.effectiveUserName(),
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
                        sessionId = sessionId,
                        sender = "aaiyra",
                        text = finalReply,
                        modelUsed = modelUsed,
                        latencyMs = latencyMs,
                        voiceInput = voiceInput,
                        sessionMode = sessionMode,
                    )
                    repository.recordAuditLog(
                        action = if (voiceInput) "Live Voice Turn" else "Chat Turn",
                        detail = "$modelUsed responded in ${latencyMs}ms",
                        status = "success",
                    )
                }
                _streamingReply.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini streaming timed out", e)
                _orbPhase.value = VoiceOrbPhase.ERROR
                _statusBanner.value = "$activeAssistantName timed out waiting for Gemini. Please try again."
                repository.recordAuditLog("AI Timeout", e.message ?: "Timed out", "warning")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini inference failed", e)
                _orbPhase.value = VoiceOrbPhase.ERROR
                _statusBanner.value = e.localizedMessage ?: "Failed to reach Gemini AI."
                repository.recordAuditLog("AI Failure", e.localizedMessage ?: "Unknown", "error")
            }
        }
    }

    fun testGeminiConnection() {
        // Owner-only action: disabled unless secure backend authorization is verified.
        if (!isOwner) return
        viewModelScope.launch {
            _testingGemini.value = true
            val config = (ownerConfigState.value as? UiState.Success)?.data ?: OwnerConfig()
            val result = aiRepository.testConnection(config.defaultPrimaryModel)
            _geminiHealth.value = result
            _testingGemini.value = false
            repository.recordAuditLog(
                action = "Gemini Health Test",
                detail = "${result.modelUsed}: ${result.message} (${result.latencyMs}ms)",
                status = if (result.healthy) "success" else "error",
            )
        }
    }

    fun toggleUserSuspension(@Suppress("UNUSED_PARAMETER") targetUser: UserProfile) {
        // Disabled unless secure backend Owner authorization is verified.
        if (!isOwner) return
    }

    fun revokeUserSession(@Suppress("UNUSED_PARAMETER") targetUser: UserProfile) {
        // Disabled unless secure backend Owner authorization is verified.
        if (!isOwner) return
    }

    fun saveOwnerConfig(@Suppress("UNUSED_PARAMETER") updated: OwnerConfig) {
        // Disabled unless secure backend Owner authorization is verified.
        if (!isOwner) return
    }

    fun previewPersonalizedGreeting(overrideSettings: VoiceSettings? = null) {
        val settings = overrideSettings
            ?: (voiceSettingsState.value as? UiState.Success)?.data
            ?: VoiceSettings(userId = LOCAL_PROFILE_ID)
        voiceEngine.updateVoiceParams(
            speed = settings.voiceSpeed.toFloat(),
            pitch = settings.voicePitch.toFloat(),
            profile = settings.voiceProfile,
            style = settings.speakingStyle,
            language = settings.languageMode,
        )
        val greeting = buildPersonalizedGreeting(
            assistantName = settings.effectiveAssistantName(),
            userPreferredName = settings.effectiveUserName(),
            languageMode = settings.languageMode,
        )
        _greetingPreview.value = greeting
        _orbPhase.value = VoiceOrbPhase.SPEAKING
        voiceEngine.enqueueSpeechSentence(greeting, flushExisting = true)
    }

    fun saveVoiceSettings(updated: VoiceSettings) {
        viewModelScope.launch {
            repository.updateVoiceSettings(updated)
                .onSuccess {
                    val savedAssistantName = updated.effectiveAssistantName()
                    val savedUserName = updated.effectiveUserName()
                    voiceEngine.updateVoiceParams(
                        speed = updated.voiceSpeed.toFloat(),
                        pitch = updated.voicePitch.toFloat(),
                        profile = updated.voiceProfile,
                        style = updated.speakingStyle,
                        language = updated.languageMode,
                    )
                    VoiceSessionBridge.updateWakePhrase(updated.wakePhrase)
                    VoiceSessionBridge.updateAssistantName(savedAssistantName)
                    val greeting = buildPersonalizedGreeting(
                        assistantName = savedAssistantName,
                        userPreferredName = savedUserName,
                        languageMode = updated.languageMode,
                    )
                    _greetingPreview.value = greeting
                    _statusBanner.value = if (savedUserName.isNotEmpty()) {
                        "Saved! $savedAssistantName is now personalized for $savedUserName."
                    } else {
                        "Saved! Identity updated to $savedAssistantName."
                    }
                    repository.recordAuditLog(
                        action = "Identity & Voice Updated",
                        detail = "Assistant: $savedAssistantName, User: ${savedUserName.ifEmpty { "Default" }}, Wake: ${updated.wakePhrase}, Model: ${updated.preferredModel}",
                        status = "success",
                    )
                }
                .onFailure { e ->
                    _statusBanner.value = e.localizedMessage ?: "Failed to save settings"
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

    private fun unwrapError(error: Throwable, fallbackMsg: String): UiState.Error {
        if (error is CancellationException) throw error
        Log.w(TAG, fallbackMsg, error)
        return UiState.Error(error.message ?: fallbackMsg)
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
        networkMonitor.release()
    }
}
