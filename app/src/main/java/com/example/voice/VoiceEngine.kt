package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceEngine"

class VoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var speechSpeed = 1.0f
    private var speechPitch = 1.08f
    private var voiceProfile = "female_warm"
    private var speakingStyle = "warm"
    private var languageMode = "auto"

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null
    private var onSpeechCompletedCallback: (() -> Unit)? = null
    private var activeUtteranceCount = 0
    private var pendingUtteranceOnReady: String? = null

    init {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                applyVoiceConfiguration()
                pendingUtteranceOnReady?.let { queued ->
                    pendingUtteranceOnReady = null
                    enqueueSpeechSentence(queued, flushExisting = true)
                }
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
                            if (activeUtteranceCount == 0) {
                                _isSpeaking.value = false
                                _audioLevel.value = 0f
                                onSpeechCompletedCallback?.invoke()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
                            if (activeUtteranceCount == 0) {
                                _isSpeaking.value = false
                                _audioLevel.value = 0f
                            }
                        }
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech initialization returned status=$status")
            }
        }
    }

    fun updateVoiceParams(
        speed: Float,
        pitch: Float,
        profile: String = voiceProfile,
        style: String = speakingStyle,
        language: String = languageMode,
    ) {
        speechSpeed = speed.coerceIn(0.5f, 2.0f)
        speechPitch = pitch.coerceIn(0.5f, 2.0f)
        voiceProfile = profile
        speakingStyle = style
        languageMode = language
        if (ttsReady) {
            applyVoiceConfiguration()
        }
    }

    private fun applyVoiceConfiguration() {
        val tts = textToSpeech ?: return
        val targetLocale = when (languageMode) {
            "urdu" -> Locale("ur", "PK")
            else -> Locale.US
        }
        tts.language = targetLocale

        val styleRateMultiplier = when (speakingStyle) {
            "energetic" -> 1.08f
            "calm" -> 0.92f
            "professional" -> 1.0f
            else -> 0.98f
        }
        val profilePitchOffset = when (voiceProfile) {
            "female_crisp" -> 0.06f
            "female_calm" -> -0.04f
            else -> 0.04f
        }

        tts.setSpeechRate((speechSpeed * styleRateMultiplier).coerceIn(0.5f, 2.0f))
        tts.setPitch((speechPitch + profilePitchOffset).coerceIn(0.6f, 1.8f))

        val preferredFemale = selectExpressiveFemaleVoice(tts.voices, targetLocale)
        if (preferredFemale != null) {
            tts.voice = preferredFemale
        }
    }

    private fun selectExpressiveFemaleVoice(voices: Set<Voice>?, locale: Locale): Voice? {
        if (voices.isNullOrEmpty()) return null
        val localeMatches = voices.filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
        val pool = localeMatches.ifEmpty { voices.filter { it.locale.language == locale.language } }
        val femaleHints = listOf("female", "sfg", "iob", "sfb", "tpf", "iol", "neural", "wavenet")
        return pool.firstOrNull { v ->
            val lower = v.name.lowercase(Locale.ROOT)
            femaleHints.any { hint -> lower.contains(hint) }
        } ?: pool.firstOrNull()
    }

    fun startListening(
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError("Speech recognition is not available on this device.")
                return@post
            }
            onFinalResultCallback = onFinalResult
            onErrorCallback = onError
            _partialTranscript.value = ""

            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }

                    override fun onBeginningOfSpeech() {
                        _audioLevel.value = 0.25f
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _audioLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio capture failed."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK -> "Speech network error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
                            else -> "Speech recognition error ($error)."
                        }
                        onErrorCallback?.invoke(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        _partialTranscript.value = text
                        if (text.isNotEmpty()) {
                            onFinalResultCallback?.invoke(text)
                        } else {
                            onErrorCallback?.invoke("Could not transcribe speech.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val recognitionLang = when (languageMode) {
                "urdu" -> "ur-PK"
                "english", "roman_urdu" -> "en-US"
                else -> Locale.getDefault().toLanguageTag()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognitionLang)
            }
            speechRecognizer?.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _audioLevel.value = 0f
            speechRecognizer?.stopListening()
        }
    }

    fun enqueueSpeechSentence(sentence: String, flushExisting: Boolean = false) {
        val clean = sentence
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()
        if (clean.isEmpty()) return
        if (!ttsReady) {
            if (flushExisting) {
                pendingUtteranceOnReady = clean
            }
            return
        }

        mainHandler.post {
            if (flushExisting) {
                activeUtteranceCount = 0
            }
            activeUtteranceCount += 1
            _isSpeaking.value = true
            val queueMode = if (flushExisting) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            textToSpeech?.speak(clean, queueMode, null, UUID.randomUUID().toString())
        }
    }

    fun setOnSpeechCompleted(callback: (() -> Unit)?) {
        onSpeechCompletedCallback = callback
    }

    fun stopSpeaking() {
        mainHandler.post {
            activeUtteranceCount = 0
            _isSpeaking.value = false
            _audioLevel.value = 0f
            textToSpeech?.stop()
        }
    }

    fun release() {
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
        }
    }
}
