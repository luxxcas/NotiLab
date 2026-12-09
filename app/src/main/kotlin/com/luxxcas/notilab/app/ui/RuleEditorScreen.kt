package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.MatchField
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.notification.NotificationChannelManager
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val FIELD_LABELS = listOf("标题或正文", "只看标题", "只看正文")
private val FIELDS = listOf(MatchField.ALL, MatchField.TITLE, MatchField.TEXT)
private val LOGIC_LABELS = listOf("全部满足", "任一满足")

private data class EditorConditionState(
    val keywords: List<String> = emptyList(),
    val fieldIndex: Int = 0,
    val caseSensitive: Boolean = false,
    val categories: String = "",
    val logicIndex: Int = 1,
)


/** Flattens a serialized condition tree back into the editor fields. */
private fun decomposeCondition(condition: Condition): EditorConditionState = when (condition) {
    Condition.Always -> EditorConditionState()
    is Condition.Keyword -> EditorConditionState(
        keywords = listOf(condition.value),
        fieldIndex = FIELDS.indexOf(condition.field).coerceAtLeast(0),
        caseSensitive = condition.caseSensitive,
    )
    is Condition.Category -> EditorConditionState(categories = condition.values.joinToString(", "))
    is Condition.AllOf -> decomposeComposite(condition.items, any = false)
    is Condition.AnyOf -> decomposeComposite(condition.items, any = true)
}

private fun decomposeComposite(items: List<Condition>, any: Boolean): EditorConditionState {
    val state = EditorConditionState(logicIndex = if (any) 1 else 0)
    val keywords = mutableListOf<String>()
    var categories = ""
    var fieldIndex = 0
    var caseSensitive = false
    items.forEach { item ->
        when (item) {
            is Condition.Keyword -> {
                keywords.add(item.value)
                fieldIndex = FIELDS.indexOf(item.field).coerceAtLeast(0)
                caseSensitive = item.caseSensitive
            }
            is Condition.Category -> categories = item.values.joinToString(", ")
            Condition.Always, is Condition.AllOf, is Condition.AnyOf -> Unit
        }
    }
    return state.copy(
        keywords = keywords,
        categories = categories,
        fieldIndex = fieldIndex,
        caseSensitive = caseSensitive,
    )
}

