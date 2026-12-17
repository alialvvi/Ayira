package com.example.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object VoiceSessionBridge {
    private val _wakeServiceActive = MutableStateFlow(false)
    val wakeServiceActive: StateFlow<Boolean> = _wakeServiceActive.asStateFlow()

    private val _wakePhrase = MutableStateFlow("Hey Aaiyra")
    val wakePhrase: StateFlow<String> = _wakePhrase.asStateFlow()

    private val _wakeHeardText = MutableStateFlow("")
    val wakeHeardText: StateFlow<String> = _wakeHeardText.asStateFlow()

    private val _wakeTriggerEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeTriggerEvents: SharedFlow<String> = _wakeTriggerEvents.asSharedFlow()

    fun setServiceRunning(running: Boolean) {
        _wakeServiceActive.value = running
    }

    fun updateWakePhrase(phrase: String) {
        if (phrase.isNotBlank()) {
            _wakePhrase.value = phrase.trim()
        }
    }

    fun updateHeardPreview(transcript: String) {
        _wakeHeardText.value = transcript
    }

    fun emitWakeTrigger(remainderPrompt: String) {
        _wakeTriggerEvents.tryEmit(remainderPrompt)
    }
}
