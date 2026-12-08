package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextButton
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

/** Miuix group: SmallTitle outside, standard Card inside. */
@Composable
fun MiuixGroup(
    title: String,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    SmallTitle(text = title)
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = insideMargin,
        content = content,
    )
}

/** Standard Miuix divider between content inside a card. */
@Composable
fun MiuixGroupDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
}
