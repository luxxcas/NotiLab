/**
 * 玻璃材质公共能力：柔光背景采样层、语义图标与对话框操作按钮。
 * 背景只记录不透明底色，玻璃表面本身不参与采样。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 在内容层记录柔光背景，供同页玻璃顶栏、导航栏与弹层采样。
 * 背景色使用 surface 而非 background：遵循 Miuix Glass 官方示例的不透明采样层做法，
 * 也与 surfaceContainer 卡片在浅色/深色主题下保持稳定层级差；颜色本身仍来自 MiuixTheme。
 */
@Composable
fun Modifier.glassAmbient(backdrop: LayerBackdrop): Modifier {
    return this
        .layerBackdrop(backdrop)
        .background(MiuixTheme.colorScheme.surface)
}

/**
 * 自主设计（未采用 Miuix 默认玻璃材质原色）：在 puredThinGlass 上叠加 surfaceContainerHighest 72%。
 * 原因：用户要求纯色页面上顶栏圆形图标按钮的轮廓必须可见；模糊与形状仍由 Miuix 提供。
 */
@Composable
fun appBarGlassMaterial(): GlassMaterial {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return GlassMaterials.puredThinGlass(isDark).copy(
        first = GlassColorLayer(
            color = MiuixTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
            mode = GlassColorBlendMode.SrcOver,
        ),
    )
}

@Composable
fun GlassSymbol(
    symbol: VariableSymbol,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    weight: Float = SymbolWeights.Regular,
) {
    Image(
        painter = rememberSymbolPainter(symbol, weight = weight),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) },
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
