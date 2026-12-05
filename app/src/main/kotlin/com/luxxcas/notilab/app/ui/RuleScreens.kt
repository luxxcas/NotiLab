package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundStrategy
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Rule list + editor using Miuix widgets. Types map to dedicated forms (exhaustive when). */
@Composable
fun RuleListScreen(state: UiState) {
    val snap = state.snapshot
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MText("规则列表（${snap.rules.size}）", style = MiuixTheme.textStyles.title3)
        snap.rules.sortedByDescending { it.priority }.forEach { rule ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MCheckbox(checked = rule.enabled, onCheckedChange = {
                    AppContainer.config?.upsertRule(rule.copy(enabled = it)); state.refresh()
                })
                Column(Modifier.weight(1f)) {
                    MText(rule.name)
                    MText("优先级 ${rule.priority} · ${rule.conditions.size} 条件 · ${rule.actions.size} 动作", style = MiuixTheme.textStyles.subtitle)
                }
                MButton("编辑") { state.editingRuleId = rule.id }
            }
            HorizontalDivider()
        }
        MButton("新建规则") {
            val id = "rule-${System.currentTimeMillis()}"
            AppContainer.config?.upsertRule(
                Rule(id = id, name = "新规则", conditions = listOf(Condition.TextMatch(patterns = listOf("关键词"))))
            )
            state.editingRuleId = id
            state.refresh()
        }
    }
}

@Composable
fun RuleEditScreen(state: UiState, ruleId: String, onBack: () -> Unit) {
    val store = AppContainer.config
    val original = state.snapshot.rules.firstOrNull { it.id == ruleId } ?: run { onBack(); return }
    var name by remember(ruleId) { mutableStateOf(original.name) }
    var priority by remember(ruleId) { mutableStateOf(original.priority.toString()) }
    var keywords by remember(ruleId) { mutableStateOf(original.conditions.filterIsInstance<Condition.TextMatch>().firstOrNull()?.patterns?.joinToString(",") ?: "") }
    var packages: Set<String> by remember(ruleId) {
        mutableStateOf(
            original.conditions.filterIsInstance<Condition.AppPackage>().firstOrNull()?.packages ?: emptySet()
        )
    }
    var strategy by remember(ruleId) { mutableStateOf(original.soundStrategy) }
    var profileId by remember(ruleId) { mutableStateOf(original.actions.filterIsInstance<RuleAction.ReplaceSound>().firstOrNull()?.profileId ?: "sound-normal") }

    Column(
        Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MText("编辑规则", style = MiuixTheme.textStyles.title3)
        MTextField(name, { name = it }, "名称", Modifier.fillMaxWidth())
        MTextField(priority, { priority = it }, "优先级", Modifier.fillMaxWidth())
        MTextField(keywords, { keywords = it }, "关键词（逗号分隔）", Modifier.fillMaxWidth())
        MText("来源应用（已选 ${packages.size}，不勾选=监听全部）", style = MiuixTheme.textStyles.title4)
        AppMultiSelect(
            selected = packages,
            onToggle = { pkg, checked ->
                packages = if (checked) packages + pkg else packages - pkg
            },
            scrollable = false
        )
        MText("声音方案：${state.snapshot.profiles.map { it.label }.joinToString(" / ")}")
        MTextField(profileId, { profileId = it }, "方案 ID", Modifier.fillMaxWidth())
        MText("原生声音策略", style = MiuixTheme.textStyles.title4)
        SoundStrategy.values().forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MCheckbox(checked = strategy == s, onCheckedChange = { if (it) strategy = s })
                MText(when (s) {
                    SoundStrategy.NONE -> "默认（可能重叠）"
                    SoundStrategy.INSTANT_MUTE -> "瞬时抑制（实验性）"
                    SoundStrategy.FULL_TAKEOVER -> "源头静音+全量接管"
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MButton("保存") {
                val conds = mutableListOf<Condition>()
                if (packages.isNotEmpty()) conds += Condition.AppPackage(packages)
                if (keywords.isNotBlank()) conds += Condition.TextMatch(patterns = keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                store?.upsertRule(original.copy(
                    name = name, priority = priority.toIntOrNull() ?: 0,
                    conditions = conds, soundStrategy = strategy,
                    actions = listOf(RuleAction.ReplaceContent("{{title}}", "{{body}}"), RuleAction.ReplaceSound(profileId))
                ))
                state.refresh(); onBack()
            }
            MButton("删除") { store?.deleteRule(ruleId); state.refresh(); onBack() }
        }
    }
}
