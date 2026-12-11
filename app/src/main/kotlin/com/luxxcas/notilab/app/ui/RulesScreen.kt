/**
 * 规则列表页：单张分组卡片承载规则，语义图标 + 开关表达状态，玻璃悬浮按钮新建。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RulesScreen(
    state: AppState,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
    managing: Boolean = false,
    onManagingChange: (Boolean) -> Unit = {},
    onManageActions: (ManageActions?) -> Unit = {},
) {
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .glassAmbient(backdrop)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MiuixGroup(title = "规则（${rules.size}）") {
                    if (rules.isEmpty()) {
                        Text(
                            text = "点右下角加号新建：先选应用，再定命中条件，最后选动作。",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                        )
                    }
                    rules.forEachIndexed { index, rule ->
                        if (index > 0) HorizontalDivider()
                        val target = if (rule.sourcePackages.isEmpty()) {
                            "全部应用"
                        } else {
                            "${rule.sourcePackages.size} 个应用"
                        }
                        val condition = when (val value = rule.condition) {
                            Condition.Always -> "所有通知"
                            is Condition.Keyword -> "关键词「${value.value}」"
                            is Condition.Category -> "指定分类"
                            is Condition.AllOf -> "全部条件"
                            is Condition.AnyOf -> "任一条件"
                        }
                        val summary = if (rule.priority == 0) "$target · $condition" else "$target · $condition · 优先 ${rule.priority}"
                        val icon = @Composable {
                            GlassSymbol(
                                symbol = MiuixIcons.Symbol.Filter,
                                modifier = Modifier.size(20.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (managing) {
                            CheckboxPreference(
                                title = rule.name,
                                summary = summary,
                                checked = rule.id in selectedIds,
                                onCheckedChange = {
                                    haptic()
                                    selectedIds = if (rule.id in selectedIds) selectedIds - rule.id else selectedIds + rule.id
                                },
                                startAction = icon,
                            )
                        } else {
                            ArrowPreference(
                                title = rule.name,
                                summary = summary,
                                onClick = { haptic(); onEdit(rule.id) },
                                startAction = icon,
                                endActions = {
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { haptic(); state.toggleRule(rule.id, it) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        if (!managing) {
            GlassFloatingActionButton(
                onClick = onCreate,
                backdrop = backdrop,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 20.dp),
            ) {
                GlassSymbol(
                    symbol = MiuixIcons.Symbol.Add,
                    contentDescription = "新建规则",
                    modifier = Modifier.size(24.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }
    }

    LaunchedEffect(managing, rules, selectedIds) {
        val allSelected = rules.isNotEmpty() && selectedIds == rules.map { it.id }.toSet()
        onManageActions(
            if (managing) {
                ManageActions(
                    onSelectAll = { selectedIds = if (allSelected) emptySet() else rules.map { it.id }.toSet() },
                    onDelete = {
                        state.deleteRules(selectedIds)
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
