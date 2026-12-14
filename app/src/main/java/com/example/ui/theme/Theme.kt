package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NexusDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = TextPrimary,
    primaryContainer = NeonVioletDeep,
    onPrimaryContainer = NeonVioletBright,
    secondary = ElectricCyan,
    onSecondary = NexusObsidian,
    secondaryContainer = ElectricCyanDeep,
    onSecondaryContainer = ElectricBlue,
    tertiary = EmeraldVerified,
    onTertiary = NexusObsidian,
    error = CrimsonEmergency,
    onError = TextPrimary,
    errorContainer = CrimsonEmergencyDark,
    onErrorContainer = TextPrimary,
    background = NexusObsidian,
    onBackground = TextPrimary,
    surface = NexusCarbon,
    onSurface = TextPrimary,
    surfaceVariant = NexusSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = NexusBorderSubtle
)

val NexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun NexusUltraCodeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexusDarkColorScheme,
        typography = NexusTypography,
        shapes = NexusShapes,
        content = content
    )
}
