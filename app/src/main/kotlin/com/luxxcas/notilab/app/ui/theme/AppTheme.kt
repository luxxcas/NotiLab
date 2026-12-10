/**
 * 主题定义：基于 Miuix 的 HyperOS 明暗色板与文字对比度。
 */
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
    background = Color(0xFFF1F1F4),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFEFF1),
    surfaceContainerHighest = Color(0xFFE6E6E9),
    primary = Color(0xFF3482FF),
    onSurfaceSecondary = Color(0xCC111114),
    onSurfaceVariantSummary = Color(0xFF6B6B72),
    onSurfaceVariantActions = Color(0xFF8B8B92),
    // Miuix maps TextField background to secondaryContainer and unchecked checkbox to
    // secondary. Reuse official palette values with enough contrast on the sheet surface.
    secondary = Color(0xFFE3E3E7),
    secondaryVariant = Color(0xFFFFFFFF),
    onSecondaryVariant = Color(0xFF111114),
    secondaryContainer = Color(0xFFF3F3F5),
    onSecondaryContainer = Color(0xFF5F5F66),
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
