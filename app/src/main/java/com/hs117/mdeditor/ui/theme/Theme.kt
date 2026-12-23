package com.hs117.mdeditor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hs117.mdeditor.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = Color(0xFF565E71),
    surface = Color(0xFFFAFAFA),
    background = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8EBF0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF00306B),
    primaryContainer = Color(0xFF1B3E77),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFBDC6DC),
    surface = Color(0xFF12161C),
    background = Color(0xFF0D1117),
    surfaceVariant = Color(0xFF272C34),
)

@Composable
fun MdEditorTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
