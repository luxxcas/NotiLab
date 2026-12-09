package com.luxxcas.notilab.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * HyperOS-style surfaces on top of Miuix's official color scheme API:
 * light gray canvas, white content cards, black section labels.
 */
private val HyperLight = lightColorScheme(
    background = Color(0xFFF7F7F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFEFF1),
    surfaceContainerHighest = Color(0xFFE6E6E9),
    primary = Color(0xFF3482FF),
    // Miuix maps TextField background to secondaryContainer and unchecked checkbox to
    // secondary. Reuse official palette values with enough contrast on the sheet surface.
    secondary = Color(0xFFD9D9D9),
    secondaryVariant = Color(0xFFE8E8E8),
    secondaryContainer = Color(0xFFE8E8E8),
    onSecondaryContainer = Color(0x99000000),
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
    val mode = when (themeMode) {
        "light" -> ColorSchemeMode.Light
        "dark" -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    val controller = remember(mode) {
        ThemeController(
            colorSchemeMode = mode,
            lightColors = HyperLight,
            darkColors = HyperDark,
        )
    }
    MiuixTheme(controller = controller, content = content)
}
