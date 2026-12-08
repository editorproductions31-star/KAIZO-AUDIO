package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KaizoDarkColorScheme = darkColorScheme(
    primary = NeonBlue,
    onPrimary = KaizoAbyss,
    primaryContainer = NeonBlueDim,
    onPrimaryContainer = IceCyan,
    secondary = ElectricCobalt,
    onSecondary = TextPrimary,
    secondaryContainer = KaizoPanelElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = MeterGreen,
    onTertiary = KaizoAbyss,
    background = KaizoAbyss,
    onBackground = TextPrimary,
    surface = KaizoChassis,
    onSurface = TextPrimary,
    surfaceVariant = KaizoPanel,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = KaizoRecess,
    surfaceContainerLow = KaizoChassis,
    surfaceContainer = KaizoPanel,
    surfaceContainerHigh = KaizoPanelElevated,
    outline = KaizoBezel,
    outlineVariant = KaizoBezelBright,
    error = MeterRed,
    onError = TextPrimary
)

val KaizoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun KaizoAudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KaizoDarkColorScheme,
        typography = Typography,
        shapes = KaizoShapes,
        content = content
    )
}
