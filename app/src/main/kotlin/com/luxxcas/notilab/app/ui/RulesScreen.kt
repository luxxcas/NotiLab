package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RulesScreen(
    state: AppState,
    contentPadding: PaddingValues,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SmallTitle(
                    text = "规则",
                    insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
                )
                if (selectionMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val allSelected = rules.isNotEmpty() && selectedIds == rules.map { it.id }.toSet()
                        TextButton(
                            text = if (allSelected) "取消全选" else "全选",
                            onClick = {
                                haptic()
                                selectedIds = if (allSelected) emptySet() else rules.map { it.id }.toSet()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "删除",
                            onClick = {
                                haptic()
                                state.deleteRules(selectedIds)
                                selectedIds = emptySet()
                                selectionMode = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "取消",
                            onClick = { haptic(); selectedIds = emptySet(); selectionMode = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "每条规则决定监听谁、命中什么、做什么；未选来源应用即监听全部。",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "管理规则",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                haptic()
                                selectionMode = true
                            },
                        )
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Text(text = "还没有规则", style = MiuixTheme.textStyles.headline1)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "点右下角加号新建一条，先选来源应用，再填关键词。",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            items(items = rules, key = { it.id }) { rule ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                if (selectionMode) {
                    Checkbox(
                        state = if (rule.id in selectedIds) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
                        onClick = {
                            haptic()
                            selectedIds = if (rule.id in selectedIds) selectedIds - rule.id else selectedIds + rule.id
                        },
                    )
                }
                Card(
                        modifier = Modifier.weight(1f),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.name,
                                style = MiuixTheme.textStyles.headline1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildString {
                                    append(if (rule.sourcePackages.isEmpty()) "全部应用" else "${rule.sourcePackages.size} 个应用")
                                    append(" · ")
                                    append(
                                        when (val c = rule.condition) {
                                            Condition.Always -> "全部通知"
                                            is Condition.Keyword -> "关键词「${c.value}」"
                                            is Condition.Category -> "分类条件"
                                            is Condition.AllOf -> "全部条件"
                                            is Condition.AnyOf -> "任一条件"
                                        },
                                    )
                                    append(" · 优先级 ${rule.priority}")
                                },
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { haptic(); state.toggleRule(rule.id, it) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(text = "编辑", onClick = { haptic(); onEdit(rule.id) }, modifier = Modifier.weight(1f))
                        TextButton(text = "复制", onClick = { haptic(); state.duplicateRule(rule.id) }, modifier = Modifier.weight(1f))
                        TextButton(
                            text = "删除",
                            onClick = { haptic(); state.deleteRule(rule.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                }
            }
        }

        if (!selectionMode) {
        FloatingActionButton(
            onClick = onCreate,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 20.dp),
        ) {
            Image(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                contentDescription = "新建规则",
            )
        }
        }
    }
}
