package com.vibebrowser.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Blue10 = Color(0xFF001C3B)
private val Blue30 = Color(0xFF004B90)
private val Blue40 = Color(0xFF1A73E8)
private val Blue80 = Color(0xFFA8C8FF)
private val Blue90 = Color(0xFFD2E4FF)
private val BlueGrey80 = Color(0xFFB8C7DB)
private val BlueGrey90 = Color(0xFFD4E3F7)
private val Teal80 = Color(0xFF83D2E4)
private val Teal90 = Color(0xFFB4EBF8)

private val LightColors = lightColorScheme(
    primary = Blue40,
    onPrimary = Color.White,
    primaryContainer = Blue90,
    onPrimaryContainer = Blue10,
    secondary = BlueGrey80,
    secondaryContainer = BlueGrey90,
    tertiary = Teal80,
    tertiaryContainer = Teal90
)

private val DarkColors = darkColorScheme(
    primary = Blue80,
    onPrimary = Blue10,
    primaryContainer = Blue30,
    onPrimaryContainer = Blue90,
    secondary = BlueGrey80,
    secondaryContainer = Blue30,
    tertiary = Teal80,
    tertiaryContainer = Blue30
)

@Composable
fun VibeBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
