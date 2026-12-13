/**
 * 通用 UI 组件：应用选择器、文本操作项、胶囊按钮与振动辅助。
 */
package com.luxxcas.notilab.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 全局排版度量：以 Miuix 规范为基准，保留少量统一自主设计。
 * - 卡片距屏幕左右 12.dp；
 * - 小标题文字与卡片内文字同为 28.dp（12 + 16）；
 * - 小标题遵循 Miuix SmallTitle 字号与颜色；仅采用自主设计：下方留白 8.dp，让标题相对靠近下方功能区；
 * - 功能区之间通过标题上方 20.dp 留白实现（等价于 Miuix SmallTitle 8.dp + 卡片底部 12.dp）；
 * - 独立卡片列表内部保持 12.dp 间距。
 */
object AppLayout {
    val ScreenHorizontal = 12.dp
    val SectionTitleInset = 16.dp
    val SectionTitleTop = 20.dp
    val SectionTitleBottom = 8.dp
    val CardSpacing = 12.dp
    /** 长列表底部呼吸区；统一各页，避免不同页签滚动到底的留白不一致。 */
    val ListBottom = 64.dp
    val NavigationBarHorizontal = 24.dp
    val TabRowHorizontal = 16.dp
    val DialogMaxWidth = 1000.dp
    val DialogOutsideMargin = DpSize(ScreenHorizontal, 0.dp)
    /** 自主设计：浮层底部留白按内容类型区分，未沿用统一的 64.dp，防止键盘弹出时顶栏被挤出屏幕。 */
    val SheetBottomSpacer = 16.dp
    /** 自主设计：带轮盘的输入浮层额外抬高输入框，避免贴底。 */
    val WheelSheetBottomSpacer = 48.dp
}

/** 创建 Miuix 状态版输入框状态，并把文本变更同步回现有草稿变量。 */
@Composable
fun rememberMiuixTextFieldState(
    key: Any?,
    initial: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = remember(key) { TextFieldState(initial) }
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { currentOnValueChange.value(it) }
    }
    return state
}

/** 顶栏标题默认 26.dp，按 Miuix 默认值动态补足到卡片文字位置，升级后自动跟随。 */
@Composable
fun topBarTitleInsetAdjustment() =
    (AppLayout.ScreenHorizontal + AppLayout.SectionTitleInset - TopAppBarDefaults.TitlePadding).coerceAtLeast(0.dp)

@Composable
fun PrimaryTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColorsPrimary(),
    )
}

/** 统一功能区小标题：字号与颜色遵循 Miuix SmallTitle，位置相对靠近下方卡片并与卡片内容左对齐。 */
@Composable
fun SectionTitle(text: String) {
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(
            start = AppLayout.SectionTitleInset,
            top = AppLayout.SectionTitleTop,
            end = AppLayout.SectionTitleInset,
            bottom = AppLayout.SectionTitleBottom,
        ),
    )
}

@Composable
fun MiuixGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionTitle(title)
    Card(
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

/** 解析可读应用名；当包信息不可见时回退到启动器标签。 */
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

/** 将启动器图标栅格化一次，使应用选择器显示真实高清图标。 */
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

/**
 * 自主设计（未直接采用 Miuix NumberPicker）：在 Miuix NumberPicker 的视觉与交互结构上增加逐格触觉反馈，
 * 并限制快速滑动时的视觉偏移；颜色、字号仍来自 NumberPickerDefaults / MiuixTheme。
 */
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
/** 普通输入框：沿用 Miuix 背景与形状，统一占位标签为灰色提示。 */
fun appTextFieldColors() = TextFieldDefaults.textFieldColors(
    labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
)

/**
 * 自主设计（未采用 Miuix 默认 secondaryContainer）：玻璃浮层内输入框改用 surfaceContainerHighest。
 * 原因：用户反馈默认底色与玻璃浮层背景几乎一致，边界难以辨认；调用处再补 1.dp outline 描边。
 */
@Composable
fun appSheetTextFieldColors() = TextFieldDefaults.textFieldColors(
    backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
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
        progressiveBlur = true,
        title = title,
        startAction = { GlassIconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = { GlassIconButton(onClick = { haptic(); onConfirm(draft) }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Spacer(Modifier.height(24.dp))
            InputField(
                query = search,
                onQueryChange = { search = it },
                onSearch = {},
                expanded = false,
                onExpandedChange = {},
                label = "搜索应用",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            GlassCard {
                SwitchPreference(
                    title = "显示系统应用",
                    checked = showSystem,
                    onCheckedChange = { showSystem = it; haptic() },
                )
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(0.6f).heightIn(max = 420.dp),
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
            Spacer(Modifier.height(AppLayout.SheetBottomSpacer))
        }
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