@Composable
fun RuleEditorScreen(
    state: AppState,
    ruleId: String,
    contentPadding: PaddingValues,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val rules by state.rules.collectAsState()
    val initial = remember(ruleId) {
        if (ruleId == "new") AppState.newRule()
        else rules.firstOrNull { it.id == ruleId } ?: AppState.newRule()
    }
    val initialCondition = remember(ruleId) { decomposeCondition(initial.condition) }

    var name by remember(ruleId) { mutableStateOf(initial.name) }
    var keywordInput by remember(ruleId) { mutableStateOf(initialCondition.keywords.joinToString(", ")) }
    var fieldIndex by remember(ruleId) { mutableIntStateOf(initialCondition.fieldIndex) }
    var caseSensitive by remember(ruleId) { mutableStateOf(initialCondition.caseSensitive) }
    var categories by remember(ruleId) { mutableStateOf(initialCondition.categories) }
    var logicIndex by remember(ruleId) { mutableIntStateOf(initialCondition.logicIndex) }
    var sources by remember(ruleId) { mutableStateOf(initial.sourcePackages) }
    var titleTemplate by remember(ruleId) {
        mutableStateOf(initial.actions.filterIsInstance<RuleAction.Rewrite>().firstOrNull()?.title ?: "")
    }
    var bodyTemplate by remember(ruleId) {
        mutableStateOf(initial.actions.filterIsInstance<RuleAction.Rewrite>().firstOrNull()?.body ?: "")
    }
    var rewrite by remember(ruleId) { mutableStateOf(titleTemplate.isNotBlank() || bodyTemplate.isNotBlank()) }
    var suppress by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Suppress }) }
    var customSound by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Silence }) }
    var forwardPlatforms by remember(ruleId) { mutableStateOf(initial.forwardPlatforms) }
    var priority by remember(ruleId) { mutableStateOf(initial.priority.toString()) }
    var showMore by remember(ruleId) { mutableStateOf(false) }
    var showAppPicker by remember(ruleId) { mutableStateOf(false) }

    val keywords = keywordInput.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }

    val platformMenu = DropdownEntry(
        items = listOf(DropdownItem(text = "不转发", selected = forwardPlatforms.isEmpty(), onClick = { forwardPlatforms = emptySet() })) +
            ForwardPlatforms.all.map { info ->
                DropdownItem(
                    text = info.name,
                    selected = info.id in forwardPlatforms,
                    onClick = {
                        forwardPlatforms = if (info.id in forwardPlatforms) forwardPlatforms - info.id else forwardPlatforms + info.id
                    },
                )
            },
    )
    val fieldMenu = DropdownEntry(
        items = FIELD_LABELS.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == fieldIndex, onClick = { fieldIndex = index })
        },
    )
    val logicMenu = DropdownEntry(
        items = LOGIC_LABELS.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == logicIndex, onClick = { logicIndex = index })
        },
    )

    var apps by remember(ruleId) { mutableStateOf<List<AppChoice>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (apps.isEmpty()) apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }

    fun draft(): Rule {
        val actions = buildList<RuleAction> {
            if (rewrite && (titleTemplate.isNotBlank() || bodyTemplate.isNotBlank())) {
                add(RuleAction.Rewrite(titleTemplate.ifBlank { null }, bodyTemplate.ifBlank { null }))
            }
            if (customSound) add(RuleAction.Silence)
            if (suppress) add(RuleAction.Suppress)
            if (forwardPlatforms.isNotEmpty()) add(RuleAction.Forward)
        }
        val parts = buildList<Condition> {
            keywords.forEach { add(Condition.Keyword(it, FIELDS[fieldIndex], caseSensitive)) }
            categories.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                .let { if (it.isNotEmpty()) add(Condition.Category(it)) }
        }
        val condition = when {
            parts.isEmpty() -> Condition.Always
            parts.size == 1 -> parts.first()
            logicIndex == 1 -> Condition.AnyOf(parts)
            else -> Condition.AllOf(parts)
        }
        return initial.copy(
            name = name.ifBlank { "未命名规则" },
            sourcePackages = sources,
            condition = condition,
            actions = actions,
            priority = priority.toIntOrNull() ?: 0,
            forwardPlatforms = forwardPlatforms,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MiuixGroup("① 选择应用范围", insideMargin = PaddingValues(16.dp)) {
                TextField(value = name, onValueChange = { name = it }, label = "规则名称", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (sources.isEmpty()) "选择应用（当前：全部应用）" else "选择应用（已选 ${sources.size} 个）",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { haptic(); showAppPicker = true }
                        .padding(vertical = 10.dp),
                )
            }
        }

        item {
            MiuixGroup("② 命中什么", insideMargin = PaddingValues(16.dp)) {
                TextField(
                    value = keywordInput,
                    onValueChange = { keywordInput = it },
                    label = "关键词（多个用逗号分隔）",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                OverlayDropdownMenu(
                    title = "匹配范围",
                    summary = FIELD_LABELS[fieldIndex],
                    entry = fieldMenu,
                )
                Text(
                    text = if (showMore) "收起更多条件" else "更多条件",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { haptic(); showMore = !showMore }
                        .padding(vertical = 10.dp),
                )
            }
        }

        item {
            MiuixGroup("③ 执行动作", insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    checked = suppress,
                    onCheckedChange = { checked -> haptic(); suppress = checked },
                    title = "屏蔽原通知",
                    summary = "命中后本机不显示，但仍可按勾选平台转发",
                )
                SwitchPreference(
                    checked = rewrite,
                    onCheckedChange = { rewrite = it },
                    title = "替换通知内容",
                    summary = "用你写的内容替换原标题或正文",
                )
                if (rewrite) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        TextField(
                            value = titleTemplate,
                            onValueChange = { titleTemplate = it },
                            label = "新标题（留空则不改）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        TextField(
                            value = bodyTemplate,
                            onValueChange = { bodyTemplate = it },
                            label = "新正文（留空则不改）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(text = "插入原标题", onClick = { haptic(); titleTemplate += "\$title" }, modifier = Modifier.weight(1f))
                            TextButton(text = "插入原正文", onClick = { haptic(); bodyTemplate += "\$text" }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                ArrowPreference(
                    title = "更改提示方式",
                    summary = "点击设置声音、弹窗、锁屏显示",
                    onClick = {
                        haptic()
                        customSound = true
                        val rule = draft()
                        NotificationChannelManager.ensureChannel(context, rule.id, rule.name)
                        NotificationChannelManager.openChannelSettings(context, rule.id)
                    },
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
                    text = "转发平台需要在「设置 → 通知转发平台配置」中先配置。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(text = "取消", onClick = { haptic(); onDone() }, modifier = Modifier.weight(1f))
                top.yukonga.miuix.kmp.basic.Button(
                    onClick = { haptic(); state.saveRule(draft()); onDone() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(text = "保存") }
            }
            if (ruleId != "new") {
                TextButton(
                    text = "删除这条规则",
                    onClick = { haptic(); state.deleteRule(ruleId); onDone() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    AppPickerSheet(
        show = showAppPicker,
        title = "选择应用",
        selected = sources,
        apps = apps,
        haptic = haptic,
        onToggle = { pkg -> sources = if (pkg in sources) sources - pkg else sources + pkg },
        onSelectAll = { packages, select ->
            sources = if (select) sources + packages else sources - packages
        },
        onDismiss = { showAppPicker = false },
    )

    MoreConditionsSheet(
        show = showMore,
        logicIndex = logicIndex,
        onLogicChange = { logicIndex = it; haptic() },
        caseSensitive = caseSensitive,
        onCaseSensitiveChange = { caseSensitive = it; haptic() },
        priority = priority,
        onPriorityChange = { priority = it },
        haptic = haptic,
        onDismiss = { showMore = false },
    )
}

@Composable
private fun MoreConditionsSheet(
    show: Boolean,
    logicIndex: Int,
    onLogicChange: (Int) -> Unit,
    caseSensitive: Boolean,
    onCaseSensitiveChange: (Boolean) -> Unit,
    priority: String,
    onPriorityChange: (String) -> Unit,
    haptic: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    top.yukonga.miuix.kmp.overlay.OverlayBottomSheet(
        show = true,
        title = "更多条件",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            MiuixGroup("更多条件", insideMargin = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "区分关键词大小写", style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                    Switch(checked = caseSensitive, onCheckedChange = onCaseSensitiveChange)
                }
                Spacer(Modifier.height(12.dp))
                OverlayDropdownPreference(
                    items = LOGIC_LABELS,
                    selectedIndex = logicIndex,
                    title = "多个关键词",
                    summary = "默认任一满足即可",
                    onSelectedIndexChange = onLogicChange,
                )
                Spacer(Modifier.height(12.dp))
                TextField(
                    value = priority,
                    onValueChange = onPriorityChange,
                    label = "优先级（数字越大越先处理）",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    text = "多条规则同时命中时只执行优先级最高的那条；0 为默认。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(64.dp))
        }
    }
}
