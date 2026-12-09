package com.luxxcas.notilab.app.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.MatchField
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.notification.NotificationChannelManager
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val FIELD_LABELS = listOf("全部字段", "标题", "正文")
private val FIELDS = listOf(MatchField.ALL, MatchField.TITLE, MatchField.TEXT)
private val LOGIC_LABELS = listOf("全部满足", "任一满足")

private data class EditorConditionState(
    val keyword: String = "",
    val fieldIndex: Int = 0,
    val caseSensitive: Boolean = false,
    val categories: String = "",
    val logicIndex: Int = 0,
)

/** Flattens the serialized condition tree back into the three form fields. */
private fun decomposeCondition(condition: Condition): EditorConditionState = when (condition) {
    Condition.Always -> EditorConditionState()
    is Condition.Keyword -> EditorConditionState(
        keyword = condition.value,
        fieldIndex = FIELDS.indexOf(condition.field).coerceAtLeast(0),
        caseSensitive = condition.caseSensitive,
    )
    is Condition.Category -> EditorConditionState(categories = condition.values.joinToString(", "))
    is Condition.AllOf -> decomposeComposite(condition.items, any = false)
    is Condition.AnyOf -> decomposeComposite(condition.items, any = true)
}

private fun decomposeComposite(items: List<Condition>, any: Boolean): EditorConditionState {
    var state = EditorConditionState(logicIndex = if (any) 1 else 0)
    items.forEach { item ->
        when (item) {
            is Condition.Keyword -> state = state.copy(
                keyword = item.value,
                fieldIndex = FIELDS.indexOf(item.field).coerceAtLeast(0),
                caseSensitive = item.caseSensitive,
            )
            is Condition.Category -> state = state.copy(categories = item.values.joinToString(", "))
            Condition.Always, is Condition.AllOf, is Condition.AnyOf -> Unit
        }
    }
    return state
}

