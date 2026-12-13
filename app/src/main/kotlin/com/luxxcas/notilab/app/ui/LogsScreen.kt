/**
 * 通知记录页：页内只保留搜索与列表，筛选统一收进玻璃抽屉。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.Rule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun LogsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    listState: LazyListState,
    backdrop: LayerBackdrop,
    showFilter: Boolean,
    onShowFilterChange: (Boolean) -> Unit,
    managing: Boolean = false,
    onManagingChange: (Boolean) -> Unit = {},
    onManageActions: (ManageActions?) -> Unit = {},
) {
    val logs by state.logs.collectAsState()
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val context = LocalContext.current
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        state.refreshLogs()
        state.pruneLogs(settings.logRetentionDays)
    }

    val packages = remember(logs) { logs.map { it.packageName }.distinct().sorted() }
    val appLabels = remember(packages) { packages.associateWith { appLabel(context, it) } }
    val appIcons = remember(packages) {
        packages.associateWith { pkg ->
            runCatching { context.packageManager.getApplicationInfo(pkg, 0).loadIcon(context.packageManager) }.getOrNull()
        }
    }

    var allApps by remember { mutableStateOf<List<AppChoice>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (allApps.isEmpty()) allApps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }

    var showAppFilter by remember { mutableStateOf(false) }
    var showRuleFilter by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedApps by remember { mutableStateOf(setOf<String>()) }
    var selectedRules by remember { mutableStateOf(setOf<String>()) }
    var dateTouched by remember { mutableStateOf(false) }
    var dateSelected by remember { mutableStateOf(false) }
    var aggregated by remember { mutableStateOf(false) }
    var expandedPackages by remember { mutableStateOf(setOf<String>()) }
    var selectionResetKey by remember { mutableIntStateOf(0) }

    val oldest = remember(logs) {
        logs.filter { it.stage == "通知" }.minOfOrNull { it.at } ?: System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    }
    val window = remember { logDateWindow() }
    val defaultStartMs = remember(window, oldest) {
        maxOf(oldest, dateMillis(window.minYear, window.minMonth, window.minDay, startOfDay = true))
    }
    var startMs by remember { mutableLongStateOf(defaultStartMs) }
    var endMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var startYear by remember { mutableIntStateOf(window.minYear) }
    var startMonth by remember { mutableIntStateOf(window.minMonth) }
    var startDay by remember { mutableIntStateOf(window.minDay) }
    var endYear by remember { mutableIntStateOf(window.maxYear) }
    var endMonth by remember { mutableIntStateOf(window.maxMonth) }
    var endDay by remember { mutableIntStateOf(window.maxDay) }

    LaunchedEffect(defaultStartMs) {
        if (!dateTouched) {
            startMs = defaultStartMs
            endMs = System.currentTimeMillis()
            val calendar = Calendar.getInstance().apply { timeInMillis = startMs }
            startYear = calendar.get(Calendar.YEAR)
            startMonth = calendar.get(Calendar.MONTH) + 1
            startDay = calendar.get(Calendar.DAY_OF_MONTH)
        }
    }

    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var expandedIds by remember { mutableStateOf(setOf<String>()) }

    val visible = logs.filter { entry ->
        val appName = appLabels[entry.packageName].orEmpty()
        val textHit = query.isBlank() || listOf(appName, entry.packageName, entry.title.orEmpty(), entry.text.orEmpty())
            .any { it.contains(query, true) }
        val appHit = selectedApps.isEmpty() || entry.packageName in selectedApps
        val ruleHit = selectedRules.isEmpty() || entry.ruleId in selectedRules
        val timeHit = entry.at >= startMs && entry.at <= endMs
        entry.stage == "通知" && textHit && appHit && ruleHit && timeHit
    }

    data class LogView(val entry: LogEntry, val count: Int, val expandedHeader: Boolean = false)

    data class AppGroup(val packageName: String, val items: List<LogEntry>)

    val views = if (aggregated) {
        // 先按应用分组排序，再把展开应用的条目整体展开，避免同数字的其他应用插到列表中间。
        visible.groupBy { it.packageName }
            .map { (packageName, items) -> AppGroup(packageName, items.sortedByDescending { it.at }) }
            .sortedWith(compareByDescending<AppGroup> { it.items.size }.thenByDescending { it.items.first().at })
            .flatMap { group ->
                if (group.packageName in expandedPackages) {
                    group.items.mapIndexed { index, item -> LogView(item, group.items.size, index == 0) }
                } else {
                    listOf(LogView(group.items.first(), group.items.size))
                }
            }
    } else {
        visible.sortedByDescending { it.at }.map { LogView(it, 1) }
    }

    fun resetFilters() {
        query = ""
        selectedApps = emptySet()
        selectedRules = emptySet()
        startMs = defaultStartMs
        endMs = System.currentTimeMillis()
        dateTouched = false
        dateSelected = false
        haptic()
    }

    val appSummary = if (selectedApps.isEmpty()) "全部应用" else "已选 ${selectedApps.size} 个应用"

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .glassAmbient(backdrop)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { selectionResetKey++ })
            },
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + AppLayout.ListBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(AppLayout.CardSpacing),
    ) {
        item {
            InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = {},
                expanded = false,
                onExpandedChange = {},
                label = "搜索应用或通知内容",
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal),
            )
        }
        if (visible.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal)) {
                    Text(
                        text = "没有符合条件的通知",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        items(items = views, key = { "${it.entry.packageName}-${it.entry.id}" }) { view ->
            val entry = view.entry
            if (view.expandedHeader) {
                Text(
                    text = appLabels[entry.packageName].orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 2.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (managing) {
                    Checkbox(
                        state = if (entry.id in selectedIds) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
                        onClick = {
                            haptic()
                            selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
                        },
                    )
                }
                val expanded = entry.id in expandedIds
                val grouped = aggregated && view.count > 1 && entry.packageName !in expandedPackages
                var bodyOverflows by remember(entry.id) { mutableStateOf(false) }
                fun toggleExpand() {
                    haptic()
                    if (grouped) {
                        expandedPackages = expandedPackages + entry.packageName
                    } else if (bodyOverflows || expanded) {
                        expandedIds = if (expanded) expandedIds - entry.id else expandedIds + entry.id
                    }
                }
                // 自主设计：长按文本选择时抑制 Miuix 默认 TextHandleMove 反馈，避免连续振动；不改动主题级触感。
                var suppressSelectionHapticsUntil by remember(entry.id) { mutableLongStateOf(0L) }
                val baseFeedback = LocalHapticFeedback.current
                val selectionFeedback = remember(entry.id, baseFeedback) {
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                            if (hapticFeedbackType == HapticFeedbackType.TextHandleMove &&
                                System.currentTimeMillis() < suppressSelectionHapticsUntil
                            ) return
                            baseFeedback.performHapticFeedback(hapticFeedbackType)
                        }
                    }
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .animateContentSize(),
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier.matchParentSize().pointerInput(selectionResetKey) {
                                detectTapGestures(onTap = { selectionResetKey++; toggleExpand() })
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.Top,
                        ) {
                        appIcons[entry.packageName]?.let { icon ->
                            Box(modifier = Modifier
                                .size(42.dp)
                                .align(androidx.compose.ui.Alignment.CenterVertically)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    haptic()
                                    if (!aggregated) {
                                        aggregated = true
                                        expandedPackages = emptySet()
                                    } else if (expandedPackages.isEmpty()) {
                                        // 全聚合且无单独展开：任意图标都解除全体聚合。
                                        aggregated = false
                                    } else {
                                        // 已有应用单独展开：任意图标强制回到全体数字聚合。
                                        expandedPackages = emptySet()
                                    }
                                }) {
                                AppIcon(icon, 42.dp)
                                if (grouped) {
                                    Badge(
                                        modifier = Modifier
                                            .align(androidx.compose.ui.Alignment.TopEnd)
                                            .offset(x = 4.dp, y = (-4).dp),
                                        containerColor = MiuixTheme.colorScheme.primary,
                                        contentColor = MiuixTheme.colorScheme.onPrimary,
                                    ) { Text(text = view.count.toString()) }
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                                Text(
                                    text = if (grouped) {
                                        appLabels[entry.packageName].orEmpty()
                                    } else {
                                        entry.title.orEmpty().ifBlank { appLabels[entry.packageName].orEmpty() }
                                    },
                                    style = MiuixTheme.textStyles.body1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).height(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatter.format(entry.at),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            val body = if (grouped) {
                                entry.text.orEmpty().ifBlank { entry.title.orEmpty() }
                            } else {
                                entry.text.orEmpty()
                            }
                            key(selectionResetKey) {
                                CompositionLocalProvider(LocalHapticFeedback provides selectionFeedback) {
                                    SelectionContainer {
                                        Text(
                                            text = body.ifBlank { "无正文" },
                                            style = MiuixTheme.textStyles.body2,
                                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                                            overflow = TextOverflow.Ellipsis,
                                            onTextLayout = { result ->
                                                bodyOverflows = result.lineCount > 2 ||
                                                    (result.lineCount == 2 && result.getLineEnd(1, true) < body.length)
                                            },
                                            modifier = Modifier
                                                .pointerInput(entry.id, expanded) {
                                                    detectTapGestures(
                                                        onTap = { toggleExpand() },
                                                        onLongPress = {
                                                            baseFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                            suppressSelectionHapticsUntil = System.currentTimeMillis() + 400L
                                                        },
                                                    )
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    GlassBottomSheet(
        show = showFilter,
        onDismissRequest = { onShowFilterChange(false) },
        backdrop = backdrop,
        progressiveBlur = true,
        title = "筛选记录",
        startAction = { GlassIconButton(onClick = { haptic(); onShowFilterChange(false) }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = { GlassIconButton(onClick = { haptic(); onShowFilterChange(false) }) { GlassSymbol(MiuixIcons.Symbol.Ok, "完成") } },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            GlassCard {
                ArrowPreference(
                    title = "按应用",
                    summary = appSummary,
                    onClick = { haptic(); showAppFilter = true },
                )
                ArrowPreference(
                    title = "命中规则",
                    summary = if (selectedRules.isEmpty()) "全部规则" else "已选 ${selectedRules.size} 条",
                    onClick = { haptic(); showRuleFilter = true },
                )
                ArrowPreference(
                    title = "日期范围",
                    summary = if (dateSelected) "已指定" else "全部记录",
                    onClick = { haptic(); showDatePicker = true },
                )
            }
            Spacer(Modifier.height(12.dp))
            GlassCard {
                SwitchPreference(
                    title = "按应用聚合",
                    summary = "点击应用图标可聚合应用通知",
                    checked = aggregated,
                    onCheckedChange = { haptic(); aggregated = it },
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { haptic(); resetFilters() },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "重置筛选", style = MiuixTheme.textStyles.button)
            }
            Spacer(Modifier.height(AppLayout.SheetBottomSpacer))
        }
    }

    AppPickerSheet(
        show = showAppFilter,
        backdrop = backdrop,
        title = "按应用筛选",
        selected = selectedApps,
        apps = allApps,
        haptic = haptic,
        onConfirm = { picked -> selectedApps = picked; showAppFilter = false },
        onDismiss = { showAppFilter = false },
        progressiveBlur = false,
    )

    RulePickerSheet(
        show = showRuleFilter,
        backdrop = backdrop,
        rules = rules,
        selected = selectedRules,
        haptic = haptic,
        onToggle = { id -> selectedRules = if (id in selectedRules) selectedRules - id else selectedRules + id },
        onSelectAll = { ids, select -> selectedRules = if (select) ids else emptySet() },
        onDismiss = { showRuleFilter = false },
    )

    DateRangeSheet(
        show = showDatePicker,
        backdrop = backdrop,
        startYear = startYear,
        startMonth = startMonth,
        startDay = startDay,
        endYear = endYear,
        endMonth = endMonth,
        endDay = endDay,
        onStartYear = { startYear = it },
        onStartMonth = { startMonth = it },
        onStartDay = { startDay = it },
        onEndYear = { endYear = it },
        onEndMonth = { endMonth = it },
        onEndDay = { endDay = it },
        haptic = haptic,
        hapticsEnabled = settings.hapticEnabled,
        window = window,
        onConfirm = { from, to ->
            startMs = from; endMs = to; dateTouched = true; dateSelected = true; showDatePicker = false
        },
        onDismiss = { showDatePicker = false },
    )

    LaunchedEffect(managing, visible, selectedIds) {
        val allSelected = visible.isNotEmpty() && selectedIds == visible.map { it.id }.toSet()
        onManageActions(
            if (managing) {
                ManageActions(
                    onSelectAll = { selectedIds = if (allSelected) emptySet() else visible.map { it.id }.toSet() },
                    onDelete = {
                        state.deleteLogs(selectedIds)
                        selectedIds = emptySet()
                        onManagingChange(false)
                    },
                    onCancel = { selectedIds = emptySet(); onManagingChange(false) },
                )
            } else {
                null
            },
        )
    }
}

@Composable
private fun RulePickerSheet(
    show: Boolean,
    backdrop: LayerBackdrop,
    rules: List<Rule>,
    selected: Set<String>,
    haptic: () -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: (Set<String>, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(show, selected) { mutableStateOf(selected) }
    val allSelected = rules.isNotEmpty() && draft == rules.map { it.id }.toSet()
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        progressiveBlur = false,
        title = "命中规则",
        startAction = { GlassIconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = {
            GlassIconButton(onClick = { haptic(); onSelectAll(draft, true); onDismiss() }) {
                GlassSymbol(MiuixIcons.Symbol.Ok, "确定")
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            GlassCard {
                LazyColumn(Modifier.fillMaxHeight(0.6f).heightIn(max = 420.dp)) {
                    items(rules, key = { it.id }) { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (rule.id in draft) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
                                onClick = { haptic(); draft = if (rule.id in draft) draft - rule.id else draft + rule.id },
                            )
                            Text(text = rule.name, style = MiuixTheme.textStyles.body1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryTextButton(
                text = if (allSelected) "取消全选" else "全选",
                onClick = {
                    haptic()
                    val ids = rules.map { it.id }.toSet()
                    draft = if (allSelected) emptySet() else ids
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(AppLayout.SheetBottomSpacer))
        }
    }
}

@Composable
private fun DateRangeSheet(
    show: Boolean,
    backdrop: LayerBackdrop,
    startYear: Int, startMonth: Int, startDay: Int,
    endYear: Int, endMonth: Int, endDay: Int,
    onStartYear: (Int) -> Unit, onStartMonth: (Int) -> Unit, onStartDay: (Int) -> Unit,
    onEndYear: (Int) -> Unit, onEndMonth: (Int) -> Unit, onEndDay: (Int) -> Unit,
    haptic: () -> Unit,
    hapticsEnabled: Boolean,
    window: LogDateWindow,
    onConfirm: (Long, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    fun applyStartYear(year: Int) {
        onStartYear(year)
        val month = startMonth.coerceIn(monthRange(year, window))
        if (month != startMonth) onStartMonth(month)
        val day = startDay.coerceIn(dayRange(year, month, window))
        if (day != startDay) onStartDay(day)
    }
    fun applyStartMonth(month: Int) {
        onStartMonth(month)
        val day = startDay.coerceIn(dayRange(startYear, month, window))
        if (day != startDay) onStartDay(day)
    }
    fun applyStartDay(day: Int) = onStartDay(day.coerceIn(dayRange(startYear, startMonth, window)))

    fun applyEndYear(year: Int) {
        onEndYear(year)
        val month = endMonth.coerceIn(monthRange(year, window))
        if (month != endMonth) onEndMonth(month)
        val day = endDay.coerceIn(dayRange(year, month, window))
        if (day != endDay) onEndDay(day)
    }
    fun applyEndMonth(month: Int) {
        onEndMonth(month)
        val day = endDay.coerceIn(dayRange(endYear, month, window))
        if (day != endDay) onEndDay(day)
    }
    fun applyEndDay(day: Int) = onEndDay(day.coerceIn(dayRange(endYear, endMonth, window)))

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        progressiveBlur = false,
        title = "日期范围",
        startAction = { GlassIconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = {
            GlassIconButton(onClick = {
                haptic()
                val to = dateMillis(endYear, endMonth, endDay, startOfDay = false)
                val from = dateMillis(startYear, startMonth, startDay, startOfDay = true).coerceAtMost(to)
                onConfirm(from, to)
            }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            SectionTitle("开始")
            DatePickers(
                year = startYear, onYear = ::applyStartYear,
                month = startMonth, onMonth = ::applyStartMonth,
                day = startDay, onDay = ::applyStartDay,
                yearRange = window.minYear..window.maxYear,
                monthRange = monthRange(startYear, window),
                dayRange = dayRange(startYear, startMonth, window),
                hapticsEnabled = hapticsEnabled,
            )
            SectionTitle("结束")
            DatePickers(
                year = endYear, onYear = ::applyEndYear,
                month = endMonth, onMonth = ::applyEndMonth,
                day = endDay, onDay = ::applyEndDay,
                yearRange = window.minYear..window.maxYear,
                monthRange = monthRange(endYear, window),
                dayRange = dayRange(endYear, endMonth, window),
                hapticsEnabled = hapticsEnabled,
            )
            Spacer(Modifier.height(AppLayout.SheetBottomSpacer))
        }
    }
}

@Composable
private fun DatePickers(
    year: Int, onYear: (Int) -> Unit,
    month: Int, onMonth: (Int) -> Unit,
    day: Int, onDay: (Int) -> Unit,
    yearRange: IntRange,
    monthRange: IntRange,
    dayRange: IntRange,
    hapticsEnabled: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        NumberPickerWithHaptics(value = year, onValueChange = onYear, range = yearRange, label = { "$it" }, enabled = hapticsEnabled, visibleItemCount = 3, modifier = Modifier.weight(1f))
        NumberPickerWithHaptics(value = month, onValueChange = onMonth, range = monthRange, label = { "$it" }, enabled = hapticsEnabled, visibleItemCount = 3, modifier = Modifier.weight(1f))
        NumberPickerWithHaptics(value = day, onValueChange = onDay, range = dayRange, label = { "$it" }, enabled = hapticsEnabled, visibleItemCount = 3, modifier = Modifier.weight(1f))
    }
}

private data class LogDateWindow(
    val minYear: Int, val minMonth: Int, val minDay: Int,
    val maxYear: Int, val maxMonth: Int, val maxDay: Int,
)

private fun logDateWindow(): LogDateWindow {
    val now = Calendar.getInstance()
    val min = Calendar.getInstance().apply {
        timeInMillis = now.timeInMillis
        add(Calendar.DAY_OF_YEAR, -365)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return LogDateWindow(
        minYear = min.get(Calendar.YEAR),
        minMonth = min.get(Calendar.MONTH) + 1,
        minDay = min.get(Calendar.DAY_OF_MONTH),
        maxYear = now.get(Calendar.YEAR),
        maxMonth = now.get(Calendar.MONTH) + 1,
        maxDay = now.get(Calendar.DAY_OF_MONTH),
    )
}

private fun daysInMonth(year: Int, month: Int): Int =
    Calendar.getInstance().apply { set(year, month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)

private fun monthRange(year: Int, window: LogDateWindow): IntRange {
    val from = if (year == window.minYear) window.minMonth else 1
    val to = if (year == window.maxYear) window.maxMonth else 12
    return from..to
}

private fun dayRange(year: Int, month: Int, window: LogDateWindow): IntRange {
    val from = if (year == window.minYear && month == window.minMonth) window.minDay else 1
    val to = if (year == window.maxYear && month == window.maxMonth) window.maxDay else daysInMonth(year, month)
    return from..to
}

private fun dateMillis(year: Int, month: Int, day: Int, startOfDay: Boolean): Long {
    val calendar = Calendar.getInstance()
    calendar.set(year, month - 1, day.coerceIn(1, daysInMonth(year, month)), if (startOfDay) 0 else 23, if (startOfDay) 0 else 59, if (startOfDay) 0 else 59)
    calendar.set(Calendar.MILLISECOND, if (startOfDay) 0 else 999)
    return calendar.timeInMillis
}
