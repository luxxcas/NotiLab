package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.NotificationEvent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun LogsScreen(state: AppState, contentPadding: PaddingValues) {
    val logs by state.logs.collectAsState()
    val rules by state.rules.collectAsState()
    val lastTest by state.lastTest.collectAsState()
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    LaunchedEffect(Unit) { state.refreshLogs() }

    val stageFilters = listOf("全部", "命中", "抑制", "替换", "转发")
    var stageFilter by remember { mutableIntStateOf(0) }
    val visibleLogs = logs.filter { entry ->
        when (stageFilters[stageFilter]) {
            "命中" -> entry.stage == "命中"
            "抑制" -> entry.stage.contains("抑制")
            "替换" -> entry.stage.contains("替换")
            "转发" -> entry.stage.contains("转发")
            else -> true
        }
    }

    var packageName by remember { mutableStateOf("com.example.app") }
    var title by remember { mutableStateOf("示例标题") }
    var text by remember { mutableStateOf("hello world") }
    var category by remember { mutableStateOf("msg") }
    var selectedRule by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SmallTitle(text = "命中日志")
            Text(
                text = "命中 → 瞬时抑制 → 替换成功。异常时保留原通知并记录失败降级。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            OverlayDropdownPreference(
                items = stageFilters,
                selectedIndex = stageFilter,
                title = "阶段筛选",
                onSelectedIndexChange = { stageFilter = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(text = "刷新", onClick = { state.refreshLogs() }, modifier = Modifier.weight(1f))
                TextButton(text = "清空", onClick = { state.clearLogs() }, modifier = Modifier.weight(1f))
            }
        }

        item {
            SmallTitle(text = "规则测试器")
            Card(modifier = Modifier.fillMaxWidth()) {
                if (rules.isEmpty()) {
                    Text(text = "还没有可测试的规则", style = MiuixTheme.textStyles.body2)
                } else {
                    OverlayDropdownPreference(
                        items = rules.map { it.name },
                        selectedIndex = selectedRule.coerceAtMost(rules.lastIndex),
                        title = "选择规则",
                        onSelectedIndexChange = { selectedRule = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "标题示例",
                        onClick = {
                            packageName = "com.luxxcas.notilabdemo"
                            title = "微信消息 · NotiLabTest"
                            text = "你有一条新消息"
                            category = "msg"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "正文示例",
                        onClick = {
                            packageName = "com.luxxcas.notilabdemo"
                            title = "微信消息"
                            text = "张三：NotiLabTest，晚上一起吃饭？"
                            category = "msg"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "分类示例",
                        onClick = {
                            packageName = "com.luxxcas.notilabdemo"
                            title = "系统提醒"
                            text = "NotiLabTest"
                            category = "msg,alert"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextField(value = packageName, onValueChange = { packageName = it }, label = "来源包名", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = title, onValueChange = { title = it }, label = "通知标题", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = text, onValueChange = { text = it }, label = "通知正文", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = category, onValueChange = { category = it }, label = "通知分类（逗号分隔）", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextButton(text = "运行测试", onClick = {
                    val rule = rules.getOrNull(selectedRule.coerceAtMost(rules.lastIndex)) ?: return@TextButton
                    val sample = NotificationEvent(
                        key = "test|$packageName|0",
                        packageName = packageName,
                        id = 0,
                        tag = null,
                        title = title,
                        text = text,
                        subText = null,
                        bigText = null,
                        category = category.trim().takeIf { it.isNotBlank() },
                        isOngoing = false,
                        isGroupSummary = false,
                        postedAt = System.currentTimeMillis(),
                    )
                    state.testRule(rule, sample)
                }, modifier = Modifier.fillMaxWidth())
                lastTest?.let { result ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (result.matched) {
                            "命中：${result.rule?.name}\n${result.reasons.joinToString(" · ")}"
                        } else {
                            "未命中：${result.reasons.joinToString(" · ")}"
                        },
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
        }

        if (visibleLogs.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "暂无记录", style = MiuixTheme.textStyles.headline1)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "开启规则后，命中与替换过程会显示在这里。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        items(items = visibleLogs, key = { it.id }) { entry ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(text = "${formatter.format(entry.at)}  ·  ${entry.stage}", style = MiuixTheme.textStyles.headline1)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(entry.packageName.ifBlank { "NotiLab" })
                        entry.ruleName?.let { append("  ·  $it") }
                        append("\n")
                        append(entry.detail)
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
