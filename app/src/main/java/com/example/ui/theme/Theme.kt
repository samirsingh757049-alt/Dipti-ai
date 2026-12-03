package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DiptiDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = DeepIndigo,
    onPrimaryContainer = Color.White,
    secondary = ElectricCyan,
    onSecondary = CosmicBg,
    secondaryContainer = CosmicSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonPinkGlow,
    onTertiary = Color.White,
    background = CosmicBg,
    onBackground = TextPrimary,
    surface = CosmicSurface,
    onSurface = TextPrimary,
    surfaceVariant = CosmicSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CosmicSurfaceBorder,
    error = StatusPrivacyRed,
    onError = Color.White
)

private val DiptiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun DiptiAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DiptiDarkColorScheme,
        typography = Typography,
        shapes = DiptiShapes,
        content = content
    )
}
