package com.luxxcas.notilab.app.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.notification.capture.DiagLog
import com.luxxcas.notilab.notification.permission.PermissionHelper

@Composable
fun AppsScreen(state: UiState) {
    val ctx = AppContainer.context ?: return
    val apps = remember {
        val pm = ctx.packageManager
        pm.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .filter { it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 && pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { it.packageName to (pm.getApplicationLabel(it)?.toString() ?: it.packageName) }
            .sortedBy { it.second }
    }
    var query by remember { mutableStateOf("") }
    val snap = state.snapshot
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("监听应用（${snap.watchedPackages.size} 已选）", style = MaterialTheme.typography.titleMedium)
        androidx.compose.material3.OutlinedTextField(query, { query = it }, label = { Text("搜索应用名或包名") }, modifier = Modifier.fillMaxWidth())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            apps.filter { query.isBlank() || it.first.contains(query, true) || it.second.contains(query, true) }.forEach { (pkg, label) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = pkg in snap.watchedPackages, onCheckedChange = {
                        val next = if (it) snap.watchedPackages + pkg else snap.watchedPackages - pkg
                        AppContainer.config?.setWatched(next); state.refresh()
                    })
                    Text("$label  ($pkg)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun LogScreen(state: UiState) {
    val lines = DiagLog.all().asReversed()
    Column(Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState())) {
        Text("诊断日志（${lines.size}）", style = MaterialTheme.typography.titleMedium)
        Text("已脱敏：不记录完整通知正文", style = MaterialTheme.typography.bodySmall)
        Divider(Modifier.padding(vertical = 8.dp))
        lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun SettingsScreen(state: UiState, ctx: Context, onGrantNls: () -> Unit, onAutostart: () -> Unit, onChannel: (String) -> Unit, onExport: () -> Unit, onImport: (String) -> Unit) {
    val snap = state.snapshot
    var importText by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("设置与权限", style = MaterialTheme.typography.titleMedium)
        Text("NLS: ${if (PermissionHelper.isNotificationListenerEnabled(ctx)) "已授权" else "未授权"}")
        Text("通知发布: ${if (PermissionHelper.postNotificationsGranted(ctx)) "已授权" else "未授权"}")
        Button(onClick = onGrantNls) { Text("授予通知读取权限") }
        Button(onClick = onAutostart) { Text("应用详情（开启自启动）") }
        Divider()
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = snap.shadowMode, onCheckedChange = { AppContainer.config?.setFlag(shadow = it); state.refresh() })
            Text("影子模式（只记录不改写）")
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = snap.logEnabled, onCheckedChange = { AppContainer.config?.setFlag(log = it); state.refresh() })
            Text("启用诊断日志")
        }
        Divider()
        Text("声音策略（全局默认）", style = MaterialTheme.typography.titleSmall)
        com.luxxcas.notilab.core.model.SoundStrategy.values().forEach { s ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = snap.nativeSoundStrategy == s, onCheckedChange = {
                    if (it) AppContainer.config?.update { it.copy(nativeSoundStrategy = s) }; state.refresh()
                })
                Text(when (s) {
                    com.luxxcas.notilab.core.model.SoundStrategy.NONE -> "默认（原生音可能与替换音重叠）"
                    com.luxxcas.notilab.core.model.SoundStrategy.INSTANT_MUTE -> "瞬时抑制（实验性，需勿扰权限）"
                    com.luxxcas.notilab.core.model.SoundStrategy.FULL_TAKEOVER -> "源头静音+全量接管"
                })
            }
        }
        Text("策略 A 需先把来源 App 的通知声音在系统设置里设为「无」", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { onChannel("notilab_normal") }) { Text("NotiLab 普通方案设置") }
        Divider()
        Button(onClick = onExport) { Text("导出配置（写入诊断日志）") }
        androidx.compose.material3.OutlinedTextField(importText, { importText = it }, label = { Text("粘贴配置 JSON 导入") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { if (importText.isNotBlank()) { onImport(importText); state.refresh() } }) { Text("导入配置") }
    }
}
