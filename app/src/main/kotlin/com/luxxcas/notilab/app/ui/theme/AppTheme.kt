/**
 * 主题定义：只映射应用内的主题选项到 Miuix 主题控制器，
 * 颜色、文字与交互反馈全部交由 MiuixTheme 统一注入。
 */
package com.luxxcas.notilab.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun NotiLabTheme(themeMode: String, content: @Composable () -> Unit) {
    val mode = when (themeMode) {
        "light" -> ColorSchemeMode.Light
        "dark" -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    val controller = remember(mode) { ThemeController(colorSchemeMode = mode) }
    MiuixTheme(controller = controller, content = content)
}
