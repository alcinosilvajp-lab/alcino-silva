package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArcadeDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = MagentaContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = ArcadeAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = ArcadeAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = DeepCabinet,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCabinet,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = DeepCabinet,
    surfaceContainer = ElevatedCabinet,
    surfaceContainerHigh = HighestCabinet,
    outline = OutlineSubtle,
    error = CrimsonAlert,
    onError = TextPrimary
)

val ArcadeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArcadePulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ArcadeDarkColorScheme,
        typography = ArcadeTypography,
        shapes = ArcadeShapes,
        content = content
    )
}
