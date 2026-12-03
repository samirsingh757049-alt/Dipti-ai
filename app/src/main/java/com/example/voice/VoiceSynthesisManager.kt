package com.example.voice

import android.content.Context
import android.content.Intent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.LanguageCapabilityStatus
import com.example.data.VoiceGender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceSynthesisManager"

class VoiceSynthesisManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _ttsReady = MutableStateFlow(false)
    val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

    private var currentLanguage: AssistantLanguage = AssistantLanguage.ODIA
    private var currentGender: VoiceGender = VoiceGender.FEMALE
    private var currentSpeed: Float = 1.0f

    init {
        initializeTts()
    }

    private fun initializeTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                isInitialized = (status == TextToSpeech.SUCCESS)
                _ttsReady.value = isInitialized
                if (isInitialized) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })
                    applyVoiceProfile(currentLanguage, currentGender, currentSpeed)
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create TextToSpeech engine", e)
            isInitialized = false
            _ttsReady.value = false
        }
    }

    fun applyVoiceProfile(
        language: AssistantLanguage,
        gender: VoiceGender,
        speed: Float
    ) {
        currentLanguage = language
        currentGender = gender
        currentSpeed = speed.coerceIn(0.5f, 2.0f)

        val engine = tts ?: return
        if (!isInitialized) return

        val availability = engine.isLanguageAvailable(language.ttsLocale)
        val targetLocale = when {
            language == AssistantLanguage.ODIA && availability >= TextToSpeech.LANG_AVAILABLE -> {
                language.ttsLocale
            }
            language == AssistantLanguage.MUNDARI -> {
                // Roman Mundari has no native Android TTS voice; use Indian English phonetic fallback
                val inAvail = engine.isLanguageAvailable(Locale("en", "IN"))
                if (inAvail >= TextToSpeech.LANG_AVAILABLE) Locale("en", "IN") else Locale.US
            }
            availability >= TextToSpeech.LANG_AVAILABLE -> language.ttsLocale
            engine.isLanguageAvailable(Locale("en", "IN")) >= TextToSpeech.LANG_AVAILABLE -> Locale("en", "IN")
            else -> Locale.US
        }

        engine.language = targetLocale
        engine.setSpeechRate(currentSpeed)

        // Select matching gender voice when available, and apply subtle pitch profile so
        // Male/Female preference remains clearly distinguishable across all Android devices.
        val matchingVoice = selectBestVoice(engine, targetLocale, gender)
        if (matchingVoice != null) {
            try {
                engine.voice = matchingVoice
            } catch (e: Exception) {
                Log.w(TAG, "Could not bind voice ${matchingVoice.name}", e)
            }
        }

        val pitch = when (gender) {
            VoiceGender.FEMALE -> 1.08f
            VoiceGender.MALE -> 0.84f
        }
        engine.setPitch(pitch)
    }

    private fun selectBestVoice(
        engine: TextToSpeech,
        locale: Locale,
        gender: VoiceGender
    ): Voice? {
        val voices = try {
            engine.voices.orEmpty()
        } catch (e: Exception) {
            emptySet()
        }
        if (voices.isEmpty()) return null

        val langMatches = voices.filter { voice ->
            voice.locale.language.equals(locale.language, ignoreCase = true) &&
                !voice.isNetworkConnectionRequired
        }.ifEmpty {
            voices.filter { it.locale.language.equals(locale.language, ignoreCase = true) }
        }

        if (langMatches.isEmpty()) return null

        val maleHints = listOf("male", "-m-", "_m_", "ene", "end", "iom", "rishi", "prabhat", "madhur")
        val femaleHints = listOf("female", "-f-", "_f_", "ena", "enc", "iof", "neerja", "swara", "lekha")

        val preferredHints = if (gender == VoiceGender.MALE) maleHints else femaleHints
        val byHint = langMatches.firstOrNull { voice ->
            val lower = voice.name.lowercase(Locale.ROOT)
            preferredHints.any { hint -> lower.contains(hint) }
        }
        return byHint ?: langMatches.firstOrNull()
    }

    fun probeLanguageCapability(language: AssistantLanguage): LanguageCapabilityStatus {
        val sttAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val engine = tts
        if (engine == null || !isInitialized) {
            return LanguageCapabilityStatus(
                language = language,
                sttServiceAvailable = sttAvailable,
                nativeTtsSupported = false,
                activeTtsVoiceName = "Text fallback (TTS initializing or unavailable)",
                capabilitySummary = "Android TTS engine is not ready yet. Full text conversation works normally."
            )
        }

        val activeVoiceName = try {
            engine.voice?.name ?: engine.defaultVoice?.name ?: "System default"
        } catch (_: Exception) {
            "System default"
        }

        return when (language) {
            AssistantLanguage.ODIA -> {
                val status = engine.isLanguageAvailable(Locale("or", "IN"))
                val supported = status >= TextToSpeech.LANG_AVAILABLE
                val summary = if (supported) {
                    "Odia (or-IN) voice synthesis is installed on this device. Speech input and spoken Odia replies are ready."
                } else {
                    "This device does not currently have an Odia (or-IN) Android TTS voice pack installed. Dipti AI replies in full Odia script with graceful text fallback; tap below to install Google Speech Services Odia voice data."
                }
                LanguageCapabilityStatus(
                    language = language,
                    sttServiceAvailable = sttAvailable,
                    nativeTtsSupported = supported,
                    activeTtsVoiceName = if (supported) activeVoiceName else "Text fallback ($activeVoiceName)",
                    capabilitySummary = summary
                )
            }

            AssistantLanguage.MUNDARI -> {
                LanguageCapabilityStatus(
                    language = language,
                    sttServiceAvailable = sttAvailable,
                    nativeTtsSupported = false,
                    activeTtsVoiceName = "Roman phonetic fallback ($activeVoiceName)",
                    capabilitySummary = "Android does not include a native Mundari speech or TTS model. Dipti AI understands and responds in authentic Roman-script Mundari with configurable Indian-English phonetic voice fallback and full text mode."
                )
            }

            AssistantLanguage.ENGLISH -> {
                val status = engine.isLanguageAvailable(Locale("en", "IN"))
                val supported = status >= TextToSpeech.LANG_AVAILABLE ||
                    engine.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE
                LanguageCapabilityStatus(
                    language = language,
                    sttServiceAvailable = sttAvailable,
                    nativeTtsSupported = supported,
                    activeTtsVoiceName = activeVoiceName,
                    capabilitySummary = if (supported) {
                        "English Speech-to-Text and Text-to-Speech are natively supported on this device."
                    } else {
                        "System English TTS voice data is missing; text responses remain fully functional."
                    }
                )
            }
        }
    }

    fun speak(
        text: String,
        language: AssistantLanguage,
        gender: VoiceGender,
        speed: Float
    ): Boolean {
        val engine = tts ?: return false
        if (!isInitialized) return false
        val cleanText = text
            .replace(Regex("[*_`#]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isBlank()) return false

        // Honest guard: if Odia TTS pack is missing and text is mostly Odia script, avoid garbled
        // English pronunciation of Odia Unicode characters; gracefully stay text-only unless user installed Odia TTS.
        if (language == AssistantLanguage.ODIA) {
            val odiaAvailable = engine.isLanguageAvailable(Locale("or", "IN")) >= TextToSpeech.LANG_AVAILABLE
            val hasOdiaChars = cleanText.any { ch -> ch in '\u0B00'..'\u0B7F' }
            if (!odiaAvailable && hasOdiaChars) {
                Log.i(TAG, "Odia TTS voice not installed; graceful text-only fallback applied.")
                return false
            }
        }

        applyVoiceProfile(language, gender, speed)
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return result == TextToSpeech.SUCCESS
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }
        _isSpeaking.value = false
    }

    fun createInstallTtsDataIntent(): Intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS", e)
        }
        tts = null
        isInitialized = false
        _ttsReady.value = false
    }
}
