package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ModelDownloadState
import com.example.control.PhoneController
import com.example.data.AiBrainMode
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.LanguageCapabilityStatus
import com.example.data.VoiceGender
import com.example.data.WakeWordSensitivity
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceBorder
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.StatusOfflineAmber
import com.example.ui.theme.StatusOnlineGreen
import com.example.ui.theme.StatusPrivacyRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    capabilityStatus: LanguageCapabilityStatus,
    modelDownloadState: ModelDownloadState,
    isNetworkAvailable: Boolean,
    isWakeServiceRunning: Boolean,
    phoneController: PhoneController,
    onBack: () -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSelectVoiceGender: (VoiceGender) -> Unit,
    onChangeSpeechRate: (Float) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onInstallTtsData: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSelectWakeSensitivity: (WakeWordSensitivity) -> Unit,
    onSelectAiMode: (AiBrainMode) -> Unit,
    onDownloadOfflinePack: () -> Unit,
    onDeleteOfflinePack: () -> Unit,
    onAttachCustomModelUri: (android.net.Uri) -> Unit,
    onClearHistory: () -> Unit,
    onRefreshCapabilities: () -> Unit
) {
    var permissionRefreshTick by remember { mutableIntStateOf(0) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTick++
        onRefreshCapabilities()
    }

    val modelFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAttachCustomModelUri(uri)
        }
    }

    // Re-evaluate live permissions whenever permissionRefreshTick updates
    val micGranted = remember(permissionRefreshTick) {
        phoneController.hasPermission(Manifest.permission.RECORD_AUDIO)
    }
    val cameraGranted = remember(permissionRefreshTick) {
        phoneController.hasPermission(Manifest.permission.CAMERA)
    }
    val contactsGranted = remember(permissionRefreshTick) {
        phoneController.hasPermission(Manifest.permission.READ_CONTACTS)
    }
    val callGranted = remember(permissionRefreshTick) {
        phoneController.hasPermission(Manifest.permission.CALL_PHONE)
    }
    val notifGranted = remember(permissionRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            phoneController.hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F24), CosmicBg)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .align(Alignment.TopCenter)
                .widthIn(max = 760.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "DIPTI AI (दीप्ति) • Voice, Language, AI Brain & Privacy",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. LANGUAGE SUPPORT & CAPABILITY DIAGNOSTICS
                SettingsSectionCard(
                    title = "Language & Script",
                    icon = Icons.Default.Language
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistantLanguage.entries.forEach { lang ->
                            SelectablePill(
                                label = lang.nativeLabel,
                                selected = settings.language == lang,
                                onClick = { onSelectLanguage(lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_lang_${lang.code}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = CosmicSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (capabilityStatus.nativeTtsSupported) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = if (capabilityStatus.nativeTtsSupported) StatusOnlineGreen else StatusOfflineAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Speech & Voice Compatibility (${settings.language.displayName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = capabilityStatus.capabilitySummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Active Voice Engine: ${capabilityStatus.activeTtsVoiceName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            OutlinedButton(
                                onClick = onInstallTtsData,
                                modifier = Modifier.testTag("install_tts_data_button")
                            ) {
                                Text("Configure / Install Android TTS Voices")
                            }
                        }
                    }
                }

                // 2. VOICE SYNTHESIS SETTINGS
                SettingsSectionCard(
                    title = "Voice Synthesis",
                    icon = Icons.Default.RecordVoiceOver
                ) {
                    Text(
                        text = "Assistant Voice",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VoiceGender.entries.forEach { gender ->
                            SelectablePill(
                                label = gender.label,
                                selected = settings.voiceGender == gender,
                                onClick = { onSelectVoiceGender(gender) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_voice_${gender.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Speaking Speed",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", settings.speechRate),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onChangeSpeechRate,
                        valueRange = 0.5f..2.0f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricViolet,
                            inactiveTrackColor = CosmicSurfaceBorder
                        ),
                        modifier = Modifier.testTag("speech_speed_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Speak Responses",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Read Dipti AI replies aloud automatically when supported",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoSpeakResponses,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet),
                            modifier = Modifier.testTag("auto_speak_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier.testTag("test_voice_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview Selected Voice")
                    }
                }

                // 3. WAKE WORD & BATTERY OPTIMIZATION
                SettingsSectionCard(
                    title = "Wake Word (\"Hey Dipti\")",
                    icon = Icons.Default.Hearing
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Activation Service",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isWakeServiceRunning) {
                                    "Active foreground microphone notification is visible."
                                } else {
                                    "Off — microphone only activates when you press the mic button."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isWakeServiceRunning) ElectricCyan else TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.wakeWordEnabled && isWakeServiceRunning,
                            onCheckedChange = onToggleWakeWord,
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet),
                            modifier = Modifier.testTag("wake_word_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Wake-Word Sensitivity",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WakeWordSensitivity.entries.forEach { level ->
                            SelectablePill(
                                label = level.label.substringBefore(" "),
                                selected = settings.wakeWordSensitivity == level,
                                onClick = { onSelectWakeSensitivity(level) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wake_sensitivity_${level.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = CosmicSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = StatusOfflineAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Battery Optimization Guidance (Motorola Edge & Android)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = "For reliable hands-free \"Hey Dipti\" listening, set Dipti AI battery usage to Unrestricted so Android does not pause the microphone service.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            OutlinedButton(
                                onClick = { phoneController.openBatteryOptimizationSettings() },
                                modifier = Modifier.testTag("battery_optimization_button")
                            ) {
                                Text("Open Battery Optimization Settings")
                            }
                        }
                    }
                }

                // 4. ONLINE / OFFLINE AI BRAIN & MODEL PACKS
                SettingsSectionCard(
                    title = "AI Brain & Offline Models",
                    icon = if (settings.preferredMode == AiBrainMode.ONLINE) Icons.Default.CloudDone else Icons.Default.CloudOff
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AiBrainMode.entries.forEach { mode ->
                            SelectablePill(
                                label = mode.label,
                                selected = settings.preferredMode == mode,
                                onClick = { onSelectAiMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (settings.preferredMode == AiBrainMode.ONLINE && isNetworkAvailable) {
                            "Online AI active via secure Firebase AI Logic (Gemini backend — zero API keys stored in APK)."
                        } else if (settings.preferredMode == AiBrainMode.ONLINE) {
                            "Network currently unavailable — automatically running Offline AI Engine until connectivity returns."
                        } else {
                            "Offline AI forced active — all commands, math, phone controls, and downloaded knowledge run locally."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = CosmicSurfaceBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Downloadable Offline Knowledge & Language Pack",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    when (modelDownloadState) {
                        ModelDownloadState.Idle -> {
                            Text(
                                text = "Download the lightweight Odia, Mundari, and general reference offline pack for offline lookups.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onDownloadOfflinePack,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                modifier = Modifier.testTag("download_offline_model_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Download Offline Pack")
                            }
                        }

                        is ModelDownloadState.Downloading -> {
                            Text(
                                text = modelDownloadState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { modelDownloadState.progress },
                                color = ElectricCyan,
                                trackColor = CosmicSurfaceBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }

                        is ModelDownloadState.Ready -> {
                            Text(
                                text = "Installed (${modelDownloadState.version}) • ${modelDownloadState.entryCount} topics • ${modelDownloadState.sizeKb} KB",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusOnlineGreen
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onDownloadOfflinePack,
                                    modifier = Modifier.testTag("update_offline_model_button")
                                ) {
                                    Text("Refresh Pack")
                                }
                                OutlinedButton(
                                    onClick = onDeleteOfflinePack,
                                    modifier = Modifier.testTag("delete_offline_model_button")
                                ) {
                                    Text("Remove", color = StatusPrivacyRed)
                                }
                            }
                        }

                        is ModelDownloadState.Error -> {
                            Text(
                                text = modelDownloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusPrivacyRed
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onDownloadOfflinePack,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                            ) {
                                Text("Retry Download")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { modelFilePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.testTag("import_local_model_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (settings.customOfflineModelName.isBlank()) {
                                "Select On-Device Model File (.task / .gguf / .json)"
                            } else {
                                "Model: ${settings.customOfflineModelName}"
                            }
                        )
                    }
                }

                // 5. PERMISSIONS DASHBOARD
                SettingsSectionCard(
                    title = "Android Permissions",
                    icon = Icons.Default.SettingsApplications
                ) {
                    PermissionStatusRow(
                        icon = Icons.Default.Mic,
                        title = "Microphone",
                        subtitle = "Voice commands and user-enabled Hey Dipti",
                        granted = micGranted,
                        onAction = {
                            if (micGranted) phoneController.openAppDetailsSettings()
                            else singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        testTag = "perm_mic_button"
                    )
                    PermissionStatusRow(
                        icon = Icons.Default.CameraAlt,
                        title = "Camera",
                        subtitle = "CameraX live viewfinder, shutter, and flashlight",
                        granted = cameraGranted,
                        onAction = {
                            if (cameraGranted) phoneController.openAppDetailsSettings()
                            else singlePermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        testTag = "perm_camera_button"
                    )
                    PermissionStatusRow(
                        icon = Icons.Default.Contacts,
                        title = "Contacts",
                        subtitle = "Look up saved contacts like Mother, Father, or Samir",
                        granted = contactsGranted,
                        onAction = {
                            if (contactsGranted) phoneController.openAppDetailsSettings()
                            else singlePermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        testTag = "perm_contacts_button"
                    )
                    PermissionStatusRow(
                        icon = Icons.Default.Call,
                        title = "Phone Calling",
                        subtitle = "Optional direct call after explicit confirmation dialog",
                        granted = callGranted,
                        onAction = {
                            if (callGranted) phoneController.openAppDetailsSettings()
                            else singlePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                        },
                        testTag = "perm_call_button"
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionStatusRow(
                            icon = Icons.Default.Notifications,
                            title = "Notifications",
                            subtitle = "Visible privacy notification while wake word is ON",
                            granted = notifGranted,
                            onAction = {
                                if (notifGranted) phoneController.openAppDetailsSettings()
                                else singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            testTag = "perm_notif_button"
                        )
                    }
                }

                // 6. PRIVACY, SECURITY & HISTORY
                SettingsSectionCard(
                    title = "Security, Privacy & Data",
                    icon = Icons.Default.Security
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "App Password Lock: Disabled",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Dipti AI never bypasses your Android lock screen. Use your phone's normal PIN, fingerprint, or biometric unlock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "• No secret background recording — mic privacy badge glows whenever listening.\n" +
                            "• Calls always require explicit dialog confirmation.\n" +
                            "• Chat history is stored locally on-device in Room SQLite.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showClearHistoryDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_chat_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = StatusPrivacyRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Local Chat History", color = StatusPrivacyRed)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = CosmicSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Clear Chat History?") },
            text = { Text("This permanently deletes all locally stored Dipti AI conversations from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusPrivacyRed),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(stringResource(R.string.action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = CosmicSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CosmicSurfaceBorder, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            content()
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) ElectricViolet.copy(alpha = 0.28f) else CosmicBg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .border(
                width = 1.dp,
                color = if (selected) ElectricViolet else CosmicSurfaceBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Color.White else TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) StatusOnlineGreen else SoftLavender,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = if (granted) StatusOnlineGreen.copy(alpha = 0.16f) else ElectricViolet.copy(alpha = 0.22f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onAction)
                .testTag(testTag)
        ) {
            Text(
                text = if (granted) "Granted" else "Grant",
                style = MaterialTheme.typography.labelLarge,
                color = if (granted) StatusOnlineGreen else Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}
