package com.example.data

import android.util.Log
import com.example.model.AiStreamChunk
import com.example.model.AssistantMessage
import com.example.model.GeminiHealthResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
const val MODEL_PRIMARY = "gemini-4-hydrogen"
const val MODEL_FALLBACK = "gemini-3.5-flash-lite"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiRepository {

    private val coreSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are Aaiyra, a warm, expressive, intelligent female AI voice and workspace assistant.
                You fluently understand and respond in English, Urdu (اردو), and Roman Urdu based on the user's language preference or query language.
                Keep spoken responses natural, crisp, and direct (typically 1 to 3 sentences unless the user asks for depth).
                Avoid markdown symbols like asterisks or bullet characters when replying to voice queries so speech synthesis sounds natural.
                Never fabricate device state, permissions, or external actions you did not execute.
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = coreSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = MODEL_PRIMARY, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = MODEL_FALLBACK, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun testConnection(modelName: String = MODEL_PRIMARY): GeminiHealthResult {
        val startMs = System.currentTimeMillis()
        val targetModel = if (modelName == MODEL_FALLBACK) fallbackModel else primaryModel
        val targetName = if (modelName == MODEL_FALLBACK) MODEL_FALLBACK else MODEL_PRIMARY
        return try {
            val response = withTimeout(15_000L) {
                targetModel.generateContent("Reply with 'Aaiyra neural link verified' in 5 words or fewer.")
            }
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val text = response.text.orEmpty().trim()
            if (text.isNotEmpty()) {
                GeminiHealthResult(
                    healthy = true,
                    modelUsed = targetName,
                    latencyMs = latency,
                    message = text,
                )
            } else {
                GeminiHealthResult(
                    healthy = false,
                    modelUsed = targetName,
                    latencyMs = latency,
                    message = "Empty response from $targetName",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            Log.e(TAG, "Gemini connection test failed", e)
            GeminiHealthResult(
                healthy = false,
                modelUsed = targetName,
                latencyMs = latency,
                message = e.localizedMessage ?: "Connection failed",
            )
        }
    }

    fun streamAssistantReply(
        userPrompt: String,
        historyMessages: List<AssistantMessage>,
        personaPrompt: String,
        speakingStyle: String,
        languageMode: String,
        preferredModel: String,
    ): Flow<AiStreamChunk> = flow {
        val startMs = System.currentTimeMillis()
        val languageDirective = when (languageMode) {
            "urdu" -> "Respond in natural Urdu script."
            "roman_urdu" -> "Respond in natural Roman Urdu."
            "english" -> "Respond in natural English."
            else -> "Match the user's language seamlessly (English, Urdu, or Roman Urdu)."
        }
        val styleDirective = "Speaking tone: $speakingStyle. $languageDirective"
        val combinedInstruction = if (personaPrompt.isNotBlank()) {
            "$personaPrompt $styleDirective"
        } else {
            styleDirective
        }

        val chatHistory = buildList {
            add(content("user") { text("Voice & persona setting: $combinedInstruction") })
            add(content("model") { text("Understood. I will respond naturally in that tone and language.") })
            historyMessages.takeLast(12).forEach { msg ->
                val role = if (msg.sender == "user") "user" else "model"
                if (msg.text.isNotBlank()) {
                    add(content(role) { text(msg.text) })
                }
            }
        }

        val useLiteFirst = preferredModel == MODEL_FALLBACK
        val firstModel = if (useLiteFirst) fallbackModel else primaryModel
        val firstModelName = if (useLiteFirst) MODEL_FALLBACK else MODEL_PRIMARY

        try {
            val result = streamFromModel(
                model = firstModel,
                modelName = firstModelName,
                timeoutMs = PRIMARY_TIMEOUT_MS,
                history = chatHistory,
                userPrompt = userPrompt,
                startMs = startMs,
                emitChunk = { emit(it) }
            )
            if (result.isNotBlank()) {
                emit(
                    AiStreamChunk(
                        accumulatedText = result,
                        newDelta = "",
                        modelUsed = firstModelName,
                        completed = true,
                        latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    )
                )
                return@flow
            }
            throw IllegalStateException("Model returned an empty response.")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (useLiteFirst || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back to $MODEL_FALLBACK", e)
        }

        val fallbackText = streamFromModel(
            model = fallbackModel,
            modelName = MODEL_FALLBACK,
            timeoutMs = FALLBACK_TIMEOUT_MS,
            history = chatHistory,
            userPrompt = userPrompt,
            startMs = startMs,
            emitChunk = { emit(it) }
        )
        if (fallbackText.isBlank()) {
            throw IllegalStateException("Fallback model returned an empty response.")
        }
        emit(
            AiStreamChunk(
                accumulatedText = fallbackText,
                newDelta = "",
                modelUsed = MODEL_FALLBACK,
                completed = true,
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            )
        )
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        modelName: String,
        timeoutMs: Long,
        history: List<Content>,
        userPrompt: String,
        startMs: Long,
        emitChunk: suspend (AiStreamChunk) -> Unit,
    ): String = withTimeout(timeoutMs) {
        val chat = model.startChat(history = history)
        val buffer = StringBuilder()
        chat.sendMessageStream(userPrompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                emitChunk(
                    AiStreamChunk(
                        accumulatedText = buffer.toString(),
                        newDelta = delta,
                        modelUsed = modelName,
                        completed = false,
                        latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    )
                )
            }
        }
        buffer.toString()
    }
}