@Composable
fun RuleEditorScreen(
    state: AppState,
    ruleId: String,
    contentPadding: PaddingValues,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val rules by state.rules.collectAsState()
    val initial = remember(ruleId) {
        if (ruleId == "new") AppState.newRule()
        else rules.firstOrNull { it.id == ruleId } ?: AppState.newRule()
    }

    val initialCondition = remember(ruleId) { decomposeCondition(initial.condition) }
    var name by remember(ruleId) { mutableStateOf(initial.name) }
    var keyword by remember(ruleId) { mutableStateOf(initialCondition.keyword) }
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
    var silence by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Silence }) }
    var suppress by remember(ruleId) { mutableStateOf(initial.actions.any { it is RuleAction.Suppress }) }
    var forwardPlatforms by remember(ruleId) { mutableStateOf(initial.forwardPlatforms) }
    var priority by remember(ruleId) { mutableStateOf(initial.priority.toString()) }
    var showMore by remember(ruleId) { mutableStateOf(false) }
    var showAppPicker by remember(ruleId) { mutableStateOf(false) }
    var appSearch by remember(ruleId) { mutableStateOf("") }

    val lastTest by state.lastTest.collectAsState()

    val platformMenu = DropdownEntry(
        items = ForwardPlatforms.all.map { info ->
            DropdownItem(
                text = info.name,
                selected = info.id in forwardPlatforms,
                onClick = {
                    forwardPlatforms = if (info.id in forwardPlatforms) forwardPlatforms - info.id else forwardPlatforms + info.id
                },
            )
        },
    )

    val apps = remember {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        pm.getInstalledPackages(0)
            .mapNotNull { info ->
                val app = info.applicationInfo ?: return@mapNotNull null
                Triple(info.packageName, appLabel(context, info.packageName), app.loadIcon(pm))
            }
            .distinctBy { it.first }
            .sortedBy { it.second }
    }

    fun draft(): Rule {
        val actions = buildList<RuleAction> {
            if (titleTemplate.isNotBlank() || bodyTemplate.isNotBlank()) {
                add(RuleAction.Rewrite(titleTemplate.ifBlank { null }, bodyTemplate.ifBlank { null }))
            }
            if (silence) add(RuleAction.Silence)
            if (suppress) add(RuleAction.Suppress)
            if (forwardPlatforms.isNotEmpty()) add(RuleAction.Forward)
        }.ifEmpty { listOf(RuleAction.Silence) }

        val parts = buildList<Condition> {
            if (keyword.isNotBlank()) {
                add(Condition.Keyword(keyword.trim(), FIELDS[fieldIndex], caseSensitive))
            }
            val parsedCategories = categories
                .split(',', '，')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (parsedCategories.isNotEmpty()) add(Condition.Category(parsedCategories))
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
            MiuixGroup("① 监听谁", insideMargin = PaddingValues(16.dp)) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "规则名称",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(text = "来源应用", style = MiuixTheme.textStyles.headline1)
                Text(
                    text = if (sources.isEmpty()) "未选择来源应用时监听全部应用" else "已选择 ${sources.size} 个应用",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(text = "选择来源应用", onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            MiuixGroup("② 命中什么", insideMargin = PaddingValues(16.dp)) {
                TextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = "关键词",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "匹配字段",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FIELD_LABELS.forEachIndexed { index, label ->
                        Button(
                            onClick = { fieldIndex = index },
                            modifier = Modifier.weight(1f),
                            colors = if (fieldIndex == index) {
                                ButtonDefaults.buttonColorsPrimary()
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                        ) { Text(text = label, style = MiuixTheme.textStyles.body2, maxLines = 1) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    text = if (showMore) "收起更多条件" else "更多条件",
                    onClick = { showMore = !showMore },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showMore) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        value = categories,
                        onValueChange = { categories = it },
                            label = "通知分类（可留空，例如 msg、alert）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "多个条件如何同时成立",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LOGIC_LABELS.forEachIndexed { index, label ->
                            Button(
                                onClick = { logicIndex = index },
                                modifier = Modifier.weight(1f),
                                colors = if (logicIndex == index) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                            ) { Text(text = label, style = MiuixTheme.textStyles.body2, maxLines = 1) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(text = "关键词区分大小写（关闭时不区分）", style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                        Switch(checked = caseSensitive, onCheckedChange = { caseSensitive = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    TextField(
                        value = priority,
                        onValueChange = { priority = it },
                            label = "优先级（数字越大越优先，0 为默认）",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        }

        item {
            MiuixGroup("③ 做什么", insideMargin = PaddingValues(16.dp)) {
                TextField(
                    value = titleTemplate,
                    onValueChange = { titleTemplate = it },
                    label = "新标题（留空表示不改动）",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = bodyTemplate,
                    onValueChange = { bodyTemplate = it },
                    label = "新正文（留空表示不改动）",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "提示：留空表示不改动原通知。点下面的按钮可以保留原来的标题或正文。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "插入原标题",
                        onClick = { titleTemplate += "\$title" },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "插入原正文",
                        onClick = { bodyTemplate += "\$text" },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(text = "使用独立提示音", style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                    Switch(checked = silence, onCheckedChange = { silence = it })
                }
                Text(
                    text = "开启后可为这条规则单独设置声音；关闭时沿用来源应用原来的声音。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                TextButton(
                    text = "设置这条规则的声音",
                    onClick = {
                        val rule = draft()
                        NotificationChannelManager.ensureChannel(context, rule.id, rule.name)
                        NotificationChannelManager.openChannelSettings(context, rule.id)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(text = "直接拦截通知", style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                    Switch(checked = suppress, onCheckedChange = { suppress = it })
                }
                Text(
                    text = "开启后命中通知会直接消失，不在通知栏显示，也不会转发。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                OverlayDropdownMenu(
                    title = "转发到这些平台",
                    summary = if (forwardPlatforms.isEmpty()) {
                        "未选择"
                    } else {
                        ForwardPlatforms.all.filter { it.id in forwardPlatforms }.joinToString("、") { it.name }
                    },
                    entry = platformMenu,
                    collapseOnSelection = false,
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { state.saveRule(draft()); onDone() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text(text = "保存") }
                    TextButton(text = "测试", onClick = {
                        val rule = draft()
                        val sample = NotificationEvent(
                            key = "test|${rule.sourcePackages.firstOrNull().orEmpty()}|0",
                            packageName = rule.sourcePackages.firstOrNull() ?: "com.example.app",
                            id = 0,
                            tag = null,
                            title = "示例标题",
                            text = keyword.ifBlank { "示例正文" },
                            subText = null,
                            bigText = null,
                            category = null,
                            isOngoing = false,
                            isGroupSummary = false,
                            postedAt = System.currentTimeMillis(),
                        )
                        state.testRule(rule, sample)
                    }, modifier = Modifier.weight(1f))
                    if (ruleId != "new") {
                        TextButton(text = "删除", onClick = { state.deleteRule(ruleId); onDone() }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        lastTest?.let { result ->
            item {
                MiuixGroup("测试结果", insideMargin = PaddingValues(16.dp)) {
                    Text(
                        text = if (result.matched) {
                            "命中 ${result.rule?.name ?: ""}\n${result.reasons.joinToString(" · ")}\n新标题：${result.title.orEmpty()}\n新正文：${result.text.orEmpty()}"
                        } else {
                            "未命中：${result.reasons.joinToString(" · ")}"
                        },
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
        }
    }

    OverlayBottomSheet(
        show = showAppPicker,
        title = "选择来源应用",
        onDismissRequest = { showAppPicker = false },
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            TextField(value = appSearch, onValueChange = { appSearch = it }, label = "搜索应用", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                items(
                    items = apps.filter { (pkg, label, _) ->
                        appSearch.isBlank() || label.contains(appSearch, true) || pkg.contains(appSearch, true)
                    },
                    key = { it.first },
                ) { (pkg, label, icon) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (pkg in sources) ToggleableState.On else ToggleableState.Off,
                            onClick = {
                                sources = if (pkg in sources) sources - pkg else sources + pkg
                            },
                        )
                        AppIcon(icon)
                        Text(text = label, style = MiuixTheme.textStyles.body2, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(text = "清空选择（监听全部）", onClick = { sources = emptySet() }, modifier = Modifier.fillMaxWidth())
        }
    }
}
