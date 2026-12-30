package com.heysiri.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = SiriCyan,
    secondary = SiriViolet,
    tertiary = SiriMagenta,
    background = ObsidianBg,
    surface = DeepNight,
    surfaceVariant = GlassSurface,
    onPrimary = ObsidianBg,
    onSecondary = TextPrimary,
    onTertiary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = SiriError
)

@Composable
fun HeySiriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = HeySiriTypography,
        content = content
    )
}
