package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.AssistantVoiceState
import com.example.data.ChatMessageEntity
import com.example.data.LanguageCapabilityStatus
import com.example.data.VoiceGender
import com.example.ui.components.AssistantOrb
import com.example.ui.components.ChatMessageCard
import com.example.ui.components.StreamingReplyCard
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceBorder
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.StatusOfflineAmber
import com.example.ui.theme.StatusOnlineGreen
import com.example.ui.theme.StatusPrivacyRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AssistantScreen(
    settings: AssistantSettings,
    messages: List<ChatMessageEntity>,
    streamingReply: String?,
    voiceState: AssistantVoiceState,
    rmsLevel: Float,
    partialTranscript: String,
    isOnlineAiActive: Boolean,
    isWakeServiceRunning: Boolean,
    isFlashlightOn: Boolean,
    capabilityStatus: LanguageCapabilityStatus,
    errorBanner: String?,
    onDismissError: () -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onToggleVoiceGender: () -> Unit,
    onToggleListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onSendText: (String) -> Unit,
    onOpenCamera: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var draftText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isMicPrivacyActive = voiceState == AssistantVoiceState.LISTENING || isWakeServiceRunning

    LaunchedEffect(messages.size, streamingReply) {
        val targetIndex = (messages.size + if (streamingReply != null) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0F24),
                        CosmicBg,
                        Color(0xFF050711)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 1. Top Brand & Status Header
            AssistantTopHeader(
                isOnlineAiActive = isOnlineAiActive,
                isMicPrivacyActive = isMicPrivacyActive,
                onOpenSettings = onOpenSettings
            )

            // 2. Language, Voice & Quick Action Control Strip
            QuickControlStrip(
                selectedLanguage = settings.language,
                voiceGender = settings.voiceGender,
                isFlashlightOn = isFlashlightOn,
                onSelectLanguage = onSelectLanguage,
                onToggleVoiceGender = onToggleVoiceGender,
                onOpenCamera = onOpenCamera,
                onToggleFlashlight = onToggleFlashlight
            )

            // 3. Adaptive Main Workspace (Compact stacked vs Expanded 2-pane)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWideLayout = maxWidth >= 720.dp
                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            OrbHeroSection(
                                voiceState = voiceState,
                                rmsLevel = rmsLevel,
                                partialTranscript = partialTranscript,
                                isWakeServiceRunning = isWakeServiceRunning,
                                capabilityStatus = capabilityStatus,
                                compact = false,
                                onOrbClick = onToggleListening,
                                onStopSpeaking = onStopSpeaking
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        ) {
                            ErrorBannerRow(errorBanner = errorBanner, onDismiss = onDismissError)
                            ChatTimelineSection(
                                messages = messages,
                                streamingReply = streamingReply,
                                language = settings.language,
                                listState = listState,
                                onSuggestionClick = onSendText,
                                onSpeakMessage = onSpeakMessage,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OrbHeroSection(
                            voiceState = voiceState,
                            rmsLevel = rmsLevel,
                            partialTranscript = partialTranscript,
                            isWakeServiceRunning = isWakeServiceRunning,
                            capabilityStatus = capabilityStatus,
                            compact = messages.isNotEmpty(),
                            onOrbClick = onToggleListening,
                            onStopSpeaking = onStopSpeaking
                        )

                        ErrorBannerRow(errorBanner = errorBanner, onDismiss = onDismissError)

                        ChatTimelineSection(
                            messages = messages,
                            streamingReply = streamingReply,
                            language = settings.language,
                            listState = listState,
                            onSuggestionClick = onSendText,
                            onSpeakMessage = onSpeakMessage,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Bottom Input Dock + Large Mic Button
            BottomVoiceInputDock(
                draftText = draftText,
                onDraftChange = { draftText = it },
                voiceState = voiceState,
                onSend = {
                    if (draftText.isNotBlank()) {
                        onSendText(draftText)
                        draftText = ""
                    }
                },
                onToggleListening = onToggleListening
            )
        }
    }
}

@Composable
private fun AssistantTopHeader(
    isOnlineAiActive: Boolean,
    isMicPrivacyActive: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.img_launcher_dipti_1796327181212),
                contentDescription = stringResource(R.string.cd_dipti_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(ElectricViolet, ElectricCyan)),
                        shape = CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.brand_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.brand_subtitle_devanagari),
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Online / Offline Status Pill
                    Surface(
                        color = if (isOnlineAiActive) StatusOnlineGreen.copy(alpha = 0.16f)
                        else StatusOfflineAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnlineAiActive) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isOnlineAiActive) StatusOnlineGreen else StatusOfflineAmber,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isOnlineAiActive) stringResource(R.string.status_online)
                                else stringResource(R.string.status_offline),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnlineAiActive) StatusOnlineGreen else StatusOfflineAmber
                            )
                        }
                    }

                    // Explicit Privacy Microphone Indicator
                    AnimatedVisibility(
                        visible = isMicPrivacyActive,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = StatusPrivacyRed.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("mic_privacy_indicator")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(StatusPrivacyRed)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.status_mic_privacy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusPrivacyRed
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = CosmicSurfaceElevated,
            shape = CircleShape,
            modifier = Modifier
                .size(48.dp)
                .border(1.dp, CosmicSurfaceBorder, CircleShape)
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun QuickControlStrip(
    selectedLanguage: AssistantLanguage,
    voiceGender: VoiceGender,
    isFlashlightOn: Boolean,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onToggleVoiceGender: () -> Unit,
    onOpenCamera: () -> Unit,
    onToggleFlashlight: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistantLanguage.entries.forEach { lang ->
            val selected = lang == selectedLanguage
            Surface(
                color = if (selected) ElectricViolet.copy(alpha = 0.28f) else CosmicSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = if (selected) ElectricViolet else CosmicSurfaceBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectLanguage(lang) }
                    .testTag("lang_chip_${lang.code}")
            ) {
                Text(
                    text = lang.nativeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Color.White else TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Male / Female voice toggle pill
        Surface(
            color = CosmicSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggleVoiceGender)
                .testTag("voice_gender_chip")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = voiceGender.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
            }
        }

        // Quick Camera button
        Surface(
            color = CosmicSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .border(1.dp, CosmicSurfaceBorder, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenCamera)
                .testTag("quick_camera_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = stringResource(R.string.cd_camera),
                    tint = SoftLavender,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Camera",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
            }
        }

        // Quick Flashlight button
        Surface(
            color = if (isFlashlightOn) StatusOfflineAmber.copy(alpha = 0.22f) else CosmicSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .border(
                    1.dp,
                    if (isFlashlightOn) StatusOfflineAmber else CosmicSurfaceBorder,
                    RoundedCornerShape(16.dp)
                )
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggleFlashlight)
                .testTag("quick_flashlight_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    contentDescription = stringResource(R.string.cd_flashlight),
                    tint = if (isFlashlightOn) StatusOfflineAmber else TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isFlashlightOn) "Torch ON" else "Torch",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isFlashlightOn) StatusOfflineAmber else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun OrbHeroSection(
    voiceState: AssistantVoiceState,
    rmsLevel: Float,
    partialTranscript: String,
    isWakeServiceRunning: Boolean,
    capabilityStatus: LanguageCapabilityStatus,
    compact: Boolean,
    onOrbClick: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AssistantOrb(
            voiceState = voiceState,
            rmsLevel = rmsLevel,
            onClick = onOrbClick,
            orbSize = if (compact) 114.dp else 164.dp
        )

        Spacer(modifier = Modifier.height(6.dp))

        val statusLabel = when (voiceState) {
            AssistantVoiceState.LISTENING -> stringResource(R.string.status_listening)
            AssistantVoiceState.THINKING -> stringResource(R.string.status_thinking)
            AssistantVoiceState.SPEAKING -> stringResource(R.string.status_speaking)
            AssistantVoiceState.IDLE -> if (isWakeServiceRunning) {
                stringResource(R.string.status_wake_active)
            } else {
                "Tap orb or mic • ${capabilityStatus.language.displayName}"
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge,
                color = when (voiceState) {
                    AssistantVoiceState.LISTENING -> ElectricCyan
                    AssistantVoiceState.SPEAKING -> SoftLavender
                    AssistantVoiceState.THINKING -> ElectricViolet
                    AssistantVoiceState.IDLE -> TextSecondary
                }
            )
            if (voiceState == AssistantVoiceState.SPEAKING) {
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    color = StatusPrivacyRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onStopSpeaking)
                        .testTag("stop_speaking_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = stringResource(R.string.cd_stop_speaking),
                            tint = StatusPrivacyRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Mute",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusPrivacyRed
                        )
                    }
                }
            }
        }

        if (voiceState == AssistantVoiceState.LISTENING && partialTranscript.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "\"$partialTranscript\"",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricCyan,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // Honest language fallback notice when native TTS isn't available for Odia/Mundari
        if (!capabilityStatus.nativeTtsSupported && !compact) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = CosmicSurface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CosmicSurfaceBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = capabilityStatus.capabilitySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorBannerRow(
    errorBanner: String?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = !errorBanner.isNullOrBlank()) {
        Surface(
            color = StatusPrivacyRed.copy(alpha = 0.16f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .border(1.dp, StatusPrivacyRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp)
            ) {
                Text(
                    text = errorBanner.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss notice",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatTimelineSection(
    messages: List<ChatMessageEntity>,
    streamingReply: String?,
    language: AssistantLanguage,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSuggestionClick: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty() && streamingReply == null) {
        val suggestions = when (language) {
            AssistantLanguage.ODIA -> listOf(
                "ନମସ୍କାର ଦୀପ୍ତି, ଆଜି ପାଣିପାଗ କେମିତି?",
                "Open YouTube",
                "Turn on flashlight",
                "Take a photo",
                "Translate water to Mundari",
                "Calculate 245 * 18"
            )
            AssistantLanguage.MUNDARI -> listOf(
                "Johar Dipti! Aam chika leka menam?",
                "Weather in Ranchi",
                "Open WhatsApp",
                "Turn on flashlight",
                "Take a photo",
                "Translate thank you to Odia"
            )
            AssistantLanguage.ENGLISH -> listOf(
                "Weather in Bhubaneswar",
                "Open YouTube",
                "Turn on flashlight",
                "Take a photo",
                "Translate hello to Odia & Mundari",
                "Search Odisha culture"
            )
        }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when (language) {
                    AssistantLanguage.ODIA -> "ନମସ୍କାର! ମୁଁ ଦୀପ୍ତି ଏଆଇ (DIPTI AI)"
                    AssistantLanguage.MUNDARI -> "Johar! Aing DIPTI AI taning"
                    AssistantLanguage.ENGLISH -> "How can Dipti AI help you today?"
                },
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Try a voice command or tap a quick starter below:",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                suggestions.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { prompt ->
                            Surface(
                                color = CosmicSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, CosmicSurfaceBorder, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSuggestionClick(prompt) }
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftLavender,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatMessageCard(
                    message = msg,
                    onSpeakClick = onSpeakMessage
                )
            }
            if (!streamingReply.isNullOrBlank()) {
                item(key = "streaming_reply") {
                    StreamingReplyCard(text = streamingReply)
                }
            }
        }
    }
}

@Composable
private fun BottomVoiceInputDock(
    draftText: String,
    onDraftChange: (String) -> Unit,
    voiceState: AssistantVoiceState,
    onSend: () -> Unit,
    onToggleListening: () -> Unit
) {
    val isListening = voiceState == AssistantVoiceState.LISTENING

    Surface(
        color = CosmicSurface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = CosmicSurfaceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = onDraftChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.input_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = CosmicSurfaceBorder,
                    focusedContainerColor = CosmicSurfaceElevated,
                    unfocusedContainerColor = CosmicBg,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = ElectricCyan
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                trailingIcon = {
                    if (draftText.isNotBlank()) {
                        IconButton(
                            onClick = onSend,
                            modifier = Modifier.testTag("send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send),
                                tint = ElectricCyan
                            )
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )

            // Large Futuristic Microphone FAB Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        if (isListening) {
                            Brush.linearGradient(listOf(StatusPrivacyRed, ElectricViolet))
                        } else {
                            Brush.linearGradient(listOf(ElectricViolet, DeepIndigo, ElectricCyan))
                        }
                    )
                    .clickable(onClick = onToggleListening)
                    .testTag("main_mic_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListening) {
                        stringResource(R.string.cd_mic_stop)
                    } else {
                        stringResource(R.string.cd_mic_start)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
