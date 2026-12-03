package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantVoiceState
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonPinkGlow
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AssistantOrb(
    voiceState: AssistantVoiceState,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 156.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_motion")

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    AssistantVoiceState.THINKING -> 2200
                    AssistantVoiceState.LISTENING -> 3600
                    AssistantVoiceState.SPEAKING -> 3000
                    AssistantVoiceState.IDLE -> 9000
                },
                easing = LinearEasing
            )
        ),
        label = "orb_rotation"
    )

    val breathing by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    AssistantVoiceState.LISTENING -> 650
                    AssistantVoiceState.SPEAKING -> 520
                    AssistantVoiceState.THINKING -> 900
                    AssistantVoiceState.IDLE -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    val reactiveScale by animateFloatAsState(
        targetValue = when (voiceState) {
            AssistantVoiceState.LISTENING -> 1f + (rmsLevel * 0.16f)
            AssistantVoiceState.SPEAKING -> 1.05f
            AssistantVoiceState.THINKING -> 1.02f
            AssistantVoiceState.IDLE -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 280f),
        label = "rms_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("assistant_orb_button")
    ) {
        // Generated ambient cosmic aura backdrop
        Image(
            painter = painterResource(id = R.drawable.img_dipti_aura_1796327181705),
            contentDescription = stringResource(R.string.cd_dipti_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(orbSize)
                .scale(breathing * reactiveScale)
                .alpha(if (voiceState == AssistantVoiceState.IDLE) 0.78f else 0.96f)
                .clip(CircleShape)
        )

        // Custom Canvas reactive orbital energy waves
        Canvas(modifier = Modifier.size(orbSize)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            val primaryGradient = Brush.sweepGradient(
                colors = when (voiceState) {
                    AssistantVoiceState.LISTENING -> listOf(ElectricCyan, ElectricViolet, NeonPinkGlow, ElectricCyan)
                    AssistantVoiceState.SPEAKING -> listOf(NeonPinkGlow, ElectricViolet, ElectricCyan, NeonPinkGlow)
                    AssistantVoiceState.THINKING -> listOf(DeepIndigo, ElectricCyan, ElectricViolet, DeepIndigo)
                    AssistantVoiceState.IDLE -> listOf(ElectricViolet, DeepIndigo, ElectricCyan, ElectricViolet)
                },
                center = center
            )

            // Outer reactive ripple rings during Listening / Speaking
            if (voiceState == AssistantVoiceState.LISTENING || voiceState == AssistantVoiceState.SPEAKING) {
                val pulseBoost = if (voiceState == AssistantVoiceState.LISTENING) rmsLevel * 12f else 6f
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.28f),
                    radius = (radius * 0.88f) + pulseBoost,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // Rotating primary neural arc
            val arcInset = radius * 0.16f
            val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
            drawArc(
                brush = primaryGradient,
                startAngle = rotation,
                sweepAngle = if (voiceState == AssistantVoiceState.THINKING) 250f else 175f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )

            // Counter-rotating inner orbital arc
            val innerInset = radius * 0.28f
            val innerSize = Size(size.width - innerInset * 2f, size.height - innerInset * 2f)
            drawArc(
                brush = Brush.linearGradient(listOf(ElectricCyan, ElectricViolet)),
                startAngle = -rotation * 1.4f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerSize,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting energy spark dot
            val rad = Math.toRadians(rotation.toDouble())
            val orbitR = radius - arcInset
            val dotX = center.x + (orbitR * cos(rad)).toFloat()
            val dotY = center.y + (orbitR * sin(rad)).toFloat()
            drawCircle(
                color = Color.White,
                radius = 3.5.dp.toPx(),
                center = Offset(dotX, dotY)
            )

            // Inner glowing glass core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricViolet.copy(alpha = 0.72f),
                        DeepIndigo.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 0.56f
                ),
                radius = radius * 0.56f,
                center = center
            )
        }

        // Center state icon
        val centerIcon = when (voiceState) {
            AssistantVoiceState.LISTENING -> Icons.Default.GraphicEq
            AssistantVoiceState.THINKING -> Icons.Default.Psychology
            AssistantVoiceState.SPEAKING -> Icons.Default.VolumeUp
            AssistantVoiceState.IDLE -> Icons.Default.Mic
        }
        Icon(
            imageVector = centerIcon,
            contentDescription = when (voiceState) {
                AssistantVoiceState.LISTENING -> stringResource(R.string.status_listening)
                AssistantVoiceState.THINKING -> stringResource(R.string.status_thinking)
                AssistantVoiceState.SPEAKING -> stringResource(R.string.status_speaking)
                AssistantVoiceState.IDLE -> stringResource(R.string.cd_mic_start)
            },
            tint = Color.White,
            modifier = Modifier.size(34.dp)
        )
    }
}
