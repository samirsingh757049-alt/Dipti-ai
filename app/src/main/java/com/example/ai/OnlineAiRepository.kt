package com.example.ai

import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.ChatMessageEntity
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

private const val TAG = "OnlineAiRepository"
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
    "deadline exceeded",
)

class OnlineAiRepository {

    private val primaryModels = mutableMapOf<AssistantLanguage, GenerativeModel>()
    private val fallbackModels = mutableMapOf<AssistantLanguage, GenerativeModel>()

    private fun buildSystemInstruction(language: AssistantLanguage): Content {
        val languageDirective = when (language) {
            AssistantLanguage.ODIA -> """
                Active language: Odia (ଓଡ଼ିଆ).
                You MUST respond naturally, warmly, and accurately in Odia script (ଓଡ଼ିଆ).
                Understand queries written in Odia script, Romanized Odia (Odia written in English letters), Hindi, or English, and reply in clear conversational Odia unless the user explicitly asks to translate into another language.
            """.trimIndent()

            AssistantLanguage.MUNDARI -> """
                Active language: Mundari written strictly in Roman script (Latin alphabet).
                You MUST respond warmly and naturally in authentic Roman-script Mundari (e.g., greetings like 'Johar', natural Mundari grammar and vocabulary).
                Never use Devanagari or Mundari Bani script for Mundari output — always use clear Roman script.
                If a technical concept has no common Mundari word, explain it simply in Roman Mundari with concise English technical terms in parentheses when helpful.
                Understand queries in Roman Mundari, Odia, Hindi, or English.
            """.trimIndent()

            AssistantLanguage.ENGLISH -> """
                Active language: English (Indian English friendly).
                Respond clearly, concisely, and naturally in conversational English.
                You can also help translate between Odia, Roman Mundari, and English whenever asked.
            """.trimIndent()
        }

        val instructionText = """
            You are DIPTI AI (दीप्ति), a warm, intelligent, respectful personal voice assistant on Android.
            $languageDirective
            Keep spoken responses concise, clear, and natural (2 to 4 sentences for everyday questions, or structured short bullet points only when helpful).
            Avoid markdown clutter like excessive asterisks or code fences unless specifically requested, so responses sound great when read aloud via Text-to-Speech.
            If live web search or live weather data is provided inside the prompt context, ground your answer faithfully in that live data and mention key numbers clearly.
            Never invent personal device actions you did not perform.
        """.trimIndent()

        return content { text(instructionText) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        language: AssistantLanguage
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                temperature = 0.7f
            },
            systemInstruction = buildSystemInstruction(language)
        )
    }

    private fun getPrimaryModel(language: AssistantLanguage): GenerativeModel =
        synchronized(primaryModels) {
            primaryModels.getOrPut(language) {
                createModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, language)
            }
        }

    private fun getFallbackModel(language: AssistantLanguage): GenerativeModel =
        synchronized(fallbackModels) {
            fallbackModels.getOrPut(language) {
                createModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, language)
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
        language: AssistantLanguage,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = getPrimaryModel(language)
        val fallback = getFallbackModel(language)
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

    suspend fun sendConversationalMessage(
        userPrompt: String,
        language: AssistantLanguage,
        recentMessages: List<ChatMessageEntity>,
        extraContext: String? = null,
        onPartialText: (String) -> Unit
    ): String {
        val history = recentMessages
            .takeLast(12)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val finalPrompt = if (!extraContext.isNullOrBlank()) {
            "$extraContext\n\nUser request: $userPrompt"
        } else {
            userPrompt
        }

        return runWithFallback(language) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(finalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }
}
