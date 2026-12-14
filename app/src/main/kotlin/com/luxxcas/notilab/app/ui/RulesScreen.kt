/**
 * 规则列表页：每条规则独立圆矩形卡片，新建入口只在顶栏。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.Condition
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RulesScreen(
    state: AppState,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    listState: LazyListState,
    backdrop: LayerBackdrop,
    onEdit: (String) -> Unit,
    managing: Boolean = false,
    onManagingChange: (Boolean) -> Unit = {},
    onManageActions: (ManageActions?) -> Unit = {},
) {
    val rules by state.rules.collectAsState()
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .glassAmbient(backdrop)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + AppLayout.ListBottom,
        ),
    ) {
        item {
            SectionTitle("规则（${rules.size}）")
        }
        if (rules.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal)) {
                    Text(
                        text = "点右上角加号新建：先选应用，再定命中条件，最后选动作。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(AppLayout.SpacingLarge),
                    )
                }
                Spacer(Modifier.height(AppLayout.CardSpacing))
            }
        }
        items(items = rules, key = { it.id }) { rule ->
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
            Card(modifier = Modifier.fillMaxWidth().padding(horizontal = AppLayout.ScreenHorizontal)) {
                if (managing) {
                    CheckboxPreference(
                        title = rule.name,
                        summary = summary,
                        checked = rule.id in selectedIds,
                        onCheckedChange = {
                            haptic()
                            selectedIds = if (rule.id in selectedIds) selectedIds - rule.id else selectedIds + rule.id
                        },
                        checkboxLocation = CheckboxLocation.End,
                    )
                } else {
                    ArrowPreference(
                        title = rule.name,
                        summary = summary,
                        onClick = { haptic(); onEdit(rule.id) },
                        endActions = {
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { haptic(); state.toggleRule(rule.id, it) },
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(AppLayout.CardSpacing))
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
