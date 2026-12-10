package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.MatchField
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.notification.NotificationChannelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val MATCH_LABELS = listOf("标题", "正文", "标题/正文")
private val MATCH_FIELDS = listOf(MatchField.TITLE, MatchField.TEXT, MatchField.ALL)
private val LOGIC_LABELS = listOf("全部满足", "任一满足")
private val CATEGORY_OPTIONS = listOf(
    "" to "不限", "msg" to "聊天（msg）", "sys" to "系统（sys）", "service" to "服务（service）",
    "alert" to "提醒（alert）", "reminder" to "提醒事项（reminder）", "event" to "事件（event）",
    "promo" to "营销（promo）", "alarm" to "闹钟（alarm）", "call" to "通话（call）",
    "navigation" to "导航（navigation）", "status" to "状态（status）", "progress" to "进度（progress）",
    "social" to "社交（social）", "recommendation" to "推荐（recommendation）", "transport" to "交通（transport）",
)
private val STEPS = listOf("应用范围", "命中什么", "执行动作")

private data class FormState(
    val keywords: List<String> = emptyList(),
    val fieldIndex: Int = 2,
    val caseSensitive: Boolean = false,
    val categories: String = "",
    val logicIndex: Int = 1,
)

private fun decompose(condition: Condition): FormState = when (condition) {
    Condition.Always -> FormState()
    is Condition.Keyword -> FormState(
        keywords = listOf(condition.value),
        fieldIndex = MATCH_FIELDS.indexOf(condition.field).coerceAtLeast(0),
        caseSensitive = condition.caseSensitive,
    )
    is Condition.Category -> FormState(categories = condition.values.joinToString(", "))
    is Condition.AllOf -> decomposeComposite(condition.items, any = false)
    is Condition.AnyOf -> decomposeComposite(condition.items, any = true)
}

private fun decomposeComposite(items: List<Condition>, any: Boolean): FormState {
    val keywords = mutableListOf<String>()
    var form = FormState(logicIndex = if (any) 1 else 0)
    var categories = ""
    items.forEach { item ->
        when (item) {
            is Condition.Keyword -> {
                keywords.add(item.value)
                form = form.copy(
                    fieldIndex = MATCH_FIELDS.indexOf(item.field).coerceAtLeast(0),
                    caseSensitive = item.caseSensitive,
                )
            }
            is Condition.Category -> categories = item.values.joinToString(", ")
            else -> Unit
        }
    }
    return form.copy(keywords = keywords, categories = categories)
}

