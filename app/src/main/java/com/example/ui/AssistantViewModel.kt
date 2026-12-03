package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ModelDownloadState
import com.example.ai.OfflineAiEngine
import com.example.ai.OfflineModelManager
import com.example.ai.OnlineAiRepository
import com.example.ai.WebToolsClient
import com.example.command.CameraLaunchMode
import com.example.command.CommandEngine
import com.example.command.CommandIntent
import com.example.control.PhoneController
import com.example.data.AiBrainMode
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.AssistantVoiceState
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.DiptiDatabase
import com.example.data.LanguageCapabilityStatus
import com.example.data.PendingCallConfirmation
import com.example.data.SettingsRepository
import com.example.data.VoiceGender
import com.example.data.WakeWordSensitivity
import com.example.voice.VoiceRecognitionManager
import com.example.voice.VoiceSynthesisManager
import com.example.voice.WakeWordForegroundService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AssistantViewModel"

sealed interface AssistantEvent {
    data class OpenCamera(val mode: CameraLaunchMode) : AssistantEvent
    data class RequestPermission(val permission: String, val rationale: String) : AssistantEvent
    data class ShowNotice(val message: String) : AssistantEvent
    data class LaunchIntent(val intent: Intent) : AssistantEvent
}

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val database = DiptiDatabase.getInstance(appContext)
    private val chatRepository = ChatRepository(database.chatMessageDao())
    private val commandEngine = CommandEngine()
    val phoneController = PhoneController(appContext)
    private val webToolsClient = WebToolsClient()
    private val onlineAiRepository = OnlineAiRepository()
    private val offlineModelManager = OfflineModelManager(appContext, webToolsClient)
    private val offlineAiEngine = OfflineAiEngine(offlineModelManager)
    private val voiceRecognitionManager = VoiceRecognitionManager(appContext)
    private val voiceSynthesisManager = VoiceSynthesisManager(appContext)

    val settings: StateFlow<AssistantSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val messages: StateFlow<List<ChatMessageEntity>> = chatRepository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val modelDownloadState: StateFlow<ModelDownloadState> = offlineModelManager.downloadState
    val isFlashlightOn: StateFlow<Boolean> = phoneController.isFlashlightOn
    val isWakeServiceRunning: StateFlow<Boolean> = WakeWordForegroundService.isRunning
    val micRmsLevel: StateFlow<Float> = voiceRecognitionManager.rmsLevel
    val partialTranscript: StateFlow<String> = voiceRecognitionManager.partialTranscript

    private val _isNetworkAvailable = MutableStateFlow(phoneController.isNetworkConnected())
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    val isOnlineAiActive: StateFlow<Boolean> = combine(settings, _isNetworkAvailable) { prefs, hasNet ->
        prefs.preferredMode == AiBrainMode.ONLINE && hasNet
    }.stateIn(viewModelScope, SharingStarted.Eagerly, phoneController.isNetworkConnected())

    private val _isThinking = MutableStateFlow(false)
    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    val voiceState: StateFlow<AssistantVoiceState> = combine(
        voiceRecognitionManager.isListening,
        _isThinking,
        voiceSynthesisManager.isSpeaking
    ) { listening, thinking, speaking ->
        when {
            listening -> AssistantVoiceState.LISTENING
            thinking -> AssistantVoiceState.THINKING
            speaking -> AssistantVoiceState.SPEAKING
            else -> AssistantVoiceState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AssistantVoiceState.IDLE)

    private val _capabilityStatus = MutableStateFlow(
        voiceSynthesisManager.probeLanguageCapability(AssistantLanguage.ODIA)
    )
    val capabilityStatus: StateFlow<LanguageCapabilityStatus> = _capabilityStatus.asStateFlow()

    private val _pendingCall = MutableStateFlow<PendingCallConfirmation?>(null)
    val pendingCall: StateFlow<PendingCallConfirmation?> = _pendingCall.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _events = MutableSharedFlow<AssistantEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AssistantEvent> = _events.asSharedFlow()

    private var pendingContactQueryAfterPermission: String? = null

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isNetworkAvailable.value = phoneController.isNetworkConnected()
        }

        override fun onLost(network: Network) {
            _isNetworkAvailable.value = phoneController.isNetworkConnected()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _isNetworkAvailable.value =
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
    }

    init {
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register default network callback", e)
        }

        // Keep TTS profile and capability diagnostics synced with Settings & TTS readiness
        viewModelScope.launch {
            combine(settings, voiceSynthesisManager.ttsReady) { prefs, _ -> prefs }.collect { prefs ->
                voiceSynthesisManager.applyVoiceProfile(
                    language = prefs.language,
                    gender = prefs.voiceGender,
                    speed = prefs.speechRate
                )
                _capabilityStatus.value = voiceSynthesisManager.probeLanguageCapability(prefs.language)
            }
        }

        // Listen for "Hey Dipti" triggers from user-enabled foreground service
        viewModelScope.launch {
            WakeWordForegroundService.wakeEvents.collect { transcript ->
                val stripped = VoiceRecognitionManager.stripWakeWordPrefix(transcript)
                if (stripped.isNotBlank()) {
                    submitUserInput(transcript)
                } else {
                    startManualListening()
                }
            }
        }
    }

    fun dismissError() {
        _errorBanner.value = null
    }

    fun refreshCapabilities() {
        _capabilityStatus.value = voiceSynthesisManager.probeLanguageCapability(settings.value.language)
        _isNetworkAvailable.value = phoneController.isNetworkConnected()
    }

    // --- Settings updates ---

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
        }
    }

    fun setVoiceGender(gender: VoiceGender) {
        viewModelScope.launch {
            settingsRepository.setVoiceGender(gender)
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            settingsRepository.setSpeechRate(rate)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoSpeak(enabled)
        }
    }

    fun setPreferredMode(mode: AiBrainMode) {
        viewModelScope.launch {
            settingsRepository.setPreferredMode(mode)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled && !phoneController.hasPermission(Manifest.permission.RECORD_AUDIO)) {
            _events.tryEmit(
                AssistantEvent.RequestPermission(
                    Manifest.permission.RECORD_AUDIO,
                    "Microphone permission is required for 'Hey Dipti' wake word."
                )
            )
            return
        }
        viewModelScope.launch {
            settingsRepository.setWakeWordEnabled(enabled)
            if (enabled) {
                WakeWordForegroundService.start(appContext, settings.value.wakeWordSensitivity)
                _events.tryEmit(AssistantEvent.ShowNotice("Hey Dipti foreground listening enabled."))
            } else {
                WakeWordForegroundService.stop(appContext)
                _events.tryEmit(AssistantEvent.ShowNotice("Hey Dipti microphone service stopped."))
            }
        }
    }

    fun setWakeWordSensitivity(sensitivity: WakeWordSensitivity) {
        viewModelScope.launch {
            settingsRepository.setWakeWordSensitivity(sensitivity)
            WakeWordForegroundService.updateSensitivity(appContext, sensitivity)
        }
    }

    fun downloadOfflinePack() {
        viewModelScope.launch {
            val result = offlineModelManager.downloadOfflinePack()
            result.onSuccess { ready ->
                settingsRepository.setOfflinePackStatus(true, ready.version)
                _events.tryEmit(
                    AssistantEvent.ShowNotice(
                        "Offline knowledge pack installed (${ready.entryCount} topics, ${ready.sizeKb} KB)."
                    )
                )
            }.onFailure { err ->
                _events.tryEmit(
                    AssistantEvent.ShowNotice(err.localizedMessage ?: "Offline pack download failed.")
                )
            }
        }
    }

    fun deleteOfflinePack() {
        viewModelScope.launch {
            offlineModelManager.deleteOfflinePack()
            settingsRepository.setOfflinePackStatus(false, "")
            _events.tryEmit(AssistantEvent.ShowNotice("Offline knowledge pack removed."))
        }
    }

    fun attachCustomOfflineModel(uri: Uri) {
        viewModelScope.launch {
            val name = offlineModelManager.inspectSelectedModelUri(uri)
            settingsRepository.setCustomOfflineModelName(name)
            _events.tryEmit(AssistantEvent.ShowNotice("Configured local model file: $name"))
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            chatRepository.clearHistory()
            _events.tryEmit(AssistantEvent.ShowNotice("Conversation history cleared."))
        }
    }

    fun openInstallTtsData() {
        _events.tryEmit(AssistantEvent.LaunchIntent(voiceSynthesisManager.createInstallTtsDataIntent()))
    }

    fun testVoiceOutput() {
        val prefs = settings.value
        val sample = when (prefs.language) {
            AssistantLanguage.ODIA -> "ନମସ୍କାର, ମୁଁ ଦୀପ୍ତି ଏଆଇ। ମୁଁ ଆପଣଙ୍କ ବ୍ୟକ୍ତିଗତ ସହାୟକ।"
            AssistantLanguage.MUNDARI -> "Johar, aing Dipti AI. Aing ama personal assistant taning."
            AssistantLanguage.ENGLISH -> "Hello, I am Dipti AI, your personal Android voice assistant."
        }
        val spoken = voiceSynthesisManager.speak(sample, prefs.language, prefs.voiceGender, prefs.speechRate)
        if (!spoken) {
            _events.tryEmit(
                AssistantEvent.ShowNotice(
                    "Voice output unavailable for ${prefs.language.displayName}. Install language TTS data or use text mode."
                )
            )
        }
    }

    // --- Voice Input / Output Controls ---

    fun toggleListening() {
        if (voiceRecognitionManager.isListening.value) {
            voiceRecognitionManager.stopListening()
        } else {
            startManualListening()
        }
    }

    fun startManualListening() {
        if (!phoneController.hasPermission(Manifest.permission.RECORD_AUDIO)) {
            _events.tryEmit(
                AssistantEvent.RequestPermission(
                    Manifest.permission.RECORD_AUDIO,
                    "Microphone permission is required to hear your voice commands."
                )
            )
            return
        }
        voiceSynthesisManager.stop()
        _errorBanner.value = null
        val prefs = settings.value
        voiceRecognitionManager.startListening(
            language = prefs.language,
            preferOffline = !isOnlineAiActive.value,
            onFinalResult = { transcript ->
                submitUserInput(transcript)
            },
            onError = { errorMsg ->
                _errorBanner.value = errorMsg
            }
        )
    }

    fun stopSpeaking() {
        voiceSynthesisManager.stop()
    }

    fun speakText(text: String) {
        val prefs = settings.value
        val ok = voiceSynthesisManager.speak(text, prefs.language, prefs.voiceGender, prefs.speechRate)
        if (!ok) {
            _events.tryEmit(
                AssistantEvent.ShowNotice(
                    "Native TTS voice is not installed for ${prefs.language.displayName}; showing text response."
                )
            )
        }
    }

    fun toggleFlashlightQuick() {
        val next = !phoneController.isFlashlightOn.value
        val result = phoneController.setFlashlight(next)
        _events.tryEmit(AssistantEvent.ShowNotice(result.message))
    }

    fun onPhotoCaptured(message: String) {
        viewModelScope.launch {
            val prefs = settings.value
            val modeLabel = if (isOnlineAiActive.value) "Online AI" else "Offline AI"
            chatRepository.saveMessage(
                isUser = false,
                text = message,
                language = prefs.language,
                modeLabel = modeLabel,
                badge = "CameraX"
            )
            maybeAutoSpeak(message)
        }
    }

    fun onPermissionGranted(permission: String) {
        if (permission == Manifest.permission.READ_CONTACTS && pendingContactQueryAfterPermission != null) {
            val target = pendingContactQueryAfterPermission!!
            pendingContactQueryAfterPermission = null
            handleCallCommand(target)
        }
    }

    // --- Call Confirmation Authorization Flow ---

    fun confirmPendingCall(useDirectCall: Boolean) {
        val pending = _pendingCall.value ?: return
        _pendingCall.value = null
        val res = phoneController.executeConfirmedCall(pending.phoneNumber, useDirectCall)
        viewModelScope.launch {
            val prefs = settings.value
            val modeLabel = if (isOnlineAiActive.value) "Online AI" else "Offline AI"
            chatRepository.saveMessage(
                isUser = false,
                text = res.message,
                language = prefs.language,
                modeLabel = modeLabel,
                badge = "Phone Call"
            )
            maybeAutoSpeak(res.message)
        }
    }

    fun cancelPendingCall() {
        val pending = _pendingCall.value ?: return
        _pendingCall.value = null
        viewModelScope.launch {
            val prefs = settings.value
            val msg = "Call to ${pending.contactName} cancelled."
            chatRepository.saveMessage(
                isUser = false,
                text = msg,
                language = prefs.language,
                modeLabel = if (isOnlineAiActive.value) "Online AI" else "Offline AI",
                badge = "Cancelled"
            )
        }
    }

    // --- Smart Command Processing Engine ---

    fun submitUserInput(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        _errorBanner.value = null
        voiceSynthesisManager.stop()

        viewModelScope.launch {
            val prefs = settings.value
            val onlineActive = isOnlineAiActive.value
            val modeLabel = if (onlineActive) "Online AI" else "Offline AI"

            chatRepository.saveMessage(
                isUser = true,
                text = trimmed,
                language = prefs.language,
                modeLabel = modeLabel
            )

            when (val intent = commandEngine.parse(trimmed)) {
                is CommandIntent.OpenApp -> {
                    val res = phoneController.openApp(intent.appName)
                    respondDirectly(res.message, "App Launcher")
                }

                is CommandIntent.MakeCall -> {
                    handleCallCommand(intent.contactQuery)
                }

                is CommandIntent.OpenCamera -> {
                    if (!phoneController.hasPermission(Manifest.permission.CAMERA)) {
                        _events.tryEmit(
                            AssistantEvent.RequestPermission(
                                Manifest.permission.CAMERA,
                                "Camera permission is required to preview and capture photos."
                            )
                        )
                    }
                    _events.tryEmit(AssistantEvent.OpenCamera(intent.mode))
                    val msg = when (intent.mode) {
                        CameraLaunchMode.FRONT -> "Opening front camera."
                        CameraLaunchMode.BACK -> "Opening back camera."
                        CameraLaunchMode.AUTO_CAPTURE_BACK -> "Opening camera to take a photo."
                    }
                    respondDirectly(msg, "CameraX")
                }

                is CommandIntent.Flashlight -> {
                    val res = phoneController.setFlashlight(intent.turnOn)
                    respondDirectly(res.message, "Flashlight")
                }

                is CommandIntent.Volume -> {
                    val res = phoneController.adjustVolume(intent.action)
                    respondDirectly(res.message, "Volume")
                }

                CommandIntent.OpenWifiSettings -> {
                    val res = phoneController.openWifiSettingsPanel()
                    respondDirectly(res.message, "Wi-Fi Panel")
                }

                CommandIntent.OpenBluetoothSettings -> {
                    val res = phoneController.openBluetoothSettings()
                    respondDirectly(res.message, "Bluetooth")
                }

                CommandIntent.TimeAndDate -> {
                    respondDirectly(
                        offlineAiEngine.formatCurrentDateTime(prefs.language),
                        "Clock"
                    )
                }

                CommandIntent.BatteryStatus -> {
                    val pct = phoneController.getBatteryPercentage()
                    val msg = if (pct >= 0) {
                        when (prefs.language) {
                            AssistantLanguage.ODIA -> "ଆପଣଙ୍କ ଫୋନ୍ ବ୍ୟାଟେରୀ ବର୍ତ୍ତମାନ $pct% ଅଛି।"
                            AssistantLanguage.MUNDARI -> "Ama phone battery nita $pct% mena."
                            AssistantLanguage.ENGLISH -> "Your phone battery is currently at $pct%."
                        }
                    } else {
                        "Unable to read battery level on this device."
                    }
                    respondDirectly(msg, "Battery")
                }

                is CommandIntent.Calculate -> {
                    val offlineRes = offlineAiEngine.answerOffline(intent.expression, prefs.language)
                    respondDirectly(offlineRes.text, offlineRes.badge)
                }

                is CommandIntent.Weather -> {
                    handleWeatherCommand(trimmed, intent.cityQuery)
                }

                is CommandIntent.WebSearch -> {
                    handleWebSearchCommand(trimmed, intent.searchQuery)
                }

                is CommandIntent.GeneralAiQuery -> {
                    handleAiConversation(intent.prompt, extraContext = null, badge = if (onlineActive) "Gemini AI" else "Offline AI")
                }
            }
        }
    }

    private fun handleCallCommand(contactQuery: String) {
        if (!phoneController.hasPermission(Manifest.permission.READ_CONTACTS)) {
            pendingContactQueryAfterPermission = contactQuery
            _events.tryEmit(
                AssistantEvent.RequestPermission(
                    Manifest.permission.READ_CONTACTS,
                    "Contacts permission is needed to find \"$contactQuery\" before confirming the call."
                )
            )
            viewModelScope.launch {
                respondDirectly(
                    "Please allow Contacts permission so I can look up \"$contactQuery\" and ask your confirmation before calling.",
                    "Permission Needed"
                )
            }
            return
        }

        val lookup = phoneController.lookupContact(contactQuery)
        lookup.onSuccess { match ->
            if (match != null) {
                _pendingCall.value = PendingCallConfirmation(
                    contactName = match.displayName,
                    phoneNumber = match.phoneNumber,
                    hasDirectCallPermission = phoneController.hasPermission(Manifest.permission.CALL_PHONE)
                )
                viewModelScope.launch {
                    respondDirectly(
                        "Found ${match.displayName} (${match.phoneNumber}). Please confirm in the dialog before I place the call.",
                        "Confirm Call"
                    )
                }
            } else {
                viewModelScope.launch {
                    respondDirectly(
                        "I could not find a contact matching \"$contactQuery\" in your phonebook.",
                        "Contacts"
                    )
                }
            }
        }.onFailure { err ->
            viewModelScope.launch {
                respondDirectly(
                    "Unable to access contacts: ${err.localizedMessage ?: "Permission denied"}",
                    "Contacts"
                )
            }
        }
    }

    private suspend fun handleWeatherCommand(originalPrompt: String, cityQuery: String?) {
        if (!isOnlineAiActive.value) {
            respondDirectly(
                "Live weather requires an internet connection and Online AI mode.",
                "Offline Notice"
            )
            return
        }

        _isThinking.value = true
        try {
            val report = if (!cityQuery.isNullOrBlank()) {
                webToolsClient.fetchWeatherForCity(cityQuery)
            } else {
                val coords = phoneController.getLastKnownCoarseLocation()
                if (coords != null) {
                    webToolsClient.fetchWeatherByCoordinates(coords.first, coords.second, "Your Location")
                } else {
                    // Default regional center (Bhubaneswar, Odisha) if location permission is not granted
                    webToolsClient.fetchWeatherForCity("Bhubaneswar")
                }
            }

            if (report == null) {
                _isThinking.value = false
                respondDirectly(
                    "Could not fetch live weather right now. Try specifying a city name such as 'Weather in Bhubaneswar'.",
                    "Weather"
                )
                return
            }

            val contextData = """
                Live Open-Meteo Weather Data:
                Location: ${report.locationName}
                Condition: ${report.conditionDescription}
                Temperature: ${report.temperatureC}°C (feels like ${report.apparentTempC}°C)
                Humidity: ${report.humidityPercent}%
                Wind Speed: ${report.windSpeedKmh} km/h
            """.trimIndent()

            handleAiConversation(
                userPrompt = originalPrompt,
                extraContext = contextData,
                badge = "Live Weather"
            )
        } finally {
            _isThinking.value = false
        }
    }

    private suspend fun handleWebSearchCommand(originalPrompt: String, searchQuery: String) {
        if (!isOnlineAiActive.value) {
            val offlineRes = offlineAiEngine.answerOffline(searchQuery, settings.value.language)
            respondDirectly(offlineRes.text, offlineRes.badge)
            return
        }

        _isThinking.value = true
        try {
            val searchHit = webToolsClient.searchInternet(searchQuery)
            val contextData = if (searchHit != null) {
                """
                Live Web Search Result (${searchHit.title}):
                ${searchHit.snippet}
                Source: ${searchHit.sourceUrl}
                """.trimIndent()
            } else {
                "No instant summary snippet returned from Wikipedia/DuckDuckGo for '$searchQuery'. Answer accurately using general knowledge and note if real-time verification is needed."
            }
            handleAiConversation(
                userPrompt = originalPrompt,
                extraContext = contextData,
                badge = if (searchHit != null) "Web Search" else "Gemini AI"
            )
        } finally {
            _isThinking.value = false
        }
    }

    private suspend fun handleAiConversation(
        userPrompt: String,
        extraContext: String?,
        badge: String
    ) {
        val prefs = settings.value
        val onlineActive = isOnlineAiActive.value

        if (!onlineActive) {
            val offlineRes = offlineAiEngine.answerOffline(userPrompt, prefs.language)
            respondDirectly(offlineRes.text, offlineRes.badge)
            return
        }

        _isThinking.value = true
        _streamingReply.value = null
        try {
            val recent = chatRepository.getRecentHistory(limit = 14)
                .dropLast(1) // exclude the message we just inserted so sendMessageStream doesn't duplicate it

            val reply = onlineAiRepository.sendConversationalMessage(
                userPrompt = userPrompt,
                language = prefs.language,
                recentMessages = recent,
                extraContext = extraContext,
                onPartialText = { partial ->
                    _streamingReply.value = partial
                }
            )

            _streamingReply.value = null
            if (reply.isNotBlank()) {
                chatRepository.saveMessage(
                    isUser = false,
                    text = reply,
                    language = prefs.language,
                    modeLabel = "Online AI",
                    badge = badge
                )
                maybeAutoSpeak(reply)
            } else {
                _errorBanner.value = "AI returned an empty response. Please try again."
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Online AI timed out after fallback", e)
            _streamingReply.value = null
            _errorBanner.value = "AI response timed out. Check your connection or switch to Offline Mode."
        } catch (e: CancellationException) {
            _streamingReply.value = null
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Online AI request failed", e)
            _streamingReply.value = null
            _errorBanner.value = e.localizedMessage ?: "Online AI request failed."
        } finally {
            _isThinking.value = false
        }
    }

    private suspend fun respondDirectly(message: String, badge: String) {
        val prefs = settings.value
        val modeLabel = if (isOnlineAiActive.value) "Online AI" else "Offline AI"
        chatRepository.saveMessage(
            isUser = false,
            text = message,
            language = prefs.language,
            modeLabel = modeLabel,
            badge = badge
        )
        maybeAutoSpeak(message)
    }

    private fun maybeAutoSpeak(text: String) {
        val prefs = settings.value
        if (prefs.autoSpeakResponses) {
            voiceSynthesisManager.speak(text, prefs.language, prefs.voiceGender, prefs.speechRate)
        }
    }

    override fun onCleared() {
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        voiceRecognitionManager.release()
        voiceSynthesisManager.release()
        phoneController.release()
        super.onCleared()
    }
}
