/**
 * 通知记录页：筛选、聚合展示、批量管理与日期范围选择。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.DpSize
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
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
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
    managing: Boolean = false,
    onManagingChange: (Boolean) -> Unit = {},
    onManageActions: (ManageActions?) -> Unit = {},
) {
    val logs by state.logs.collectAsState()
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val context = LocalContext.current
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val focusManager = LocalFocusManager.current
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val compactDate = remember { SimpleDateFormat("yy.MM.dd", Locale.getDefault()) }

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
    val ruleNames = remember(rules) { rules.associate { it.id to it.name } }

    var allApps by remember { mutableStateOf<List<AppChoice>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (allApps.isEmpty()) allApps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }

    var query by remember { mutableStateOf("") }
        var showAppFilter by remember { mutableStateOf(false) }
    var showRuleFilter by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedApps by remember { mutableStateOf(setOf<String>()) }
    var selectedRules by remember { mutableStateOf(setOf<String>()) }
    var dateTouched by remember { mutableStateOf(false) }
    var dateSelected by remember { mutableStateOf(false) }
    var aggregated by remember { mutableStateOf(false) }
    var expandedPackages by remember { mutableStateOf(setOf<String>()) }

    val oldest = remember(logs) {
        logs.filter { it.stage == "通知" }.minOfOrNull { it.at } ?: System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    }
    val today = remember { Calendar.getInstance() }
    var startMs by remember { mutableLongStateOf(oldest) }
    var endMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var startYear by remember { mutableIntStateOf(0) }
    var startMonth by remember { mutableIntStateOf(1) }
    var startDay by remember { mutableIntStateOf(1) }
    var endYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var endMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH) + 1) }
    var endDay by remember { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }

    LaunchedEffect(oldest) {
        if (!dateTouched) {
            startMs = oldest
            endMs = System.currentTimeMillis()
            val c1 = Calendar.getInstance().apply { timeInMillis = startMs }
            startYear = c1.get(Calendar.YEAR); startMonth = c1.get(Calendar.MONTH) + 1; startDay = c1.get(Calendar.DAY_OF_MONTH)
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

    data class LogView(val entry: LogEntry, val count: Int, val showGroupHeader: Boolean = false)

    val views = if (aggregated) {
        visible.groupBy { it.packageName }
            .flatMap { (_, items) ->
                if (items.first().packageName in expandedPackages) {
                    items.mapIndexed { index, entry -> LogView(entry, items.size, index == 0) }
                } else {
                    listOf(LogView(items.first(), items.size))
                }
            }
            .sortedWith(compareByDescending<LogView> { it.count }.thenByDescending { it.entry.at })
    } else {
        visible.map { LogView(it, 1) }
    }

    fun resetFilters() {
        query = ""
        selectedApps = emptySet()
        selectedRules = emptySet()
        startMs = oldest
        endMs = System.currentTimeMillis()
        dateTouched = false
        dateSelected = false
        haptic()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "搜索应用或通知内容",
                        cornerRadius = 100.dp,
                        insideMargin = DpSize(16.dp, 12.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            backgroundColor = MiuixTheme.colorScheme.surface,
                            labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CapsuleAction(
                            text = "应用",
                            active = selectedApps.isNotEmpty(),
                            onClick = { haptic(); showAppFilter = true },
                            modifier = Modifier.weight(1f),
                        )
                        CapsuleAction(
                            text = "规则",
                            active = selectedRules.isNotEmpty(),
                            onClick = { haptic(); showRuleFilter = true },
                            modifier = Modifier.weight(1f),
                        )
                        CapsuleAction(
                            text = "日期",
                            active = dateSelected,
                            onClick = { haptic(); showDatePicker = true },
                            modifier = Modifier.weight(1f),
                        )
                        CapsuleAction(
                            text = "重置",
                            onClick = { resetFilters() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    MiuixGroup("显示方式") {
                        SwitchPreference(
                            title = "按应用聚合",
                            summary = "把同一应用的连续通知收拢展示，角标显示条数",
                            checked = aggregated,
                            onCheckedChange = { haptic(); aggregated = it },
                        )
                    }
                }
        }

        if (visible.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Text(
                        text = "没有符合条件的通知记录",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        items(items = views, key = { "${it.entry.packageName}-${it.entry.id}" }) { view ->
            val entry = view.entry
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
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
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .animateContentSize(),
                    insideMargin = PaddingValues(16.dp),
                    onClick = {
                        haptic()
                        if (aggregated && view.count > 1 && entry.packageName !in expandedPackages) {
                            expandedPackages = expandedPackages + entry.packageName
                        } else {
                            expandedIds = if (expanded) expandedIds - entry.id else expandedIds + entry.id
                        }
                    },
                    showIndication = false,
                ) {
                    if (view.showGroupHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = appLabels[entry.packageName].orEmpty(),
                                style = MiuixTheme.textStyles.body2,
                            )
                            PlainTextAction(
                                text = "收起",
                                onClick = { haptic(); expandedPackages = expandedPackages - entry.packageName },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        appIcons[entry.packageName]?.let { icon ->
                            Box {
                                AppIcon(icon, 40.dp)
                                if (view.count > 1 && entry.packageName !in expandedPackages) {
                                    Badge(
                                        modifier = Modifier
                                            .offset(x = 4.dp, y = (-4).dp)
                                            .align(Alignment.TopEnd),
                                        containerColor = MiuixTheme.colorScheme.primary,
                                        contentColor = Color.White,
                                    ) {
                                        Text(text = view.count.toString())
                                    }
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = entry.title.orEmpty().ifBlank { appLabels[entry.packageName].orEmpty() },
                                    style = MiuixTheme.textStyles.headline1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatter.format(entry.at),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            val body = entry.text
                            if (!body.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                SelectionContainer {
                                    Text(
                                        text = body,
                                        style = MiuixTheme.textStyles.body2,
                                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppPickerSheet(
        show = showAppFilter,
        title = "按应用筛选",
        selected = selectedApps,
        apps = allApps,
        haptic = haptic,
        onConfirm = { picked ->
            selectedApps = picked
            showAppFilter = false
        },
        onDismiss = { showAppFilter = false },
    )

    RulePickerSheet(
        show = showRuleFilter,
        rules = rules,
        selected = selectedRules,
        haptic = haptic,
        onToggle = { id -> selectedRules = if (id in selectedRules) selectedRules - id else selectedRules + id },
        onSelectAll = { ids, select -> selectedRules = if (select) ids else emptySet() },
        onDismiss = { showRuleFilter = false },
    )

    DateRangeSheet(
        show = showDatePicker,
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
                    onSelectAll = {
                        selectedIds = if (allSelected) emptySet() else visible.map { it.id }.toSet()
                    },
                    onDelete = {
                        state.deleteLogs(selectedIds)
                        selectedIds = emptySet()
                        onManagingChange(false)
                    },
                    onCancel = {
                        selectedIds = emptySet()
                        onManagingChange(false)
                    },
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
    rules: List<Rule>,
    selected: Set<String>,
    haptic: () -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: (Set<String>, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(show, selected) { mutableStateOf(selected) }
    val allSelected = rules.isNotEmpty() && draft == rules.map { it.id }.toSet()
    OverlayBottomSheet(
        show = show,
        title = "按规则筛选",
        startAction = { IconButton(onClick = { haptic(); onDismiss() }) { SheetCloseIcon() } },
        endAction = { IconButton(onClick = { haptic(); onSelectAll(draft, true); onDismiss() }) { SheetCheckIcon() } },
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(rules, key = { it.id }) { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (rule.id in draft) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
                            onClick = { haptic(); draft = if (rule.id in draft) draft - rule.id else draft + rule.id },
                        )
                        Text(text = rule.name, style = MiuixTheme.textStyles.body2)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            top.yukonga.miuix.kmp.basic.TextButton(
                text = if (allSelected) "取消全选" else "全选",
                onClick = {
                    haptic()
                    val ids = rules.map { it.id }.toSet()
                    draft = if (allSelected) emptySet() else ids
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(64.dp))
        }
    }
}

@Composable
private fun CapsuleAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false) {
    Button(
        onClick = onClick,
        modifier = modifier,
        minHeight = 40.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        colors = if (active) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.surface,
                contentColor = MiuixTheme.colorScheme.onSurface,
            )
        },
    ) {
        Text(text = text, style = MiuixTheme.textStyles.body2, maxLines = 1)
    }
}

@Composable
private fun DateRangeSheet(
    show: Boolean,
    startYear: Int, startMonth: Int, startDay: Int,
    endYear: Int, endMonth: Int, endDay: Int,
    onStartYear: (Int) -> Unit, onStartMonth: (Int) -> Unit, onStartDay: (Int) -> Unit,
    onEndYear: (Int) -> Unit, onEndMonth: (Int) -> Unit, onEndDay: (Int) -> Unit,
    haptic: () -> Unit,
    hapticsEnabled: Boolean,
    onConfirm: (Long, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayBottomSheet(
        show = show,
        title = "选择日期范围",
        startAction = { IconButton(onClick = { haptic(); onDismiss() }) { SheetCloseIcon() } },
        endAction = {
            IconButton(onClick = {
                haptic()
                onConfirm(
                    dateMillis(startYear, startMonth, startDay, true),
                    dateMillis(endYear, endMonth, endDay, false),
                )
            }) { SheetCheckIcon() }
        },
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(text = "开始", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            DatePickers(startYear, onStartYear, startMonth, onStartMonth, startDay, onStartDay, hapticsEnabled)
            Spacer(Modifier.height(12.dp))
            Text(text = "结束", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            DatePickers(endYear, onEndYear, endMonth, onEndMonth, endDay, onEndDay, hapticsEnabled)
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.height(64.dp))
        }
    }
}

@Composable
private fun DatePickers(
    year: Int, onYear: (Int) -> Unit,
    month: Int, onMonth: (Int) -> Unit,
    day: Int, onDay: (Int) -> Unit,
    hapticsEnabled: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        NumberPickerWithHaptics(value = year, onValueChange = onYear, range = 2020..2035, label = { "$it" }, enabled = hapticsEnabled, modifier = Modifier.weight(1.2f))
        NumberPickerWithHaptics(value = month, onValueChange = onMonth, range = 1..12, label = { "$it" }, enabled = hapticsEnabled, modifier = Modifier.weight(0.8f))
        NumberPickerWithHaptics(value = day, onValueChange = onDay, range = 1..31, label = { "$it" }, enabled = hapticsEnabled, modifier = Modifier.weight(0.8f))
    }
}

private fun dateMillis(year: Int, month: Int, day: Int, startOfDay: Boolean): Long {
    val calendar = Calendar.getInstance()
    calendar.set(year, month - 1, day, if (startOfDay) 0 else 23, if (startOfDay) 0 else 59, if (startOfDay) 0 else 59)
    return calendar.timeInMillis

}