@Composable
fun RuleEditorSheet(
    state: AppState,
    ruleId: String,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by state.settings.collectAsState()
    val rules by state.rules.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val initial = remember(ruleId) {
        if (ruleId == "new") AppState.newRule() else rules.firstOrNull { it.id == ruleId } ?: AppState.newRule()
    }
    val form = remember(ruleId) { decompose(initial.condition) }

    var name by remember(ruleId) { mutableStateOf(initial.name) }
    var keywordInput by remember(ruleId) { mutableStateOf(form.keywords.joinToString(", ")) }
    var fieldIndex by remember(ruleId) { mutableIntStateOf(form.fieldIndex) }
    var caseSensitive by remember(ruleId) { mutableStateOf(form.caseSensitive) }
    var categories by remember(ruleId) { mutableStateOf(form.categories) }
    var logicIndex by remember(ruleId) { mutableIntStateOf(form.logicIndex) }
    var sources by remember(ruleId) { mutableStateOf(initial.sourcePackages) }
    var suppress by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Suppress }) }
    var customSound by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Silence }) }
    var rewrite by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Rewrite }) }
    var titleTemplate by remember(ruleId) {
        mutableStateOf(initial.actions.filterIsInstance<RuleAction.Rewrite>().firstOrNull()?.title ?: "")
    }
    var bodyTemplate by remember(ruleId) {
        mutableStateOf(initial.actions.filterIsInstance<RuleAction.Rewrite>().firstOrNull()?.body ?: "")
    }
    var forwardOnly by remember(ruleId) { mutableStateOf(initial.forwardOnly) }
    var forwardPlatforms by remember(ruleId) { mutableStateOf(initial.forwardPlatforms) }
    var priority by remember(ruleId) { mutableStateOf(initial.priority.toString()) }
    var step by remember(ruleId) { mutableIntStateOf(0) }
    var showAppPicker by remember(ruleId) { mutableStateOf(false) }

    var apps by remember(ruleId) { mutableStateOf<List<AppChoice>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (apps.isEmpty()) apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }

    val selectedLabels = remember(apps, sources) { apps.filter { it.packageName in sources }.map { it.label } }
    val appSummary = if (sources.isEmpty()) {
        "选择应用（当前：全部应用）"
    } else if (selectedLabels.size == sources.size && selectedLabels.isNotEmpty()) {
        "选择应用：${selectedLabels.joinToString("、")}"
    } else {
        "选择应用（已选 ${sources.size} 个）"
    }

    val keywords = keywordInput.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
    val platformMenu = DropdownEntry(
        items = listOf(DropdownItem(text = "不转发", selected = forwardPlatforms.isEmpty(), onClick = { haptic(); forwardPlatforms = emptySet() })) +
            ForwardPlatforms.all.map { info ->
                DropdownItem(
                    text = info.name,
                    selected = info.id in forwardPlatforms,
                    onClick = {
                        haptic()
                        forwardPlatforms = if (info.id in forwardPlatforms) forwardPlatforms - info.id else forwardPlatforms + info.id
                        if (forwardPlatforms.isNotEmpty()) forwardOnly = true
                    },
                )
            },
    )
    val logicMenu = DropdownEntry(
        items = LOGIC_LABELS.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == logicIndex, onClick = { haptic(); logicIndex = index })
        },
    )

    val categoryValue = categories.trim().lowercase()
    val categoryIndex = CATEGORY_OPTIONS.indexOfFirst { it.first == categoryValue }
    val categorySummary = if (categoryIndex >= 0) CATEGORY_OPTIONS[categoryIndex].second else "自定义（${categories}）"
    val categoryMenu = DropdownEntry(
        items = CATEGORY_OPTIONS.mapIndexed { index, (_, label) ->
            DropdownItem(text = label, selected = index == categoryIndex, onClick = { haptic(); categories = CATEGORY_OPTIONS[index].first })
        } + listOf(
            DropdownItem(text = "自定义（保留原值）", selected = categoryIndex < 0, onClick = {}),
        ),
    )
    val priorityMenu = DropdownEntry(
        items = (0..9).map { value ->
            DropdownItem(text = value.toString(), selected = (priority.toIntOrNull() ?: 0) == value, onClick = { haptic(); priority = value.toString() })
        },
    )

    fun draft(): Rule {
        val parts = buildList<Condition> {
            keywords.forEach { add(Condition.Keyword(it, MATCH_FIELDS[fieldIndex], caseSensitive)) }
            categories.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                .let { if (it.isNotEmpty()) add(Condition.Category(it)) }
        }
        val condition = when {
            parts.isEmpty() -> Condition.Always
            parts.size == 1 -> parts.first()
            logicIndex == 1 -> Condition.AnyOf(parts)
            else -> Condition.AllOf(parts)
        }
        val actions = if (forwardOnly) {
            listOf(RuleAction.Forward)
        } else {
            buildList<RuleAction> {
                if (rewrite && (titleTemplate.isNotBlank() || bodyTemplate.isNotBlank())) {
                    add(RuleAction.Rewrite(titleTemplate.ifBlank { null }, bodyTemplate.ifBlank { null }))
                }
                if (customSound) add(RuleAction.Silence)
                if (suppress) add(RuleAction.Suppress)
                if (forwardPlatforms.isNotEmpty()) add(RuleAction.Forward)
            }
        }
        return initial.copy(
            name = name.ifBlank { "未命名规则" },
            sourcePackages = sources,
            condition = condition,
            actions = actions,
            priority = priority.toIntOrNull() ?: 0,
            forwardPlatforms = forwardPlatforms,
            forwardOnly = forwardOnly,
        )
    }

    OverlayBottomSheet(
        show = true,
        title = if (ruleId == "new") "新建规则" else "编辑规则",
        startAction = {
            IconButton(onClick = { haptic(); onDismiss() }) { SheetCloseIcon() }
        },
        endAction = {
            IconButton(onClick = { haptic(); state.saveRule(draft()); onDismiss() }) { SheetCheckIcon() }
        },
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxHeight(0.92f)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                STEPS.forEachIndexed { index, label ->
                    Button(
                        onClick = { haptic(); step = index },
                        modifier = Modifier.weight(1f),
                        cornerRadius = 100.dp,
                        minHeight = 40.dp,
                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = if (step == index) {
                            ButtonDefaults.buttonColorsPrimary()
                        } else {
                            ButtonDefaults.buttonColors(
                                color = MiuixTheme.colorScheme.surface,
                                contentColor = MiuixTheme.colorScheme.onSurface,
                            )
                        },
                    ) {
                        Text(text = label, style = MiuixTheme.textStyles.body2, maxLines = 1)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (step) {
                    0 -> item {
                        MiuixGroup("应用范围", insideMargin = PaddingValues(16.dp)) {
                            TextField(value = name, onValueChange = { name = it }, label = "规则名称", modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            PlainTextAction(
                                text = appSummary,
                                onClick = { haptic(); showAppPicker = true },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                    1 -> item {
                        MiuixGroup("关键词", insideMargin = PaddingValues(16.dp)) {
                            TextField(
                                value = keywordInput,
                                onValueChange = { keywordInput = it },
                                label = "关键词（多个用逗号分隔）",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MATCH_LABELS.forEachIndexed { index, label ->
                                    Button(
                                        onClick = { haptic(); fieldIndex = index },
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 100.dp,
                                        minHeight = 40.dp,
                                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        colors = if (fieldIndex == index) {
                                            ButtonDefaults.buttonColorsPrimary()
                                        } else {
                                            ButtonDefaults.buttonColors(
                                                color = MiuixTheme.colorScheme.surface,
                                                contentColor = MiuixTheme.colorScheme.onSurface,
                                            )
                                        },
                                    ) {
                                        Text(text = label, style = MiuixTheme.textStyles.body2, maxLines = 1)
                                    }
                                }
                            }
                        }
                        MiuixGroup("更多条件", insideMargin = PaddingValues(0.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "区分关键词大小写",
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(checked = caseSensitive, onCheckedChange = { haptic(); caseSensitive = it })
                            }
                            OverlayDropdownMenu(
                                title = "多个关键词\n默认任意一个关键词命中即可，也可改为全部命中",
                                summary = LOGIC_LABELS[logicIndex],
                                entry = logicMenu,
                            )
                            Text(
                                text = "默认任意一个关键词命中即可，也可改为全部命中",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            OverlayDropdownMenu(
                                title = "通知类别",
                                summary = categorySummary,
                                entry = categoryMenu,
                            )
                            Text(
                                text = "通知类别由发送方标记；不确定时选择“不限”",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            OverlayDropdownMenu(
                                title = "优先级",
                                summary = (priority.toIntOrNull() ?: 0).toString(),
                                entry = priorityMenu,
                            )
                            Text(
                                text = "多条规则同时命中时，数字越小越优先；0 为最高",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                    2 -> item {
                        MiuixGroup("基本处理", insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                checked = suppress,
                                onCheckedChange = { haptic(); suppress = it },
                                title = "屏蔽通知",
                                summary = "命中后本机不显示，仍支持平台转发",
                                enabled = !forwardOnly,
                            )
                            ArrowPreference(
                                title = "更改提示方式",
                                summary = "点击设置声音、弹窗、振动、锁屏显示等",
                                enabled = !forwardOnly,
                                onClick = {
                                    haptic()
                                    customSound = true
                                    val rule = draft()
                                    NotificationChannelManager.ensureChannel(context, rule.id, rule.name)
                                    NotificationChannelManager.openChannelSettings(context, rule.id)
                                },
                            )
                        }
                        MiuixGroup("高级处理", insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                checked = rewrite,
                                onCheckedChange = { haptic(); rewrite = it },
                                title = "替换通知内容",
                                summary = "用你写的内容替换原标题或正文",
                                enabled = !forwardOnly,
                            )
                            if (rewrite && !forwardOnly) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    TextField(
                                        value = titleTemplate,
                                        onValueChange = { titleTemplate = it },
                                        label = "新标题（留空则不改，*title*=原标题）",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    TextField(
                                        value = bodyTemplate,
                                        onValueChange = { bodyTemplate = it },
                                        label = "新正文（留空则不改，*text*=原正文）",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        MiuixGroup("转发处理", insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                checked = forwardOnly,
                                onCheckedChange = { checked ->
                                    haptic()
                                    forwardOnly = checked
                                    if (checked) {
                                        suppress = false
                                        rewrite = false
                                        customSound = false
                                    }
                                },
                                title = "仅转发，不处理通知",
                                summary = "保留原通知，只把内容转发到平台",
                            )
                            OverlayDropdownMenu(
                                title = "转发内容",
                                summary = if (forwardPlatforms.isEmpty()) {
                                    "不转发"
                                } else {
                                    ForwardPlatforms.all.filter { it.id in forwardPlatforms }.joinToString("、") { it.name }
                                },
                                entry = platformMenu,
                                collapseOnSelection = false,
                            )
                            Text(
                                text = "需要先在「设置→通知转发平台配置」中配置好",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    AppPickerSheet(
        show = showAppPicker,
        title = "选择应用",
        selected = sources,
        apps = apps,
        haptic = haptic,
        onConfirm = { picked ->
            sources = picked
            showAppPicker = false
        },
        onDismiss = { showAppPicker = false },
    )
}
