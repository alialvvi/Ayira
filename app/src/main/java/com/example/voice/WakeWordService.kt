package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Locale

private const val TAG = "WakeWordService"
private const val CHANNEL_ID = "aaiyra_wake_word_channel"
private const val NOTIFICATION_ID = 4102
private const val ACTION_STOP_SERVICE = "com.example.voice.ACTION_STOP_WAKE_WORD"

class WakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            Log.w(TAG, "RECORD_AUDIO permission missing; stopping WakeWordService.")
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!running) {
            running = true
            VoiceSessionBridge.setServiceRunning(true)
            scheduleListenRestart(delayMs = 200L)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        VoiceSessionBridge.setServiceRunning(false)
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
        super.onDestroy()
    }

    private fun scheduleListenRestart(delayMs: Long) {
        if (!running) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startWakeListenCycle() }, delayMs)
    }

    private fun startWakeListenCycle() {
        if (!running) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "SpeechRecognizer unavailable for wake-word detection.")
            stopSelf()
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    val delay = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 900L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            stopSelf()
                            return
                        }
                        else -> 500L
                    }
                    scheduleListenRestart(delay)
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    handleTranscript(spoken, isFinal = true)
                    scheduleListenRestart(450L)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    handleTranscript(partial, isFinal = false)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        try {
            speechRecognizer?.startListening(recognizerIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start wake-word listening cycle", e)
            scheduleListenRestart(1200L)
        }
    }

    private fun handleTranscript(transcript: String, isFinal: Boolean) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        VoiceSessionBridge.updateHeardPreview(clean)

        val lower = clean.lowercase(Locale.ROOT)
        val configuredPhrase = VoiceSessionBridge.wakePhrase.value.lowercase(Locale.ROOT)
        val assistantLower = VoiceSessionBridge.assistantName.value.lowercase(Locale.ROOT)
        val wakeCandidates = listOf(
            configuredPhrase,
            "hey $assistantLower",
            assistantLower,
        ).distinct()
        val matched = wakeCandidates.firstOrNull { candidate ->
            candidate.isNotBlank() && lower.contains(candidate)
        }

        if (matched != null && isFinal) {
            val idx = lower.indexOf(matched)
            val remainder = clean.substring((idx + matched.length).coerceAtMost(clean.length)).trim()
            VoiceSessionBridge.emitWakeTrigger(remainder)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_word_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WakeWordService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeAssistant = VoiceSessionBridge.assistantName.value
        val activeWake = VoiceSessionBridge.wakePhrase.value
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$activeAssistant is listening for wake phrase")
            .setContentText("Say \"$activeWake\" to start real-time voice.")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Pause", stopPending)
            .build()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }
    }
}
