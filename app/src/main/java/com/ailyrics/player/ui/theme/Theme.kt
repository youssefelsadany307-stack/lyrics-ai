package com.ailyrics.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkPalette = darkColorScheme(
    primary = Color(0xFF7C4DFF),
    onPrimary = Color.White,
    secondary = Color(0xFF00E5FF),
    onSecondary = Color(0xFF001F24),
    background = Color(0xFF0B0D17),
    onBackground = Color(0xFFF3F4F8),
    surface = Color(0xFF151829),
    onSurface = Color(0xFFF3F4F8),
    surfaceVariant = Color(0xFF1F243A),
    onSurfaceVariant = Color(0xFFB5BCD4),
    error = Color(0xFFFF6B6B),
)

@Composable
fun AiLyricsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content,
    )
}
