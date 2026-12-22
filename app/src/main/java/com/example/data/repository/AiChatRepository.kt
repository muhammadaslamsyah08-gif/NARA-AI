package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MessageEntity
import com.example.model.AiPersona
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
import kotlinx.coroutines.withTimeout

private const val TAG = "AiChatRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
    "deadline exceeded"
)

class AiChatRepository {
    private val primaryModels = mutableMapOf<AiPersona, GenerativeModel>()
    private val fallbackModels = mutableMapOf<AiPersona, GenerativeModel>()

    private fun buildModel(
        persona: AiPersona,
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(persona.systemInstruction)
        }
    )

    private fun getPrimaryModel(persona: AiPersona): GenerativeModel =
        synchronized(primaryModels) {
            primaryModels.getOrPut(persona) {
                buildModel(persona, PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
            }
        }

    private fun getFallbackModel(persona: AiPersona): GenerativeModel =
        synchronized(fallbackModels) {
            fallbackModels.getOrPut(persona) {
                buildModel(persona, FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
            }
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

    private suspend fun <T> runWithFallback(
        persona: AiPersona,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = getPrimaryModel(persona)
        val fallback = getFallbackModel(persona)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        persona: AiPersona,
        history: List<MessageEntity>,
        promptText: String,
        imageBitmap: Bitmap?,
        onDelta: (accumulatedText: String) -> Unit
    ): String {
        val chatHistory: List<Content> = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(24)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) {
                    text(msg.text)
                }
            }

        val outgoingContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(
                promptText.ifBlank {
                    "Analisis gambar ini secara jelas dan jelaskan hal-hal penting yang terlihat."
                }
            )
        }

        return runWithFallback(persona) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(outgoingContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
