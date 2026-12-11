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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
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
@Composable
fun MiuixGroup(
    title: String,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    SmallTitle(
        text = title,
        insideMargin = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
    )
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

/**
 * 拨轮滑动时的独立振动：不依赖 NumberPicker 内部状态，
 * 所以滚到 1 / 30 这种边界后继续回拉也仍然有反馈。
 */
@Composable
fun Modifier.wheelDragHaptics(enabled: Boolean): Modifier {
    val feedback = LocalHapticFeedback.current
    return pointerInput(enabled) {
        var travelled = 0f
        detectDragGestures(
            onDragStart = { travelled = 0f },
            onDragEnd = { travelled = 0f },
            onDragCancel = { travelled = 0f },
        ) { _, drag ->
            if (!enabled) return@detectDragGestures
            travelled += kotlin.math.abs(drag.y)
            if (travelled >= 18f) {
                feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                travelled = 0f
            }
        }
    }
}

/**
 * 带稳定振动的拨轮：振动绑定“数值变化”，不依赖拖拽手势或组件内部边界状态，
 * 因此快速滚动到中间档位也不会因为手势被拦截而丢失反馈。
 */
@Composable
fun NumberPickerWithHaptics(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    label: (Int) -> String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    visibleItemCount: Int = 3,
) {
    val feedback = LocalHapticFeedback.current
    var previousValue by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value != previousValue) {
            if (enabled) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            previousValue = value
        }
    }
    NumberPicker(
        value = value,
        onValueChange = onValueChange,
        range = range,
        label = label,
        visibleItemCount = visibleItemCount,
        modifier = modifier,
    )
}

@Composable
fun rememberWheelHaptics(enabled: Boolean): () -> Unit {
    val feedback = LocalHapticFeedback.current
    return {
        if (enabled) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

@Composable
fun rememberActionHaptics(enabled: Boolean): () -> Unit {
    val feedback = LocalHapticFeedback.current
    return {
        if (enabled) feedback.performHapticFeedback(HapticFeedbackType.Confirm)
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
    val searchState = rememberTextFieldState()
    val search by remember { derivedStateOf { searchState.text.toString() } }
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
        title = title,
        startAction = { GlassIconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = { GlassIconButton(onClick = { haptic(); onConfirm(draft) }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 16.dp)) {
            GlassTextField(
                state = searchState,
                label = "搜索应用",
                useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { GlassSymbol(MiuixIcons.Symbol.Search, "搜索", modifier = Modifier.size(20.dp)) },
            )
            Spacer(Modifier.height(12.dp))
            GlassCard {
                SwitchPreferenceRow("显示系统应用", showSystem) { showSystem = it; haptic() }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(items = filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (app.packageName in draft) ToggleableState.On else ToggleableState.Off,
                                onClick = { haptic(); draft = if (app.packageName in draft) draft - app.packageName else draft + app.packageName },
                            )
                            AppIcon(app.icon)
                            Text(text = app.label, style = MiuixTheme.textStyles.body2, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(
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
