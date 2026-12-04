package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.MatchMode
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundStrategy

/** Rule list + editor. Types are mapped to dedicated forms with exhaustive when (compiler-enforced). */
@Composable
fun RuleListScreen(state: UiState) {
    val snap = state.snapshot
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("规则列表（${snap.rules.size}）", style = MaterialTheme.typography.titleMedium)
        snap.rules.sortedByDescending { it.priority }.forEach { rule ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rule.enabled, onCheckedChange = {
                    com.luxxcas.notilab.app.AppContainer.config?.upsertRule(rule.copy(enabled = it)); state.refresh()
                })
                Column(Modifier.weight(1f)) {
                    Text(rule.name, style = MaterialTheme.typography.bodyLarge)
                    Text("优先级 ${rule.priority} · ${rule.conditions.size} 条件 · ${rule.actions.size} 动作", style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { state.editingRuleId = rule.id }) { Text("编辑") }
            }
            Divider()
        }
        Button(onClick = {
            val id = "rule-${System.currentTimeMillis()}"
            com.luxxcas.notilab.app.AppContainer.config?.upsertRule(
                Rule(id = id, name = "新规则", conditions = listOf(Condition.TextMatch(patterns = listOf("关键词"))))
            )
            state.editingRuleId = id
            state.refresh()
        }) { Text("新建规则") }
    }
}

@Composable
fun RuleEditScreen(state: UiState, ruleId: String, onBack: () -> Unit) {
    val store = com.luxxcas.notilab.app.AppContainer.config
    val original = state.snapshot.rules.firstOrNull { it.id == ruleId } ?: run { onBack(); return }
    var name by remember(ruleId) { mutableStateOf(original.name) }
    var priority by remember(ruleId) { mutableStateOf(original.priority.toString()) }
    var keywords by remember(ruleId) { mutableStateOf(original.conditions.filterIsInstance<Condition.TextMatch>().firstOrNull()?.patterns?.joinToString(",") ?: "") }
    var packages by remember(ruleId) { mutableStateOf(original.conditions.filterIsInstance<Condition.AppPackage>().firstOrNull()?.packages?.joinToString(",") ?: "") }
    var strategy by remember(ruleId) { mutableStateOf(original.soundStrategy) }
    var profileId by remember(ruleId) { mutableStateOf(original.actions.filterIsInstance<RuleAction.ReplaceSound>().firstOrNull()?.profileId ?: "sound-normal") }

    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("编辑规则", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, label = { Text("名称") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(priority, { priority = it }, label = { Text("优先级") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(keywords, { keywords = it }, label = { Text("关键词（逗号分隔）") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(packages, { packages = it }, label = { Text("来源包名（逗号分隔，留空=全部）") }, modifier = Modifier.fillMaxWidth())
        Text("声音方案：${state.snapshot.profiles.map { it.label }.joinToString(" / ")}")
        OutlinedTextField(profileId, { profileId = it }, label = { Text("方案 ID") }, modifier = Modifier.fillMaxWidth())
        Text("原生声音策略", style = MaterialTheme.typography.titleSmall)
        SoundStrategy.values().forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = strategy == s, onCheckedChange = { if (it) strategy = s })
                Text(when (s) {
                    SoundStrategy.NONE -> "默认（可能重叠）"
                    SoundStrategy.INSTANT_MUTE -> "瞬时抑制（实验性）"
                    SoundStrategy.FULL_TAKEOVER -> "源头静音+全量接管"
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val conds = mutableListOf<Condition>()
                if (packages.isNotBlank()) conds += Condition.AppPackage(packages.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet())
                if (keywords.isNotBlank()) conds += Condition.TextMatch(patterns = keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                store?.upsertRule(original.copy(
                    name = name, priority = priority.toIntOrNull() ?: 0,
                    conditions = conds, soundStrategy = strategy,
                    actions = listOf(
                        RuleAction.ReplaceContent("{{title}}", "{{body}}"),
                        RuleAction.ReplaceSound(profileId)
                    )
                ))
                state.refresh(); onBack()
            }) { Text("保存") }
            Button(onClick = { store?.deleteRule(ruleId); state.refresh(); onBack() }) { Text("删除") }
        }
    }
}
