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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.core.model.SoundStrategy
import com.luxxcas.notilab.notification.capture.DiagLog
import com.luxxcas.notilab.notification.permission.PermissionHelper
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
        MText("监听应用（${snap.watchedPackages.size} 已选）", style = MiuixTheme.textStyles.title3)
        MTextField(query, { query = it }, "搜索应用名或包名", Modifier.fillMaxWidth())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            apps.filter { query.isBlank() || it.first.contains(query, true) || it.second.contains(query, true) }.forEach { (pkg, label) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MCheckbox(checked = pkg in snap.watchedPackages, onCheckedChange = {
                        val next = if (it) snap.watchedPackages + pkg else snap.watchedPackages - pkg
                        AppContainer.config?.setWatched(next); state.refresh()
                    })
                    MText("$label  ($pkg)", style = MiuixTheme.textStyles.body2)
                }
            }
        }
    }
}

@Composable
fun LogScreen(state: UiState) {
    val lines = DiagLog.all().asReversed()
    Column(Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState())) {
        MText("诊断日志（${lines.size}）", style = MiuixTheme.textStyles.title3)
        MText("已脱敏：不记录完整通知正文", style = MiuixTheme.textStyles.body2)
        HorizontalDivider()
        lines.forEach { MText(it, style = MiuixTheme.textStyles.body2) }
    }
}

@Composable
fun SettingsScreen(
    state: UiState, ctx: Context,
    onGrantNls: () -> Unit, onAutostart: () -> Unit, onChannel: (String) -> Unit,
    onExport: () -> Unit, onImport: (String) -> Unit
) {
    val snap = state.snapshot
    var importText by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MText("设置与权限", style = MiuixTheme.textStyles.title3)
        MText("NLS: ${if (PermissionHelper.isNotificationListenerEnabled(ctx)) "已授权" else "未授权"}")
        MText("通知发布: ${if (PermissionHelper.postNotificationsGranted(ctx)) "已授权" else "未授权"}")
        MButton("授予通知读取权限") { onGrantNls() }
        MButton("应用详情（开启自启动）") { onAutostart() }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            MCheckbox(checked = snap.shadowMode, onCheckedChange = { AppContainer.config?.setFlag(shadow = it); state.refresh() })
            MText("影子模式（只记录不改写）")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MCheckbox(checked = snap.logEnabled, onCheckedChange = { AppContainer.config?.setFlag(log = it); state.refresh() })
            MText("启用诊断日志")
        }
        HorizontalDivider()
        MText("声音策略（全局默认）", style = MiuixTheme.textStyles.title4)
        SoundStrategy.values().forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MCheckbox(checked = snap.nativeSoundStrategy == s, onCheckedChange = {
                    if (it) AppContainer.config?.update { cur -> cur.copy(nativeSoundStrategy = s) }; state.refresh()
                })
                MText(when (s) {
                    SoundStrategy.NONE -> "默认（原生音可能与替换音重叠）"
                    SoundStrategy.INSTANT_MUTE -> "瞬时抑制（实验性，需勿扰权限）"
                    SoundStrategy.FULL_TAKEOVER -> "源头静音+全量接管"
                })
            }
        }
        MText("策略 A 需先把来源 App 的通知声音在系统设置里设为「无」", style = MiuixTheme.textStyles.body2)
        MButton("NotiLab 普通方案设置") { onChannel("notilab_normal") }
        HorizontalDivider()
        MButton("导出配置（写入诊断日志）") { onExport() }
        MTextField(importText, { importText = it }, "粘贴配置 JSON 导入", Modifier.fillMaxWidth())
        MButton("导入配置") { if (importText.isNotBlank()) { onImport(importText); state.refresh() } }
    }
}
