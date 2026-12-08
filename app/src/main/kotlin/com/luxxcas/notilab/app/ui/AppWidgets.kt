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
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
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

/** Consistent Miuix section: small title outside, visible rounded card inside. */
@Composable
fun MiuixGroup(
    title: String,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    cardColor: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.surfaceContainerHigh,
    content: @Composable ColumnScope.() -> Unit,
) {
    SmallTitle(
        text = title,
        insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = insideMargin,
        colors = CardDefaults.defaultColors(color = cardColor),
        content = content,
    )
}

/** Divider that respects the card edge padding. */
@Composable
fun MiuixGroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MiuixTheme.colorScheme.dividerLine,
    )
}
