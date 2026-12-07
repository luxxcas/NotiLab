package com.luxxcas.notilab.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** MonetSystem keeps the HyperOS look and follows the system dark mode. */
@Composable
fun NotiLabTheme(themeMode: String, content: @Composable () -> Unit) {
    val mode = when (themeMode) {
        "light" -> ColorSchemeMode.MonetLight
        "dark" -> ColorSchemeMode.MonetDark
        "system-static" -> ColorSchemeMode.System
        else -> ColorSchemeMode.MonetSystem
    }
    val controller = remember(mode) { ThemeController(mode) }
    MiuixTheme(controller = controller, content = content)
}
