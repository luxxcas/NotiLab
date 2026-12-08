package com.luxxcas.notilab.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * HyperOS-style surfaces on top of Miuix's official color scheme API:
 * light gray canvas, white content cards, black section labels.
 */
private val HyperLight = lightColorScheme(
    background = Color(0xFFF5F5F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFEFF1),
    surfaceContainerHighest = Color(0xFFE6E6E9),
    primary = Color(0xFF3482FF),
)

private val HyperDark = darkColorScheme(
    background = Color(0xFF121214),
    surface = Color(0xFF1C1C1F),
    surfaceVariant = Color(0xFF1C1C1F),
    surfaceContainer = Color(0xFF1C1C1F),
    surfaceContainerHigh = Color(0xFF26262A),
    surfaceContainerHighest = Color(0xFF2E2E33),
    primary = Color(0xFF6CA0FF),
)

@Composable
fun NotiLabTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) HyperDark else HyperLight
    MiuixTheme(colors = colors, content = content)
}
