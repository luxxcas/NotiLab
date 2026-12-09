package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun LogsScreen(state: AppState, contentPadding: PaddingValues) {
    val logs by state.logs.collectAsState()
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val context = LocalContext.current
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("yyyy年M月d日", Locale.getDefault()) }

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

    var query by remember { mutableStateOf("") }
    var showMore by remember { mutableStateOf(false) }
    var showAppOptions by remember { mutableStateOf(false) }
    var showRuleOptions by remember { mutableStateOf(false) }
    var appFilter by remember { mutableStateOf<String?>(null) }
    var ruleFilter by remember { mutableStateOf<String?>(null) }
    var days by remember { mutableIntStateOf(0) }
    var matchedFilter by remember { mutableIntStateOf(0) }
    var useDateRange by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val today = remember { Calendar.getInstance() }
    var startYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var startMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH) + 1) }
    var startDay by remember { mutableIntStateOf(1) }
    var endYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var endMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH) + 1) }
    var endDay by remember { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }
    var startMs by remember { mutableLongStateOf(dateMillis(startYear, startMonth, startDay, startOfDay = true)) }
    var endMs by remember { mutableLongStateOf(dateMillis(endYear, endMonth, endDay, startOfDay = false)) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val cutoff = if (useDateRange) startMs else System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
    val endCutoff = if (useDateRange) endMs else Long.MAX_VALUE
    val visible = logs.filter { entry ->
        val appName = appLabels[entry.packageName].orEmpty()
        val textHit = query.isBlank() || listOf(appName, entry.packageName, entry.title.orEmpty(), entry.text.orEmpty())
            .any { it.contains(query, true) }
        val appHit = appFilter == null || entry.packageName == appFilter
        val ruleHit = ruleFilter == null || entry.ruleId == ruleFilter
        val timeHit = (days == 0 && !useDateRange) || (entry.at >= cutoff && entry.at <= endCutoff)
        val matchHit = matchedFilter == 0 || (matchedFilter == 1) == entry.matched
        entry.stage == "通知" && textHit && appHit && ruleHit && timeHit && matchHit
    }

    fun resetFilters() {
        appFilter = null
        ruleFilter = null
        days = 0
        matchedFilter = 0
        useDateRange = false
        query = ""
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (selectionMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "全选", onClick = { selectedIds = visible.map { it.id }.toSet() }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "删除",
                        onClick = {
                            state.deleteLogs(selectedIds)
                            selectedIds = emptySet()
                            selectionMode = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "取消",
                        onClick = { selectedIds = emptySet(); selectionMode = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "搜索应用或通知内容",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterText(
                        text = if (showMore) "收起更多筛选" else "更多筛选",
                        onClick = { showMore = !showMore },
                    )
                    if (showMore) {
                        FilterText(
                            text = "应用：${appFilter?.let { appLabels[it] } ?: "全部"}",
                            onClick = { showAppOptions = !showAppOptions },
                        )
                        if (showAppOptions) {
                            TextButton(
                                text = "全部应用",
                                onClick = { appFilter = null; showAppOptions = false },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            packages.forEach { pkg ->
                                TextButton(
                                    text = appLabels[pkg].orEmpty(),
                                    onClick = { appFilter = pkg; showAppOptions = false },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        FilterText(
                            text = "规则：${ruleFilter?.let { ruleNames[it] } ?: "全部"}",
                            onClick = { showRuleOptions = !showRuleOptions },
                        )
                        if (showRuleOptions) {
                            TextButton(
                                text = "全部规则",
                                onClick = { ruleFilter = null; showRuleOptions = false },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            rules.forEach { rule ->
                                TextButton(
                                    text = rule.name,
                                    onClick = { ruleFilter = rule.id; showRuleOptions = false },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 3, 7, 15).forEach { value ->
                                TextButton(
                                    text = "$value 天",
                                    onClick = { days = if (days == value) 0 else value; useDateRange = false },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        FilterText(
                            text = "日期：${dateFormatter.format(startMs)} - ${dateFormatter.format(endMs)}",
                            onClick = { showDatePicker = true },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("全部", "已命中", "未命中").forEachIndexed { index, label ->
                                TextButton(
                                    text = label,
                                    onClick = { matchedFilter = index },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        TextButton(text = "重置筛选", onClick = { resetFilters() })
                    }
                    TextButton(text = "管理记录", onClick = { selectionMode = true })
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Text(
                        text = "没有符合条件的通知记录。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        items(items = visible, key = { it.id }) { entry ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selectionMode) {
                    Checkbox(
                        state = if (entry.id in selectedIds) {
                            androidx.compose.ui.state.ToggleableState.On
                        } else {
                            androidx.compose.ui.state.ToggleableState.Off
                        },
                        onClick = {
                            selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
                        },
                    )
                }
                Card(modifier = Modifier.weight(1f), insideMargin = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        appIcons[entry.packageName]?.let { AppIcon(it, 40.dp) }
                        Row(modifier = Modifier.weight(1f)) {
                            SelectionContainer(modifier = Modifier.weight(1f)) {
                                Column {
                                    val title = entry.title.orEmpty().ifBlank { appLabels[entry.packageName].orEmpty() }
                                    Text(text = title, style = MiuixTheme.textStyles.headline1, maxLines = 1)
                                    val body = entry.text
                                    if (!body.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(text = body, style = MiuixTheme.textStyles.body2)
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatter.format(entry.at),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }

    OverlayBottomSheet(
        show = showDatePicker,
        title = "选择日期范围",
        onDismissRequest = { showDatePicker = false },
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(text = "开始日期", style = MiuixTheme.textStyles.body2)
            DatePickers(startYear, { startYear = it }, startMonth, { startMonth = it }, startDay, { startDay = it })
            Text(text = "结束日期", style = MiuixTheme.textStyles.body2)
            DatePickers(endYear, { endYear = it }, endMonth, { endMonth = it }, endDay, { endDay = it })
            TextButton(
                text = "确定",
                onClick = {
                    startMs = dateMillis(startYear, startMonth, startDay, true)
                    endMs = dateMillis(endYear, endMonth, endDay, false)
                    useDateRange = true
                    days = 0
                    showDatePicker = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun FilterText(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    )
}

@Composable
private fun DatePickers(
    year: Int,
    onYear: (Int) -> Unit,
    month: Int,
    onMonth: (Int) -> Unit,
    day: Int,
    onDay: (Int) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        NumberPicker(value = year, onValueChange = onYear, range = 2020..2035, label = { "$it 年" }, modifier = Modifier.weight(1.2f))
        NumberPicker(value = month, onValueChange = onMonth, range = 1..12, label = { "$it 月" }, modifier = Modifier.weight(0.8f))
        NumberPicker(value = day, onValueChange = onDay, range = 1..31, label = { "$it 日" }, modifier = Modifier.weight(0.8f))
    }
}

private fun dateMillis(year: Int, month: Int, day: Int, startOfDay: Boolean): Long {
    val calendar = Calendar.getInstance()
    calendar.set(year, month - 1, day, if (startOfDay) 0 else 23, if (startOfDay) 0 else 59, if (startOfDay) 0 else 59)
    return calendar.timeInMillis
}
