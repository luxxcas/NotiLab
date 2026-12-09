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
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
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
    var matchedIndex by remember { mutableIntStateOf(0) }
    var days by remember { mutableIntStateOf(7) }
    var showDayPicker by remember { mutableStateOf(false) }
    val appOptions = listOf("全部应用") + packages.map { appLabels[it].orEmpty() }
    val selectedPackage = packages.getOrNull(appIndex - 1)
    val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
    val history = logs.filter {
        it.stage == "通知" &&
            it.at >= cutoff &&
            (selectedPackage == null || it.packageName == selectedPackage) &&
            (matchedIndex == 0 || (matchedIndex == 1) == it.matched)
    }
    val appMenu = DropdownEntry(
        items = appOptions.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == appIndex, onClick = { appIndex = index })
        },
    )
    val matchedMenu = DropdownEntry(
        items = listOf("全部", "是", "否").mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == matchedIndex, onClick = { matchedIndex = index })
        },
    )
    val rangeMenu = DropdownEntry(
        items = listOf(DropdownItem(text = "选择天数", selected = true, onClick = { showDayPicker = true })),
    )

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
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverlayDropdownMenu(
                    title = "应用",
                    summary = appOptions.getOrNull(appIndex).orEmpty(),
                    entry = appMenu,
                    modifier = Modifier.weight(1f),
                )
                OverlayDropdownMenu(
                    title = "范围",
                    summary = "近 $days 天",
                    entry = rangeMenu,
                    modifier = Modifier.weight(1f),
                )
                OverlayDropdownMenu(
                    title = "命中",
                    summary = listOf("全部", "是", "否")[matchedIndex],
                    entry = matchedMenu,
                    modifier = Modifier.weight(1f),
                )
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
            Spacer(Modifier.height(32.dp))
        }
    }
}
