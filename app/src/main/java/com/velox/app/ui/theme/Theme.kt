package com.velox.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VeloxDarkColorScheme = darkColorScheme(
    primary = VermilionPrimary,
    onPrimary = TextPrimary,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = VermilionGlow,
    secondary = ElectricTeal,
    onSecondary = ObsidianVoid,
    secondaryContainer = ElectricTealDim,
    onSecondaryContainer = ElectricTeal,
    tertiary = CinemaAmber,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = ErrorCrimson,
    onError = TextPrimary,
    errorContainer = ErrorCrimsonDim,
    onErrorContainer = ErrorCrimson
)

@Composable
fun VeloxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VeloxDarkColorScheme,
        typography = VeloxTypography,
        content = content
    )
}
