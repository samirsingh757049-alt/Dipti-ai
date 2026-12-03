package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.diptiDataStore: DataStore<Preferences> by preferencesDataStore(name = "dipti_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val VOICE_GENDER = stringPreferencesKey("voice_gender")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_responses")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_SENSITIVITY = stringPreferencesKey("wake_word_sensitivity")
        val PREFERRED_MODE = stringPreferencesKey("preferred_ai_mode")
        val CUSTOM_MODEL_NAME = stringPreferencesKey("custom_offline_model_name")
        val OFFLINE_PACK_INSTALLED = booleanPreferencesKey("offline_pack_installed")
        val OFFLINE_PACK_VERSION = stringPreferencesKey("offline_pack_version")
    }

    val settingsFlow: Flow<AssistantSettings> = context.diptiDataStore.data.map { prefs ->
        AssistantSettings(
            language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
            voiceGender = VoiceGender.fromId(prefs[Keys.VOICE_GENDER]),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.0f),
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordSensitivity = WakeWordSensitivity.fromId(prefs[Keys.WAKE_WORD_SENSITIVITY]),
            preferredMode = AiBrainMode.fromId(prefs[Keys.PREFERRED_MODE]),
            customOfflineModelName = prefs[Keys.CUSTOM_MODEL_NAME].orEmpty(),
            offlinePackInstalled = prefs[Keys.OFFLINE_PACK_INSTALLED] ?: false,
            offlinePackVersion = prefs[Keys.OFFLINE_PACK_VERSION].orEmpty()
        )
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.diptiDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setVoiceGender(gender: VoiceGender) {
        context.diptiDataStore.edit { it[Keys.VOICE_GENDER] = gender.id }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.diptiDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.diptiDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.diptiDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordSensitivity(sensitivity: WakeWordSensitivity) {
        context.diptiDataStore.edit { it[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.id }
    }

    suspend fun setPreferredMode(mode: AiBrainMode) {
        context.diptiDataStore.edit { it[Keys.PREFERRED_MODE] = mode.id }
    }

    suspend fun setCustomOfflineModelName(name: String) {
        context.diptiDataStore.edit { it[Keys.CUSTOM_MODEL_NAME] = name }
    }

    suspend fun setOfflinePackStatus(installed: Boolean, version: String) {
        context.diptiDataStore.edit {
            it[Keys.OFFLINE_PACK_INSTALLED] = installed
            it[Keys.OFFLINE_PACK_VERSION] = version
        }
    }
}
