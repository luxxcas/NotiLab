/**
 * 规则编辑页：独立二级页面，用「应用范围 → 命中条件 → 执行动作」三步组织表单。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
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
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.LikeSelected
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.ThirdPartyAppsData
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val MATCH_LABELS = listOf("仅标题", "仅正文", "标题或正文")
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
fun RuleEditorScreen(
    state: AppState,
    ruleId: String,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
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
    val initialCategoryCustom = remember(ruleId) {
        form.categories.isNotBlank() && CATEGORY_OPTIONS.none { it.first == form.categories.trim().lowercase() }
    }
    var useCustomCategory by remember(ruleId) { mutableStateOf(initialCategoryCustom) }
    var customCategory by remember(ruleId) { mutableStateOf(if (initialCategoryCustom) form.categories else "") }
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
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()

    var apps by remember(ruleId) { mutableStateOf<List<AppChoice>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (apps.isEmpty()) apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }

    val selectedLabels = remember(apps, sources) { apps.filter { it.packageName in sources }.map { it.label } }
    val appSummary = if (sources.isEmpty()) {
        "全部应用"
    } else if (selectedLabels.size == sources.size && selectedLabels.isNotEmpty()) {
        selectedLabels.joinToString("、")
    } else {
        "已选 ${sources.size} 个应用"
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
    val fieldMenu = DropdownEntry(
        items = MATCH_LABELS.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == fieldIndex, onClick = { haptic(); fieldIndex = index })
        },
    )
    val logicMenu = DropdownEntry(
        items = LOGIC_LABELS.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == logicIndex, onClick = { haptic(); logicIndex = index })
        },
    )
    val categoryValue = categories.trim().lowercase()
    val categoryIndex = CATEGORY_OPTIONS.indexOfFirst { it.first == categoryValue }
    val categorySummary = if (useCustomCategory) {
        if (customCategory.isBlank()) "请输入类别，多个类别用英文逗号隔开" else "自定义（${customCategory}）"
    } else if (categoryIndex >= 0) {
        CATEGORY_OPTIONS[categoryIndex].second
    } else {
        "不限"
    }
    val categoryMenu = DropdownEntry(
        items = CATEGORY_OPTIONS.mapIndexed { index, (_, label) ->
            DropdownItem(text = label, selected = !useCustomCategory && index == categoryIndex, onClick = {
                haptic(); useCustomCategory = false; categories = CATEGORY_OPTIONS[index].first
            })
        } + listOf(
            DropdownItem(text = "自定义（手动输入类别）", selected = useCustomCategory, onClick = { haptic(); useCustomCategory = true }),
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
            (if (useCustomCategory) customCategory else categories).split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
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

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            GlassTopAppBar(
                title = if (ruleId == "new") "新建规则" else "编辑规则",
                contentModifier = Modifier.padding(start = AppLayout.TopBarTitleInsetAdjustment),
                isContentScrolled = listState.canScrollBackward,
                subtitle = "按三步完成配置",
                backdrop = backdrop,
                material = appBarGlassMaterial(),
                scrollBehavior = scrollBehavior,
                progressiveBlur = true,
                navigationIcon = {
                    GlassIconButton(
                        onClick = onBack,
                        backdrop = backdrop,
                        surfaceAlpha = if (listState.canScrollBackward) 1f else 0f,
                        fill = MiuixTheme.colorScheme.surfaceContainerHigh,
                    ) { GlassSymbol(MiuixIcons.Symbol.Back, "返回") }
                },
                actions = {
                    GlassIconButton(
                        onClick = {
                            haptic()
                            state.saveRule(draft())
                            onBack()
                        },
                        backdrop = backdrop,
                        surfaceAlpha = if (listState.canScrollBackward) 1f else 0f,
                        fill = MiuixTheme.colorScheme.surfaceContainerHigh,
                    ) { GlassSymbol(MiuixIcons.Symbol.Ok, "保存") }
                },
                bottomContent = {
                    GlassTabRow(
                        tabs = STEPS,
                        selectedIndex = step,
                        onSelect = { haptic(); step = it },
                        backdrop = backdrop,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().glassAmbient(backdrop).nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = AppLayout.ScreenHorizontal,
                end = AppLayout.ScreenHorizontal,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 64.dp,
            ),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(AppLayout.SectionSpacing),
        ) {
                when (step) {
                    0 -> item {
                        SectionTitle("基本信息")
                        TextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "请输入规则名称",
                            colors = appTextFieldColors(),
                            useLabelAsPlaceholder = true,
                            insideMargin = DpSize(16.dp, 14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MiuixGroup("应用范围") {
                            ArrowPreference(
                                title = "来源应用",
                                summary = appSummary,
                                onClick = { haptic(); showAppPicker = true },
                            )
                        }
                    }
                    1 -> item {
                        SectionTitle("关键词")
                        TextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            label = "请输入关键词，多个词用英文逗号隔开",
                            colors = appTextFieldColors(),
                            useLabelAsPlaceholder = true,
                            insideMargin = DpSize(16.dp, 14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassCard(colors = CardDefaults.defaultColors(color = Color.White)) {
                            OverlayDropdownMenu(
                                title = "匹配位置",
                                summary = MATCH_LABELS[fieldIndex],
                                entry = fieldMenu,
                            )
                        }
                        MiuixGroup("更多条件") {
                            SwitchPreference(
                                checked = caseSensitive,
                                onCheckedChange = { haptic(); caseSensitive = it },
                                title = "区分关键词大小写",
                            )
                            OverlayDropdownMenu(
                                title = "多关键词关系",
                                summary = LOGIC_LABELS[logicIndex],
                                entry = logicMenu,
                            )
                            OverlayDropdownMenu(
                                title = "通知类别",
                                summary = categorySummary,
                                entry = categoryMenu,
                            )
                            if (useCustomCategory) {
                                TextField(
                                    value = customCategory,
                                    onValueChange = { customCategory = it },
                                    label = "请输入类别，多个类别用英文逗号隔开",
                                    colors = appTextFieldColors(),
                                    useLabelAsPlaceholder = true,
                                    insideMargin = DpSize(16.dp, 14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            OverlayDropdownMenu(
                                title = "优先级（数字越小越优先）",
                                summary = (priority.toIntOrNull() ?: 0).toString(),
                                entry = priorityMenu,
                            )
                        }
                    }
                    2 -> item {
                        MiuixGroup("基本处理") {
                            SwitchPreference(
                                checked = suppress,
                                onCheckedChange = { haptic(); suppress = it },
                                title = "屏蔽通知",
                                summary = "命中后本机不显示，仍可转发",
                                enabled = !forwardOnly,
                            )
                            ArrowPreference(
                                title = "更改提示方式",
                                summary = "声音、弹窗、振动、锁屏显示",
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
                        MiuixGroup("高级处理") {
                            SwitchPreference(
                                checked = rewrite,
                                onCheckedChange = { haptic(); rewrite = it },
                                title = "替换通知内容",
                                summary = "用自定义模板替换标题或正文",
                                enabled = !forwardOnly,
                            )
                        }
                        if (rewrite && !forwardOnly) {
                            Spacer(Modifier.height(12.dp))
                            TextField(
                                value = titleTemplate,
                                onValueChange = { titleTemplate = it },
                                label = "请输入新标题，{{title}}=原标题",
                                colors = appTextFieldColors(),
                                useLabelAsPlaceholder = true,
                                insideMargin = DpSize(16.dp, 14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            TextField(
                                value = bodyTemplate,
                                onValueChange = { bodyTemplate = it },
                                label = "请输入新正文，{{body}}=原正文",
                                colors = appTextFieldColors(),
                                useLabelAsPlaceholder = true,
                                insideMargin = DpSize(16.dp, 14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        MiuixGroup("转发处理") {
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
                                title = "转发平台",
                                summary = if (forwardPlatforms.isEmpty()) {
                                    "不转发"
                                } else {
                                    ForwardPlatforms.all.filter { it.id in forwardPlatforms }.joinToString("、") { it.name }
                                },
                                entry = platformMenu,
                                collapseOnSelection = false,
                            )
                            Text(
                                text = "请先在「设置 → 转发平台配置」中完成平台配置",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

        AppPickerSheet(
            show = showAppPicker,
            backdrop = backdrop,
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
}
