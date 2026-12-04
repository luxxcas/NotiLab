package com.luxxcas.notilab.app.ui

import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** Miuix theme (HyperOS style). Matches the project's declared UI choice. */
@Composable
fun NotiLabTheme(content: @Composable () -> Unit) {
    val controller = rememberThemeController()
    MiuixTheme(controller = controller, content = content)
}

@Composable
private fun rememberThemeController(): ThemeController =
    androidx.compose.runtime.remember { ThemeController(ColorSchemeMode.System) }
