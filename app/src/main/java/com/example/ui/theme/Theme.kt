package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AaiyraDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = InkOnAccent,
    primaryContainer = CyanMuted,
    onPrimaryContainer = InkPrimary,
    secondary = VioletAurora,
    onSecondary = InkPrimary,
    secondaryContainer = VioletMuted,
    onSecondaryContainer = InkPrimary,
    tertiary = EmeraldLive,
    onTertiary = InkOnAccent,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    outline = ObsidianBorder,
    error = CoralAlert,
    onError = InkPrimary,
)

private val AaiyraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AaiyraTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AaiyraDarkColorScheme,
        typography = AaiyraTypography,
        shapes = AaiyraShapes,
        content = content,
    )
}
