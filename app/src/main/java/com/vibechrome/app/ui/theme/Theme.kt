package com.vibechrome.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * Palette "Maquette VibeChrome" (Chrome Android Material 3).
 * Sombre : contenu #111318, barres #191C22, pilule #282B33,
 *          carte menu #22262F, bandeau d'actions #1B1E26.
 * Clair  : contenu blanc, barres #F1F3F4, pilule #E3E7ED.
 */
private val ChromeBlue = Color(0xFF1A73E8)
private val ChromeBlueDark = Color(0xFF8AB4F8)
private val ChromeBlueContainer = Color(0xFFD3E3FD)
private val ChromeBlueContainerDark = Color(0xFF0842A0)
private val OnBlueDark = Color(0xFF062E6F)
private val DeepBlue = Color(0xFF041E49)

private val LightColors = lightColorScheme(
    primary = ChromeBlue,
    onPrimary = Color.White,
    primaryContainer = ChromeBlueContainer,
    onPrimaryContainer = DeepBlue,
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EAED),
    onSecondaryContainer = Color(0xFF1F1F1F),
    tertiary = Color(0xFF34A853),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCEEAD6),
    onTertiaryContainer = Color(0xFF0D652D),
    background = Color.White,
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFF1F3F4),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFE3E7ED),
    onSurfaceVariant = Color(0xFF5F6368),
    surfaceContainerLowest = Color(0xFFE8EAED),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF1F3F4),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE8EAED),
    outline = Color(0xFF80868B),
    outlineVariant = Color(0xFFDADCE0),
    inverseSurface = Color(0xFF303134),
    inverseOnSurface = Color(0xFFF1F3F4),
    scrim = Color.Black
)

private val DarkColors = darkColorScheme(
    primary = ChromeBlueDark,
    onPrimary = OnBlueDark,
    primaryContainer = ChromeBlueContainerDark,
    onPrimaryContainer = ChromeBlueContainer,
    secondary = Color(0xFF9AA0A6),
    onSecondary = Color(0xFF111318),
    secondaryContainer = Color(0xFF282B33),
    onSecondaryContainer = Color(0xFFE3E2E6),
    tertiary = Color(0xFF81C995),
    onTertiary = Color(0xFF0D652D),
    tertiaryContainer = Color(0xFF1E3A2A),
    onTertiaryContainer = Color(0xFFCEEAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF191C22),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF282B33),
    onSurfaceVariant = Color(0xFF9AA0A6),
    surfaceContainerLowest = Color(0xFF14171C),
    surfaceContainerLow = Color(0xFF16191F),
    surfaceContainer = Color(0xFF1B1E26),
    surfaceContainerHigh = Color(0xFF22262F),
    surfaceContainerHighest = Color(0xFF282B33),
    outline = Color(0xFF8A8F98),
    outlineVariant = Color(0xFF3C4043),
    inverseSurface = Color(0xFFE3E2E6),
    inverseOnSurface = Color(0xFF111318),
    scrim = Color.Black
)

@Composable
fun VibeChromeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
