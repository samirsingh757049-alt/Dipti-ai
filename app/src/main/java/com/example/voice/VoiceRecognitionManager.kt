package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.WakeWordSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private const val TAG = "VoiceRecognitionManager"

class VoiceRecognitionManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        language: AssistantLanguage,
        preferOffline: Boolean,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            if (!isRecognitionAvailable()) {
                _isListening.value = false
                onError("Android Speech Recognition service is unavailable on this device. Please use the text input box below.")
                return@post
            }

            try {
                destroyRecognizerLocked()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _partialTranscript.value = ""
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _rmsLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _rmsLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _rmsLevel.value = 0f
                        val msg = mapSpeechError(error)
                        Log.w(TAG, "SpeechRecognizer error=$error ($msg)")
                        onError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _rmsLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = best
                        if (best.isNotEmpty()) {
                            onFinalResult(best)
                        } else {
                            onError("No speech detected. Try speaking closer to the microphone or type your message.")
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

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.sttLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.sttLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                }

                _isListening.value = true
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _isListening.value = false
                onError("Unable to start voice recognition: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening exception", e)
            }
            _isListening.value = false
            _rmsLevel.value = 0f
        }
    }

    fun release() {
        mainHandler.post {
            destroyRecognizerLocked()
        }
    }

    private fun destroyRecognizerLocked() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        }
        speechRecognizer = null
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
        SpeechRecognizer.ERROR_CLIENT -> "Speech recognition cancelled."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network unavailable for speech recognition. You can switch to Offline Mode or type below."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand speech. Try again or type your message."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and tap again."
        SpeechRecognizer.ERROR_SERVER -> "Speech server unavailable right now."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap the mic and speak clearly."
        else -> "Voice recognition unavailable (code $errorCode). Text input works anytime."
    }

    companion object {
        private val WAKE_TARGETS = listOf(
            "hey dipti",
            "hey deepti",
            "hi dipti",
            "ok dipti",
            "hello dipti",
            "dipti",
            "deepti",
            "दीप्ति",
            "ଦୀପ୍ତି"
        )

        fun matchesWakeWord(
            transcript: String,
            sensitivity: WakeWordSensitivity
        ): Boolean {
            val clean = transcript.lowercase(Locale.ROOT).trim()
            if (clean.isEmpty()) return false
            if (WAKE_TARGETS.any { clean.contains(it) }) return true

            val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
            for (word in words) {
                val sim = normalizedSimilarity(word, "dipti")
                if (sim >= sensitivity.matchThreshold) return true
                val simAlt = normalizedSimilarity(word, "deepti")
                if (simAlt >= sensitivity.matchThreshold) return true
            }
            return false
        }

        fun stripWakeWordPrefix(transcript: String): String {
            val pattern = Regex(
                "^(?:hey|hi|hello|ok|okay|he|ଏ|ହେ)?\\s*(?:dipti|deepti|dipty|दीप्ति|ଦୀପ୍ତି)[,:.!\\s-]*",
                RegexOption.IGNORE_CASE
            )
            return transcript.replaceFirst(pattern, "").trim()
        }

        private fun normalizedSimilarity(a: String, b: String): Double {
            if (a == b) return 1.0
            val maxLen = max(a.length, b.length)
            if (maxLen == 0) return 1.0
            val dist = levenshtein(a, b)
            return 1.0 - (dist.toDouble() / maxLen.toDouble())
        }

        private fun levenshtein(a: String, b: String): Int {
            val dp = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = i - 1
                dp[0] = i
                for (j in 1..b.length) {
                    val temp = dp[j]
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                    prev = temp
                }
            }
            return dp[b.length]
        }
    }
}
