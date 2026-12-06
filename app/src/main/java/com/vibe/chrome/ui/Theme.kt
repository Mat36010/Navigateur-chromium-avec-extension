package com.vibe.chrome.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Background = Color(0xFF0E1116)
val SurfaceColor = Color(0xFF161B26)
val SurfaceHigh = Color(0xFF1F2634)
val PrimaryBlue = Color(0xFF4FC3F7)
val PrimaryPurple = Color(0xFF7C4DFF)
val TextPrimary = Color(0xFFE8EAF0)
val TextSecondary = Color(0xFF9AA3B5)
val BorderColor = Color(0xFF27303F)
val ErrorColor = Color(0xFFEF5350)
val SuccessColor = Color(0xFF66BB6A)

private val DarkScheme = darkColorScheme(
    primary = PrimaryBlue,
    secondary = PrimaryPurple,
    background = Background,
    surface = SurfaceColor,
    surfaceVariant = SurfaceHigh,
    onPrimary = Color(0xFF062033),
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = BorderColor,
    error = ErrorColor
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0277BD),
    secondary = PrimaryPurple,
    background = Color(0xFFF6F8FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE9EDF5),
    onPrimary = Color.White,
    onBackground = Color(0xFF14181F),
    onSurface = Color(0xFF14181F),
    onSurfaceVariant = Color(0xFF5A6474),
    outline = Color(0xFFC9D0DC),
    error = Color(0xFFC62828)
)

enum class ThemeMode { SYSTEM, DARK, LIGHT }

@Composable
fun VibeChromeTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content
    )
}
