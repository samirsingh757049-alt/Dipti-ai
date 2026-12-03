package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.command.CameraLaunchMode
import com.example.data.VoiceGender
import com.example.ui.AssistantEvent
import com.example.ui.AssistantViewModel
import com.example.ui.components.CallConfirmationDialog
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.DiptiAiTheme

const val ROUTE_ASSISTANT = "assistant"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_CAMERA = "camera"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Full edge-to-edge dark futuristic chrome
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // STEP 3: Render Dipti AI Compose UI
        setContent {
            DiptiAiTheme {
                DiptiAppRoot()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

@Composable
private fun DiptiAppRoot(
    viewModel: AssistantViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.micRmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isOnlineAiActive by viewModel.isOnlineAiActive.collectAsStateWithLifecycle()
    val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val capabilityStatus by viewModel.capabilityStatus.collectAsStateWithLifecycle()
    val modelDownloadState by viewModel.modelDownloadState.collectAsStateWithLifecycle()
    val pendingCall by viewModel.pendingCall.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    var lastRequestedPermission by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val requested = lastRequestedPermission
        lastRequestedPermission = null
        if (granted && requested != null) {
            viewModel.onPermissionGranted(requested)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AssistantEvent.OpenCamera -> {
                    navController.navigate("$ROUTE_CAMERA/${event.mode.name}")
                }

                is AssistantEvent.RequestPermission -> {
                    lastRequestedPermission = event.permission
                    permissionLauncher.launch(event.permission)
                }

                is AssistantEvent.ShowNotice -> {
                    snackbarHostState.showSnackbar(event.message)
                }

                is AssistantEvent.LaunchIntent -> {
                    try {
                        context.startActivity(event.intent)
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar("Unable to open requested system screen on this device.")
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = CosmicBg,
        snackbarHost = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                SnackbarHost(hostState = snackbarHostState)
            }
        }
    ) { _ ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_ASSISTANT,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(ROUTE_ASSISTANT) {
                AssistantScreen(
                    settings = settings,
                    messages = messages,
                    streamingReply = streamingReply,
                    voiceState = voiceState,
                    rmsLevel = rmsLevel,
                    partialTranscript = partialTranscript,
                    isOnlineAiActive = isOnlineAiActive,
                    isWakeServiceRunning = isWakeServiceRunning,
                    isFlashlightOn = isFlashlightOn,
                    capabilityStatus = capabilityStatus,
                    errorBanner = errorBanner,
                    onDismissError = viewModel::dismissError,
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleVoiceGender = {
                        val next = if (settings.voiceGender == VoiceGender.FEMALE) {
                            VoiceGender.MALE
                        } else {
                            VoiceGender.FEMALE
                        }
                        viewModel.setVoiceGender(next)
                    },
                    onToggleListening = viewModel::toggleListening,
                    onStopSpeaking = viewModel::stopSpeaking,
                    onSpeakMessage = viewModel::speakText,
                    onSendText = viewModel::submitUserInput,
                    onOpenCamera = {
                        navController.navigate("$ROUTE_CAMERA/${CameraLaunchMode.BACK.name}")
                    },
                    onToggleFlashlight = viewModel::toggleFlashlightQuick,
                    onOpenSettings = {
                        navController.navigate(ROUTE_SETTINGS)
                    }
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    capabilityStatus = capabilityStatus,
                    modelDownloadState = modelDownloadState,
                    isNetworkAvailable = isNetworkAvailable,
                    isWakeServiceRunning = isWakeServiceRunning,
                    phoneController = viewModel.phoneController,
                    onBack = { navController.popBackStack() },
                    onSelectLanguage = viewModel::setLanguage,
                    onSelectVoiceGender = viewModel::setVoiceGender,
                    onChangeSpeechRate = viewModel::setSpeechRate,
                    onToggleAutoSpeak = viewModel::setAutoSpeak,
                    onTestVoice = viewModel::testVoiceOutput,
                    onInstallTtsData = viewModel::openInstallTtsData,
                    onToggleWakeWord = viewModel::setWakeWordEnabled,
                    onSelectWakeSensitivity = viewModel::setWakeWordSensitivity,
                    onSelectAiMode = viewModel::setPreferredMode,
                    onDownloadOfflinePack = viewModel::downloadOfflinePack,
                    onDeleteOfflinePack = viewModel::deleteOfflinePack,
                    onAttachCustomModelUri = viewModel::attachCustomOfflineModel,
                    onClearHistory = viewModel::clearChatHistory,
                    onRefreshCapabilities = viewModel::refreshCapabilities
                )
            }

            composable(
                route = "$ROUTE_CAMERA/{mode}",
                arguments = listOf(navArgument("mode") { type = NavType.StringType })
            ) { backStackEntry ->
                val modeName = backStackEntry.arguments?.getString("mode")
                val mode = CameraLaunchMode.entries.firstOrNull { it.name == modeName }
                    ?: CameraLaunchMode.BACK
                CameraScreen(
                    initialMode = mode,
                    onBack = { navController.popBackStack() },
                    onPhotoSaved = { savedMsg ->
                        viewModel.onPhotoCaptured(savedMsg)
                    }
                )
            }
        }
    }

    // Explicit Call Confirmation Dialog — never places a call without authorization
    pendingCall?.let { confirmation ->
        CallConfirmationDialog(
            pendingCall = confirmation,
            onConfirmDirectCall = { viewModel.confirmPendingCall(useDirectCall = true) },
            onOpenDialer = { viewModel.confirmPendingCall(useDirectCall = false) },
            onDismiss = viewModel::cancelPendingCall
        )
    }
}
