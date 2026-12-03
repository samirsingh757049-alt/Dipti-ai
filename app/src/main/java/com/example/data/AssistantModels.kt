package com.example.data

import java.util.Locale

enum class AssistantLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val ttsLocale: Locale,
    val sttLocaleTag: String,
    val fallbackNote: String
) {
    ODIA(
        code = "or-IN",
        displayName = "Odia",
        nativeLabel = "ଓଡ଼ିଆ",
        ttsLocale = Locale("or", "IN"),
        sttLocaleTag = "or-IN",
        fallbackNote = "Uses Android Odia (or-IN) voice when installed; otherwise switches gracefully to text output or Indian voice fallback."
    ),
    MUNDARI(
        code = "mun-Latn",
        displayName = "Mundari (Roman)",
        nativeLabel = "Mundari",
        ttsLocale = Locale("en", "IN"),
        sttLocaleTag = "en-IN",
        fallbackNote = "Android does not ship a native Mundari acoustic model. Speech input/output uses Roman phonetic Indian-English (en-IN) fallback while AI understands and responds in Roman Mundari."
    ),
    ENGLISH(
        code = "en-IN",
        displayName = "English",
        nativeLabel = "English",
        ttsLocale = Locale("en", "IN"),
        sttLocaleTag = "en-IN",
        fallbackNote = "Native Android Speech-to-Text and Text-to-Speech supported."
    );

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: ODIA
    }
}

enum class VoiceGender(val id: String, val label: String) {
    FEMALE("female", "Female"),
    MALE("male", "Male");

    companion object {
        fun fromId(id: String?): VoiceGender =
            entries.firstOrNull { it.id == id } ?: FEMALE
    }
}

enum class WakeWordSensitivity(
    val id: String,
    val label: String,
    val matchThreshold: Double
) {
    LOW("low", "Low (Strict)", 0.88),
    MEDIUM("medium", "Medium (Balanced)", 0.72),
    HIGH("high", "High (Sensitive)", 0.58);

    companion object {
        fun fromId(id: String?): WakeWordSensitivity =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class AiBrainMode(val id: String, val label: String) {
    ONLINE("online", "Online AI"),
    OFFLINE("offline", "Offline AI");

    companion object {
        fun fromId(id: String?): AiBrainMode =
            entries.firstOrNull { it.id == id } ?: ONLINE
    }
}

data class AssistantSettings(
    val language: AssistantLanguage = AssistantLanguage.ODIA,
    val voiceGender: VoiceGender = VoiceGender.FEMALE,
    val speechRate: Float = 1.0f,
    val autoSpeakResponses: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val wakeWordSensitivity: WakeWordSensitivity = WakeWordSensitivity.MEDIUM,
    val preferredMode: AiBrainMode = AiBrainMode.ONLINE,
    val customOfflineModelName: String = "",
    val offlinePackInstalled: Boolean = false,
    val offlinePackVersion: String = ""
)

enum class AssistantVoiceState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

data class LanguageCapabilityStatus(
    val language: AssistantLanguage,
    val sttServiceAvailable: Boolean,
    val nativeTtsSupported: Boolean,
    val activeTtsVoiceName: String,
    val capabilitySummary: String
)

data class PendingCallConfirmation(
    val contactName: String,
    val phoneNumber: String,
    val hasDirectCallPermission: Boolean
)
