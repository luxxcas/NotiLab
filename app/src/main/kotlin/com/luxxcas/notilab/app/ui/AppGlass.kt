/**
 * 玻璃材质公共能力：柔光背景采样层、语义图标与对话框操作按钮。
 * 背景只记录不透明底色与淡色光晕，玻璃表面本身不参与采样。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 在内容层记录柔光背景，供同页玻璃顶栏、导航栏与弹层采样。 */
@Composable
fun Modifier.glassAmbient(backdrop: LayerBackdrop): Modifier {
    val background = MiuixTheme.colorScheme.background
    val base = if (background.luminance() < 0.5f) {
        lerp(background, Color.Black, 0.28f)
    } else {
        lerp(background, MiuixTheme.colorScheme.onBackground, 0.07f)
    }
    val primary = MiuixTheme.colorScheme.primary
    val tertiary = MiuixTheme.colorScheme.secondaryContainer
    return this
        .layerBackdrop(backdrop)
        .background(base)
        .drawBehind {
            drawRect(base)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.02f),
                    radius = size.width * 1.05f,
                ),
                center = Offset(size.width * 0.05f, size.height * 0.02f),
                radius = size.width * 1.05f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 0.72f),
                    radius = size.width * 0.95f,
                ),
                center = Offset(size.width * 0.95f, size.height * 0.72f),
                radius = size.width * 0.95f,
            )
        }
}

@Composable
fun GlassSymbol(
    symbol: VariableSymbol,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    weight: Float = SymbolWeights.Normal,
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
