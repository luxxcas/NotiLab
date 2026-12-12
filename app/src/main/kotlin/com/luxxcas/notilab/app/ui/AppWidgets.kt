/**
 * 通用 UI 组件：应用选择器、文本操作项、胶囊按钮与振动辅助。
 */
package com.luxxcas.notilab.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTitleDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Close3
import top.yukonga.miuix.kmp.icon.symbol.LikeSelected
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun PlainTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.primary,
    style: androidx.compose.ui.text.TextStyle = MiuixTheme.textStyles.body2,
    maxLines: Int = Int.MAX_VALUE,
    overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
    )
}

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
fun SelectAllIcon() {
    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll), contentDescription = "全选")
}

@Composable
fun CancelIcon() {
    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1), contentDescription = "取消")
}

@Composable
fun SheetCloseIcon() {
    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1), contentDescription = "关闭")
}

@Composable
fun SheetCheckIcon() {
    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok), contentDescription = "确定")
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
/** 统一功能区小标题：Miuix 灰色 footnote，靠近下方卡片，和卡片内标题左对齐。 */
@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
    )
}

@Composable
fun MiuixGroup(
    title: String,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionTitle(title)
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

/** Resolve a readable app name, with a launcher-label fallback for package-visibility edge cases. */
fun appLabel(context: Context, packageName: String): String {
    val pm = context.packageManager
    val label = runCatching { pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString() }.getOrNull()
    if (!label.isNullOrBlank() && label != packageName) return label
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val launcherLabel = pm.queryIntentActivities(intent, 0)
        .firstOrNull { it.activityInfo.packageName == packageName }
        ?.loadLabel(pm)
        ?.toString()
    return launcherLabel?.takeIf { it.isNotBlank() && it != packageName } ?: packageName
}

/** Rasterize a launcher icon once so the app picker shows a real high-res icon. */
@Composable
fun rememberAppIcon(drawable: Drawable): ImageBitmap = remember(drawable) {
    val width = drawable.intrinsicWidth.coerceIn(1, 192)
    val height = drawable.intrinsicHeight.coerceIn(1, 192)
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
    }.asImageBitmap()
}

data class ManageActions(
    val onSelectAll: () -> Unit,
    val onDelete: () -> Unit,
    val onCancel: () -> Unit,
)

data class AppChoice(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isSystem: Boolean,
)

fun loadInstalledApps(context: Context): List<AppChoice> {
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    return pm.getInstalledPackages(0)
        .mapNotNull { info ->
            val app = info.applicationInfo ?: return@mapNotNull null
            val system = (app.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or
                android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            AppChoice(info.packageName, appLabel(context, info.packageName), app.loadIcon(pm), system)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label }
}

/** 全局关闭振动时使用的空实现。 */
object NoOpHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/** 绕过应用振动开关的系统原始反馈，仅用于开关本身由关到开的一次确认。 */
val LocalSystemHapticFeedback = staticCompositionLocalOf<HapticFeedback> {
    error("LocalSystemHapticFeedback not provided")
}

@Composable
fun NumberPickerWithHaptics(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    label: (Int) -> String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    visibleItemCount: Int = 5,
) {
    HapticNumberPicker(
        value = value,
        onValueChange = onValueChange,
        range = range,
        label = label,
        enabled = enabled,
        visibleItemCount = visibleItemCount,
        modifier = modifier,
    )
}

/** 隐私说明：项目符号后的段落使用悬挂缩进，换行文字与首行首字对齐。 */
fun privacySummaryAnnotated() = buildAnnotatedString {
    val items = listOf(
        "通知使用权可在系统设置中随时关闭。",
        "导出的平台配置包含平台凭证，请勿分享给陌生人，以免泄露。",
        "可以关闭本应用的联网权限，继续使用本地功能，但关闭后将无法使用转发功能。",
    )
    items.forEachIndexed { index, text ->
        withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 18.sp))) {
            append("• $text")
            if (index < items.lastIndex) append("\n")
        }
    }
}

@Composable
fun PrivacyBullet(text: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "•",
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(20.dp),
        )
        Text(text = text, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
    }
}

@Composable
fun appSearchFieldColor(): Color {
    val surface = MiuixTheme.colorScheme.surface
    return if (surface.luminance() > 0.5f) Color(0xFFEFEFEF) else MiuixTheme.colorScheme.surfaceContainerHighest
}

@Composable
fun appTextFieldColors() = TextFieldDefaults.textFieldColors(
    backgroundColor = Color.White,
    labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
)

@Composable
fun rememberActionHaptics(enabled: Boolean): () -> Unit {
    val feedback = LocalHapticFeedback.current
    return {
        if (enabled) feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
}

@Composable
fun AppPickerSheet(
    show: Boolean,
    backdrop: LayerBackdrop,
    title: String,
    selected: Set<String>,
    apps: List<AppChoice>,
    haptic: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(show, selected) { mutableStateOf(selected) }
    var search by remember(show) { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    val filtered = apps.filter { app ->
        (showSystem || !app.isSystem) &&
            (search.isBlank() || app.label.contains(search, true) || app.packageName.contains(search, true))
    }
    val allSelected = filtered.isNotEmpty() && filtered.all { it.packageName in draft }
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        insideMargin = DpSize(16.dp, 0.dp),
        progressiveBlur = true,
        title = title,
        startAction = { IconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = { IconButton(onClick = { haptic(); onConfirm(draft) }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            InputField(
                query = search,
                onQueryChange = { search = it },
                onSearch = {},
                expanded = false,
                onExpandedChange = {},
                label = "搜索应用",
                color = appSearchFieldColor(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            GlassCard(colors = CardDefaults.defaultColors(color = Color.White)) {
                SwitchPreferenceRow("显示系统应用", showSystem) { showSystem = it; haptic() }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(items = filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (app.packageName in draft) ToggleableState.On else ToggleableState.Off,
                                onClick = { haptic(); draft = if (app.packageName in draft) draft - app.packageName else draft + app.packageName },
                            )
                            AppIcon(app.icon)
                            Text(text = app.label, style = MiuixTheme.textStyles.body1, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryTextButton(
                text = if (allSelected) "取消全选" else "全选",
                onClick = {
                    haptic()
                    val packages = filtered.map { it.packageName }.toSet()
                    draft = if (allSelected) draft - packages else draft + packages
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(64.dp))
        }
    }
}

@Composable
private fun SwitchPreferenceRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = title, style = MiuixTheme.textStyles.body1, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun AppIcon(drawable: Drawable, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Image(
        bitmap = rememberAppIcon(drawable),
        contentDescription = null,
        modifier = Modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}
