package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Locale

private fun friendlyDetail(detail: String): String = when {
    detail.startsWith("cancelNotification(") -> "已取消原通知"
    detail.startsWith("channel=") -> "规则渠道：${detail.removePrefix("channel=").take(8)}…"
    detail.startsWith("matched:") -> "已匹配规则"
    detail.startsWith("shadow:") -> "仅记录，未改动通知"
    else -> detail
}

@Composable
private fun formFieldColors() = TextFieldDefaults.textFieldColors(
    backgroundColor = MiuixTheme.colorScheme.surface,
)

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
            MiuixGroup("命中日志", cardColor = MiuixTheme.colorScheme.surfaceContainer) {
                Text(
                    text = "命中 → 瞬时抑制 → 替换成功；异常时保留原通知并记录失败降级。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                OverlayDropdownPreference(
                    items = stageFilters,
                    selectedIndex = stageFilter,
                    title = "阶段筛选",
                    onSelectedIndexChange = { stageFilter = it },
                )
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface), text = "刷新", onClick = { state.refreshLogs() }, modifier = Modifier.weight(1f))
                    TextButton(colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface), text = "清空", onClick = { state.clearLogs() }, modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            MiuixGroup("规则测试器", cardColor = MiuixTheme.colorScheme.surfaceContainer) {
                if (rules.isEmpty()) {
                    Text(
                        text = "还没有可测试的规则，请先到规则页新建。",
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                } else {
                    OverlayDropdownPreference(
                        items = rules.map { it.name },
                        selectedIndex = selectedRule.coerceAtMost(rules.lastIndex),
                        title = "选择规则",
                        onSelectedIndexChange = { selectedRule = it },
                    )
                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "示例",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface),
                            text = "标题",
                            onClick = {
                                packageName = "com.luxxcas.notilabdemo"
                                title = "微信消息 · NotiLabTest"
                                text = "你有一条新消息"
                                category = "msg"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface),
                            text = "正文",
                            onClick = {
                                packageName = "com.luxxcas.notilabdemo"
                                title = "微信消息"
                                text = "张三：NotiLabTest，晚上一起吃饭？"
                                category = "msg"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface),
                            text = "分类",
                            onClick = {
                                packageName = "com.luxxcas.notilabdemo"
                                title = "系统提醒"
                                text = "NotiLabTest"
                                category = "msg,alert"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TextField(value = packageName, onValueChange = { packageName = it }, label = "来源包名", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    TextField(value = title, onValueChange = { title = it }, label = "通知标题", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    TextField(value = text, onValueChange = { text = it }, label = "通知正文", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    TextField(value = category, onValueChange = { category = it }, label = "通知分类（逗号分隔）", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    TextButton(colors = ButtonDefaults.textButtonColors(color = MiuixTheme.colorScheme.surface, textColor = MiuixTheme.colorScheme.onSurface), text = "运行测试", onClick = {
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
                        Spacer(Modifier.height(12.dp))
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
        }

        if (visibleLogs.isEmpty()) {
            item {
                MiuixGroup("暂无记录", cardColor = MiuixTheme.colorScheme.surfaceContainer) {
                    Text(
                        text = "开启规则后，命中与替换过程会显示在这里。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }

        items(items = visibleLogs, key = { it.id }) { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MiuixTheme.colorScheme.dividerLine, RoundedCornerShape(16.dp)),
                insideMargin = PaddingValues(16.dp),
                colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surface),
            ) {
                val stageColor = when {
                    entry.stage.contains("失败") -> MiuixTheme.colorScheme.error
                    entry.stage.contains("转发") -> MiuixTheme.colorScheme.primary
                    entry.stage.contains("抑制") -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else -> MiuixTheme.colorScheme.onSurface
                }
                Text(text = "${formatter.format(entry.at)}  ·  ${entry.stage}", style = MiuixTheme.textStyles.headline1, color = stageColor)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append(entry.packageName.ifBlank { "NotiLab" })
                        entry.ruleName?.let { append("  ·  $it") }
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = friendlyDetail(entry.detail),
                    style = MiuixTheme.textStyles.body2,
                )
            }
        }
    }
}
