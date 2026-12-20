package com.example.playero.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.playero.AppSettings

@Composable
fun PlayeroTheme(content: @Composable () -> Unit) {
    val s by AppSettings.state.collectAsState()
    val accent = Color(s.accent)
    val text = Color(s.text)
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = if (accent.luminance() > 0.5f) Color.Black else Color.White,
        secondaryContainer = accent.copy(alpha = 0.30f),
        onSecondaryContainer = text,
        background = Color(0xFF0E0E10),
        onBackground = text,
        surface = Color(0xFF141416),
        onSurface = text,
        surfaceVariant = Color(0xFF1E1E22),
        onSurfaceVariant = text.copy(alpha = 0.65f),
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides text, content = content)
    }
}
