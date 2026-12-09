package com.luxxcas.notilab.app.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardPlatformInfo
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.PlatformForwardConfig
import com.luxxcas.notilab.notification.NotiLabNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.net.URL

private val THEME_MODES = listOf("system", "light", "dark")
private val THEME_LABELS = listOf("跟随系统", "浅色", "深色")
private const val PLATFORM_SUBSCREEN = "platforms"

@Composable
fun SettingsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    subScreen: String? = null,
    onSubScreenChange: (String?) -> Unit = {},
) {
    if (subScreen == PLATFORM_SUBSCREEN) {
        PlatformListScreen(state, contentPadding, onSubScreenChange)
        return
    }
    val platform = ForwardPlatforms.find(subScreen.orEmpty())
    if (platform != null) {
        PlatformConfigScreen(state, contentPadding, platform)
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by state.settings.collectAsState()
    val listenerConnected by state.listenerConnected.collectAsState()
    val forwarding by state.forwarding.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)

    var lifecycleTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lifecycleTick++ }
    val listenerEnabled = remember(lifecycleTick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    val postPermission = remember(lifecycleTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var updateDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showRetentionPicker by remember { mutableStateOf(false) }
    var pendingExportPlatforms by remember { mutableStateOf(true) }
    var pendingImportPlatforms by remember { mutableStateOf(true) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrDefault("未知").orEmpty()
    }

    fun checkUpdate() {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val request = URL("https://api.github.com/repos/luxxcas/NotiLab/releases/latest").openConnection()
                    request.setRequestProperty("User-Agent", "NotiLab-Android")
                    val json = JSONObject(request.getInputStream().bufferedReader().use { it.readText() })
                    json.optString("tag_name").orEmpty() to json.optString("body").orEmpty()
                }
            }
            val (latest, notes) = result.getOrElse { "" to "检查失败，请稍后重试。" }
            val current = versionName.trim().removePrefix("v")
            val incoming = latest.trim().removePrefix("v")
            if (incoming.isNotBlank() && incoming != current) {
                updateDialog = latest to notes.ifBlank { "请前往发布页查看更新内容。" }
            } else {
                dialog = "检查更新" to if (incoming.isBlank()) "检查失败，请稍后重试。" else "已是最新版本。"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val raw = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
            if (raw != null) {
                val result = state.importConfig(raw, pendingImportPlatforms)
                dialog = "导入配置" to if (result.isSuccess) "导入成功。" else "导入失败：${result.exceptionOrNull()?.message.orEmpty()}"
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(state.exportConfig(pendingExportPlatforms)) }
            dialog = "导出" to "已导出到所选位置。"
        }
    }
    val logExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(state.exportLogs()) }
            dialog = "导出通知记录" to "已导出到所选位置。"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
    ) {
        item {
            MiuixGroup("权限中心") {
                ArrowPreference(
                    title = "通知使用权",
                    summary = when {
                        !listenerEnabled -> "未开启 · 点击前往授权（必需）"
                        listenerConnected -> "已开启 · 服务运行中"
                        else -> "已授权但服务未连接 · 点击重新绑定"
                    },
                    onClick = {
                        if (listenerEnabled && !listenerConnected) {
                            NotificationListenerService.requestRebind(
                                ComponentName(context, NotiLabNotificationListenerService::class.java),
                            )
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
                ArrowPreference(
                    title = "通知发送权限",
                    summary = if (postPermission) "已开启" else "未开启 · 点击授权",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                ArrowPreference(
                    title = "后台运行",
                    summary = "接收不稳定时，请允许自启动与后台运行",
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    },
                )
            }
        }

        item {
            MiuixGroup("运行") {
                OverlayDropdownPreference(
                    items = THEME_LABELS,
                    selectedIndex = THEME_MODES.indexOf(settings.themeMode).coerceAtLeast(0),
                    title = "主题",
                    onSelectedIndexChange = { index -> haptic(); state.updateSettings { it.copy(themeMode = THEME_MODES[index]) } },
                )
                SwitchPreference(
                    checked = settings.hapticEnabled,
                    onCheckedChange = { checked -> haptic(); state.updateSettings { it.copy(hapticEnabled = checked) } },
                    title = "操作振动反馈",
                    summary = "所有点击、切换与确认操作都会短促振动",
                )
            }
        }

        item {
            MiuixGroup("通知转发") {
                ArrowPreference(
                    title = "通知转发平台配置",
                    summary = if (forwarding.enabled) "转发已启用" else "转发未启用",
                    onClick = { haptic(); onSubScreenChange(PLATFORM_SUBSCREEN) },
                )
            }
        }

        item {
            MiuixGroup("导入导出") {
                ArrowPreference(title = "导入", summary = "从 JSON 文件恢复规则或平台配置", onClick = {
                    haptic(); showImportDialog = true
                })
                ArrowPreference(title = "导出", summary = "导出规则或通知记录", onClick = {
                    haptic(); showExportDialog = true
                })
                ArrowPreference(title = "通知记录导出", summary = "把历史通知导出为 JSON 文件", onClick = {
                    haptic(); logExportLauncher.launch("notilab-logs.json")
                })
            }
        }

        item {
            MiuixGroup("隐私与关于") {
                ArrowPreference(
                    title = "通知记录保存时间",
                    summary = "最近 ${settings.logRetentionDays} 天",
                    onClick = { haptic(); showRetentionPicker = true },
                )
                ArrowPreference(title = "隐私说明", summary = "通知内容仅在本机处理", onClick = {
                    haptic()
                    dialog = "隐私说明" to (
                        "担心隐私的话，可以关闭本 App 的联网权限，继续纯本地使用：规则改写和通知记录都不需要联网。\n\n" +
                            "不过关闭联网后，转发功能将无法使用。\n\n" +
                            "规则、记录和凭证都保存在本机；通知使用权也可以随时在系统设置中关闭。"
                        )
                })
                ArrowPreference(title = "关于", summary = "github.com/luxxcas/NotiLab", onClick = {
                    haptic()
                    dialog = "关于 NotiLab" to "项目地址：github.com/luxxcas/NotiLab"
                })
                ArrowPreference(title = "检查更新", summary = "当前版本 $versionName · 点击检查", onClick = { haptic(); checkUpdate() })
            }
        }
    }

    if (showRetentionPicker) {
        OverlayBottomSheet(
            show = true,
            title = "通知记录保存时间",
            onDismissRequest = { showRetentionPicker = false },
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                NumberPicker(
                    value = settings.logRetentionDays,
                    onValueChange = { state.updateSettings { current -> current.copy(logRetentionDays = it) } },
                    range = 1..30,
                    label = { "$it 天" },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showImportDialog) {
        WindowDialog(
            show = true,
            title = "导入",
            summary = "选择要导入的内容。凭证不会被导入，请在设置中重新填写。",
            onDismissRequest = { showImportDialog = false },
        ) {
            val dismiss = LocalDismissState.current
            TextButton(
                text = "导入（仅规则）",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingImportPlatforms = false
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                    showImportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "导入（含平台配置）",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingImportPlatforms = true
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                    showImportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (showExportDialog) {
        WindowDialog(
            show = true,
            title = "导出",
            summary = "选择要导出的内容。凭证不会被导出。",
            onDismissRequest = { showExportDialog = false },
        ) {
            val dismiss = LocalDismissState.current
            TextButton(
                text = "导出（仅规则）",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportPlatforms = false
                    exportLauncher.launch("notilab-rules.json")
                    showExportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "导出（含平台配置）",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportPlatforms = true
                    exportLauncher.launch("notilab-rules-and-platforms.json")
                    showExportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    dialog?.let { (title, summary) ->
        WindowDialog(show = true, title = title, summary = summary, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(text = "知道了", onClick = { dismiss?.invoke(); dialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    updateDialog?.let { (version, notes) ->
        WindowDialog(show = true, title = "发现新版本 $version", summary = notes, onDismissRequest = { updateDialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(
                text = "前往下载",
                onClick = {
                    dismiss?.invoke()
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luxxcas/NotiLab/releases/latest"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    updateDialog = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(text = "稍后", onClick = { dismiss?.invoke(); updateDialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PlatformListScreen(
    state: AppState,
    contentPadding: PaddingValues,
    onSubScreenChange: (String?) -> Unit,
) {
    val forwarding by state.forwarding.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
    ) {
        item {
            MiuixGroup("通知转发平台配置") {
                SwitchPreference(
                    checked = forwarding.enabled,
                    onCheckedChange = { checked -> state.updateForwarding { it.copy(enabled = checked) } },
                    title = "启用通知转发",
                    summary = "规则中勾选的平台才会收到通知",
                )
                ForwardPlatforms.all.forEach { info ->
                    val config = forwarding.platforms[info.id]
                    val configured = config?.enabled == true && state.credential(info.id, info.credentialField).isNotBlank()
                    ArrowPreference(
                        title = info.name,
                        summary = if (configured) "已配置" else "点击配置",
                        onClick = { onSubScreenChange(info.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformConfigScreen(
    state: AppState,
    contentPadding: PaddingValues,
    info: ForwardPlatformInfo,
) {
    val forwarding by state.forwarding.collectAsState()
    var credentialInput by remember(info.id) { mutableStateOf(state.credential(info.id, info.credentialField)) }
    var secretInput by remember(info.id) { mutableStateOf(info.secretField?.let { state.credential(info.id, it) }.orEmpty()) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val config = forwarding.platforms[info.id] ?: PlatformForwardConfig()
    var targetInput by remember(info.id, config.target) { mutableStateOf(config.target) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 64.dp,
            start = 16.dp,
            end = 16.dp,
        ),
    ) {
        item {
            MiuixGroup(info.name) {
                SwitchPreference(
                    checked = config.enabled,
                    onCheckedChange = { checked -> state.updatePlatform(info.id) { it.copy(enabled = checked) } },
                    title = "启用此平台",
                    summary = "关闭后规则即使勾选也不会发送",
                )
                TextField(
                    value = credentialInput,
                    onValueChange = { credentialInput = it },
                    label = info.credentialLabel,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = info.credentialHint,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (info.secretField != null) {
                    TextField(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        label = "加签密钥（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val targetLabel = info.targetLabel
                if (targetLabel != null) {
                    TextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = targetLabel,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = info.targetHint.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                if (info.modes.isNotEmpty()) {
                    OverlayDropdownPreference(
                        items = info.modes.map { it.second },
                        selectedIndex = info.modes.indexOfFirst { it.first == config.mode.ifBlank { info.modes.first().first } }.coerceAtLeast(0),
                        title = "发送模式",
                        onSelectedIndexChange = { index ->
                            state.updatePlatform(info.id) { it.copy(mode = info.modes[index].first) }
                        },
                    )
                }
                OverlayDropdownPreference(
                    items = info.contentTypes.map { it.second },
                    selectedIndex = info.contentTypes.indexOfFirst { it.first == config.contentType }.coerceAtLeast(0),
                    title = "内容格式",
                    onSelectedIndexChange = { index ->
                        state.updatePlatform(info.id) { it.copy(contentType = info.contentTypes[index].first) }
                    },
                )
                TextButton(
                    text = "保存并测试发送",
                    onClick = {
                        state.setCredential(info.id, info.credentialField, credentialInput)
                        info.secretField?.let { state.setCredential(info.id, it, secretInput) }
                        state.updatePlatform(info.id) { it.copy(target = targetInput.trim(), enabled = true) }
                        state.testForwarding(info.id) { results ->
                            dialog = results.joinToString("\n") { it.detail }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                Text(
                    text = "凭证仅保存在本机加密存储，不随配置导出。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    dialog?.let { message ->
        WindowDialog(show = true, title = "测试结果", summary = message, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(text = "知道了", onClick = { dismiss?.invoke(); dialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}
