package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun LogsScreen(state: AppState, contentPadding: PaddingValues) {
    val logs by state.logs.collectAsState()
    val context = LocalContext.current
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(Unit) { state.refreshLogs() }

    val packages = remember(logs) {
        logs.map { it.packageName }.distinct().sorted()
    }
    val appLabels = remember(packages) {
        packages.associateWith { pkg ->
            runCatching {
                val pm = context.packageManager
                pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
            }.getOrDefault(pkg)
        }
    }

    var appIndex by remember { mutableIntStateOf(0) }
    var days by remember { mutableIntStateOf(7) }
    var showDayPicker by remember { mutableStateOf(false) }
    val appOptions = listOf("全部应用") + packages.map { appLabels[it].orEmpty() }
    val selectedPackage = packages.getOrNull(appIndex - 1)
    val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
    val history = logs.filter {
        it.stage == "通知" && it.at >= cutoff && (selectedPackage == null || it.packageName == selectedPackage)
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MiuixGroup("历史通知") {
                OverlayDropdownPreference(
                    items = appOptions,
                    selectedIndex = appIndex.coerceAtMost(appOptions.lastIndex),
                    title = "应用",
                    onSelectedIndexChange = { appIndex = it },
                )
                ArrowPreference(
                    title = "时间范围",
                    summary = "近 $days 天",
                    onClick = { showDayPicker = true },
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(text = "刷新", onClick = { state.refreshLogs() }, modifier = Modifier.weight(1f))
                    TextButton(text = "清空", onClick = { state.clearLogs() }, modifier = Modifier.weight(1f))
                }
            }
        }

        if (history.isEmpty()) {
            item {
                MiuixGroup("暂无记录") {
                    Text(
                        text = "开启规则后，被监听应用的历史通知会显示在这里。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }

        items(items = history, key = { it.id }) { entry ->
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                val label = appLabels[entry.packageName].orEmpty()
                Text(
                    text = "$label  ·  ${formatter.format(entry.at)}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(6.dp))
                Text(text = entry.title.orEmpty(), style = MiuixTheme.textStyles.headline1)
                val body = entry.text
                if (!body.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = body, style = MiuixTheme.textStyles.body2)
                }
            }
        }
    }

    OverlayBottomSheet(
        show = showDayPicker,
        title = "选择时间范围",
        onDismissRequest = { showDayPicker = false },
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            NumberPicker(
                value = days,
                onValueChange = { days = it },
                range = 1..30,
                label = { "$it 天" },
                wrapAround = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 7, 30).forEach { preset ->
                    TextButton(
                        text = "$preset 天",
                        onClick = { days = preset; showDayPicker = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
