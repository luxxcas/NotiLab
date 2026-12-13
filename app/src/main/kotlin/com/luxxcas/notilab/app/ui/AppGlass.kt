/**
 * 玻璃材质公共能力：柔光背景采样层、语义图标与对话框操作按钮。
 * 背景只记录不透明底色，玻璃表面本身不参与采样。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 在内容层记录柔光背景，供同页玻璃顶栏、导航栏与弹层采样。
 * 实机核实：Miuix lightColorScheme 的 background 与 surfaceContainer 同为白色，卡片会完全失去层级；
 * 因此页面画布继续用 surface，与 Card 默认 surfaceContainer 保持层级差。颜色仍来自 MiuixTheme。
 */
@Composable
fun Modifier.glassAmbient(backdrop: LayerBackdrop): Modifier {
    return this
        .layerBackdrop(backdrop)
        .background(MiuixTheme.colorScheme.surface)
}

/**
 * 标准 Miuix 图标着色：VariableSymbolPainter 默认绘制黑色，必须使用 Miuix Icon 的 LocalContentColor。
 * 深色主题下 LocalContentColor 为 onBackground（近白），避免玻璃按钮里的图标仍是黑线而不可见。
 */
@Composable
fun GlassSymbol(
    symbol: VariableSymbol,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    weight: Float = SymbolWeights.Regular,
) {
    Icon(
        painter = rememberSymbolPainter(symbol, weight = weight),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

@Composable
fun RowScope.PrimaryGlassAction(text: String, onClick: () -> Unit) {
    GlassDialogButton(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        role = GlassDialogButtonRole.Primary,
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button)
    }
}
