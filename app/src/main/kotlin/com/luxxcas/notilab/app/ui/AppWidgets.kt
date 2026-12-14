/**
 * 通用 UI 组件：应用选择器、文本操作项、胶囊按钮与振动辅助。
 */
package com.luxxcas.notilab.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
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
    /** 全局基础间距：统一各页面重复使用的 dp，降低维护成本。 */
    val SpacingTiny = 4.dp
    val SpacingSmall = 8.dp
    val SpacingMedium = 12.dp
    val SpacingLarge = 16.dp
    val SpacingXLarge = 20.dp
    val SpacingXXLarge = 24.dp

    val ScreenHorizontal = SpacingMedium
    val SectionTitleInset = SpacingLarge
    val SectionTitleTop = SpacingXLarge
    val SectionTitleBottom = SpacingSmall
    val CardSpacing = SpacingMedium
    /** 小标题水平边距沿用 Miuix SmallTitle 默认 28.dp；垂直间距为自主设计。 */
    val SmallTitleHorizontal = 28.dp
    /** 长列表底部呼吸区；统一各页，避免不同页签滚动到底的留白不一致。 */
    val ListBottom = 64.dp
    val NavigationBarHorizontal = SpacingXXLarge
    val DialogMaxWidth = 1000.dp
    val DialogOutsideMargin = DpSize(ScreenHorizontal, 0.dp)
    val SheetListMaxHeight = 420.dp
    /**
     * 自主设计：所有底部浮层统一保留 64.dp 底部留白。
     * 用户实机核实：过小的留白会让底部按钮几乎贴住屏幕底部；统一 64.dp 后留白正常。
     * 轮盘浮层同时通过 3 行轮盘控制总高度，避免输入法弹出时顶栏被挤出屏幕。
     */
    val SheetBottomSpacer = 64.dp
    /** 自主设计：空心细圆待选指示器，替代 Miuix 默认 26.dp 实心复选框。 */
    val SelectionIndicatorSize = 20.dp
    val SelectionStroke = 1.5.dp
    /** 记录列表局部尺寸：集中管理，避免各页面散落硬编码。 */
    val LogIconSize = 42.dp
    val LogTitleHeight = 18.dp
    val LogBodySpacing = 6.dp
    val AggregateTitleBottom = 2.dp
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

/**
 * Miuix 标准搜索框：SearchBar 负责胶囊外壳与边距，InputField 负责输入。
 * 当前业务结果直接在本页列表中展示，因此搜索栏保持折叠态，不额外展开结果面板。
 */
@Composable
fun AppSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = SearchBarDefaults.InsideMargin,
) {
    SearchBar(
        inputField = {
            InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = {},
                expanded = false,
                onExpandedChange = {},
                label = label,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        onExpandedChange = {},
        expanded = false,
        modifier = modifier,
        insideMargin = insideMargin,
        content = {},
    )
}

/** 自主设计：空心灰色细圆；选中态用 Miuix primary 填充并显示对勾。 */
@Composable
fun SelectionIndicator(checked: Boolean) {
    val color = if (checked) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondary
    Box(
        modifier = Modifier
            .size(AppLayout.SelectionIndicatorSize)
            .border(AppLayout.SelectionStroke, color, CircleShape)
            .clip(CircleShape)
            .background(if (checked) color else androidx.compose.ui.graphics.Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Medium),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(12.dp),
            )
        }
    }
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

/**
 * 统一功能区小标题：
 * - 水平边距 28.dp 沿用 Miuix SmallTitle 默认值，与卡片内文字对齐；
 * - 垂直方向为自主设计：top 20.dp 拉开功能区间距，bottom 8.dp 保持靠近下方功能区。
 * 该间距调整对所有页面统一生效，不需要各页面单独设置。
 */
@Composable
fun SectionTitle(text: String) {
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(
            start = AppLayout.SmallTitleHorizontal,
            top = AppLayout.SectionTitleTop,
            end = AppLayout.SmallTitleHorizontal,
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal),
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
    // 用户实机核实：Miuix 原生 NumberPicker 在连续滑动中会丢失逐格触感反馈；恢复项目自研的逐格触感轮盘。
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

/** 自主设计：隐私说明拆成短段并使用编号列，编号与正文左右对齐，长中文按均衡断行。 */
@Composable
fun PrivacySummaryContent() {
    val intro = listOf(
        "NotiLab 只在本机读取通知，并按你设定的规则改写或转发。",
        "规则、记录和平台配置都保存在本机，",
        "不会自动上传。",
    )
    val items = listOf(
        "通知使用权可在系统设置中随时关闭。",
        "导出的平台配置包含平台凭证，请勿分享给陌生人，以免泄露。",
        "可以关闭本应用的联网权限，继续使用本地功能，但关闭后将无法使用转发功能。",
    )
    val bodyStyle = MiuixTheme.textStyles.body2
    Column(verticalArrangement = Arrangement.spacedBy(AppLayout.SpacingSmall)) {
        intro.forEach { text -> Text(text = text, style = bodyStyle) }
        items.forEachIndexed { index, text ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "${index + 1}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.width(AppLayout.SpacingXLarge),
                )
                Text(
                    text = text,
                    style = bodyStyle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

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
    progressiveBlur: Boolean = true,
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
        progressiveBlur = progressiveBlur,
        title = title,
        startAction = { GlassIconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = { GlassIconButton(onClick = { haptic(); onConfirm(draft) }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Spacer(Modifier.height(AppLayout.SpacingXXLarge))
            // GlassBottomSheet 已自带 12.dp 水平内边距，清零 SearchBar 自身边距以与卡片同宽。
            AppSearchBar(
                query = search,
                onQueryChange = { search = it },
                label = "搜索应用",
                insideMargin = DpSize(0.dp, 0.dp),
            )
            Spacer(Modifier.height(AppLayout.SpacingMedium))
            GlassCard {
                SwitchPreference(
                    title = "显示系统应用",
                    checked = showSystem,
                    onCheckedChange = { showSystem = it; haptic() },
                )
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(0.6f).heightIn(max = AppLayout.SheetListMaxHeight),
                    contentPadding = PaddingValues(bottom = AppLayout.SpacingSmall),
                ) {
                    items(items = filtered, key = { it.packageName }) { app ->
                        BasicComponent(
                            title = app.label,
                            onClick = {
                                haptic()
                                draft = if (app.packageName in draft) draft - app.packageName else draft + app.packageName
                            },
                            startAction = { AppIcon(app.icon) },
                            endActions = { SelectionIndicator(app.packageName in draft) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(AppLayout.SpacingXLarge))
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
