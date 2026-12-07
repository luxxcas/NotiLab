package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun BackIcon() {
    Image(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
        contentDescription = "返回",
    )
}

@Composable
fun DeleteIcon() {
    Image(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
        contentDescription = "删除",
    )
}

@Composable
fun PrimaryTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColorsPrimary(),
    )
}
