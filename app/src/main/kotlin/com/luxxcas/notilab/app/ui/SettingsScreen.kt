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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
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
    var pendingExportRules by remember { mutableStateOf(true) }
    var pendingExportPlatforms by remember { mutableStateOf(true) }
    var pendingExportLogs by remember { mutableStateOf(false) }
    var pendingImportRules by remember { mutableStateOf(true) }
    var pendingImportPlatforms by remember { mutableStateOf(true) }
    var pendingImportCredentials by remember { mutableStateOf(false) }
    var pendingExportCredentials by remember { mutableStateOf(false) }
    var showCustomDaysDialog by remember { mutableStateOf(false) }
    var retentionDraft by remember(settings.logRetentionDays) { mutableIntStateOf(settings.logRetentionDays) }
    var customDaysInput by remember { mutableStateOf("") }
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
                val result = state.importConfig(raw, pendingImportRules, pendingImportPlatforms, pendingImportCredentials)
                dialog = "导入配置" to if (result.isSuccess) "导入成功。" else "导入失败：${result.exceptionOrNull()?.message.orEmpty()}"
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(state.exportData(pendingExportRules, pendingExportPlatforms, pendingExportLogs, pendingExportCredentials)) }
            dialog = "导出" to "已导出到所选位置。"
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
                        haptic()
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
                        haptic()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                ArrowPreference(
                    title = "后台运行",
                    summary = "接收不稳定时，请允许自启动与后台运行",
                    onClick = {
                        haptic()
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
                ExpandableActionRow(title = "导入", summary = "导入JSON文件，恢复规则、平台配置", onClick = {
                    haptic(); showImportDialog = true
                })
                ExpandableActionRow(title = "导出", summary = "导出JSON文件，备份规则、平台配置、通知记录", onClick = {
                    haptic(); showExportDialog = true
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
                        "NotiLab 仅在本机读取和处理通知内容，用于按规则改写通知。规则、记录及平台配置均保存在本机。\n\n" +
                            "如需限制联网，可关闭本应用的联网权限并继续使用本地功能；关闭联网后，通知转发不可用。\n\n" +
                            "通知使用权可随时在系统设置中关闭。"
                        )
                })
                ArrowPreference(title = "关于", summary = "github.com/luxxcas/NotiLab", onClick = {
                    haptic()
                    dialog = "关于 NotiLab" to "github.com/luxxcas/NotiLab"
                })
                ArrowPreference(title = "检查更新", summary = "当前版本 $versionName · 点击检查", onClick = { haptic(); checkUpdate() })
            }
        }
    }

    if (showRetentionPicker) {
        OverlayBottomSheet(
            show = true,
            title = "通知记录保存时间",
            startAction = { IconButton(onClick = { haptic(); showRetentionPicker = false }) { SheetCloseIcon() } },
            endAction = { IconButton(onClick = { haptic(); showRetentionPicker = false }) { SheetCheckIcon() } },
            onDismissRequest = { showRetentionPicker = false },
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                NumberPicker(
                    value = retentionDraft,
                    onValueChange = { value ->
                        haptic()
                        retentionDraft = value
                        state.updateSettings { current -> current.copy(logRetentionDays = value) }
                    },
                    range = 1..30,
                    label = { "$it 天" },
                    modifier = Modifier.fillMaxWidth(),
                )
                PlainTextAction(
                    text = "X天（自定义）",
                    onClick = {
                        haptic()
                        customDaysInput = settings.logRetentionDays.toString()
                        showCustomDaysDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(64.dp))
            }
        }
    }

    if (showCustomDaysDialog) {
        WindowDialog(
            show = true,
            title = "自定义保存天数",
            summary = "请输入 1 到 3650 之间的天数。",
            onDismissRequest = { showCustomDaysDialog = false },
        ) {
            val dismiss = LocalDismissState.current
            TextField(
                value = customDaysInput,
                onValueChange = { customDaysInput = it },
                label = "天数",
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "确定",
                onClick = {
                    haptic()
                    val days = customDaysInput.toIntOrNull()?.coerceIn(1, 3650)
                    if (days != null) {
                        retentionDraft = days
                        state.updateSettings { it.copy(logRetentionDays = days) }
                    }
                    dismiss?.invoke()
                    showCustomDaysDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showImportDialog) {
        WindowDialog(
            show = true,
            title = "导入",
            summary = "导入JSON文件，恢复规则、平台配置",
            onDismissRequest = { showImportDialog = false },
        ) {
            val dismiss = LocalDismissState.current
            Text(
                text = "转发平台配置可能包含密钥信息，注意隐私，避免向陌生人泄露平台密钥！",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            TextButton(
                text = "仅规则",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingImportRules = true; pendingImportPlatforms = false; pendingImportCredentials = false
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                    showImportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "仅平台配置",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingImportRules = false; pendingImportPlatforms = true; pendingImportCredentials = true
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                    showImportDialog = false
                },
            )
            TextButton(
                text = "规则+平台配置",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingImportRules = true; pendingImportPlatforms = true; pendingImportCredentials = true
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
            summary = "导出JSON文件，备份规则、平台配置、通知记录",
            onDismissRequest = { showExportDialog = false },
        ) {
            val dismiss = LocalDismissState.current
            Text(
                text = "转发平台配置可能包含密钥信息，注意隐私，避免向陌生人泄露平台密钥！",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            TextButton(
                text = "仅规则",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportRules = true; pendingExportPlatforms = false; pendingExportLogs = false; pendingExportCredentials = false
                    exportLauncher.launch("notilab-rules.json")
                    showExportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "仅平台配置",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportRules = false; pendingExportPlatforms = true; pendingExportLogs = false; pendingExportCredentials = true
                    exportLauncher.launch("notilab-platforms.json")
                    showExportDialog = false
                },
            )
            TextButton(
                text = "规则+平台配置",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportRules = true; pendingExportPlatforms = true; pendingExportLogs = false; pendingExportCredentials = true
                    exportLauncher.launch("notilab-rules-and-platforms.json")
                    showExportDialog = false
                },
            )
            TextButton(
                text = "通知记录",
                onClick = {
                    haptic(); dismiss?.invoke(); pendingExportRules = false; pendingExportPlatforms = false; pendingExportLogs = true; pendingExportCredentials = false
                    exportLauncher.launch("notilab-logs.json")
                    showExportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    dialog?.let { (title, summary) ->
        WindowDialog(show = true, title = title, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            if (title == "关于 NotiLab") {
                PlainTextAction(
                    text = summary,
                    onClick = {
                        haptic()
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luxxcas/NotiLab"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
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
private fun ExpandableActionRow(title: String, summary: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MiuixTheme.textStyles.headline1)
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(text = "⌄", style = MiuixTheme.textStyles.headline1, color = MiuixTheme.colorScheme.primary)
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
    var selectedPlatform by remember { mutableStateOf<ForwardPlatformInfo?>(null) }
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
                        onClick = { selectedPlatform = info },
                    )
                }
            }
        }
    }
    selectedPlatform?.let { info ->
        PlatformConfigSheet(state = state, info = info, onDismiss = { selectedPlatform = null })
    }
}

@Composable
private fun PlatformConfigSheet(
    state: AppState,
    info: ForwardPlatformInfo,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val forwarding by state.forwarding.collectAsState()
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    var credentialInput by remember(info.id) { mutableStateOf(state.credential(info.id, info.credentialField)) }
    var secretInput by remember(info.id) { mutableStateOf(info.secretField?.let { state.credential(info.id, it) }.orEmpty()) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val config = forwarding.platforms[info.id] ?: PlatformForwardConfig()
    var targetInput by remember(info.id, config.target) { mutableStateOf(config.target) }

    OverlayBottomSheet(
        show = true,
        title = info.name,
        startAction = {
            IconButton(onClick = { haptic(); onDismiss() }) { SheetCloseIcon() }
        },
        endAction = {
            IconButton(onClick = {
                haptic()
                state.setCredential(info.id, info.credentialField, credentialInput)
                info.secretField?.let { state.setCredential(info.id, it, secretInput) }
                state.updatePlatform(info.id) { it.copy(target = targetInput.trim(), enabled = true) }
                onDismiss()
            }) { SheetCheckIcon() }
        },
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            MiuixGroup(info.name, insideMargin = PaddingValues(16.dp)) {
                SwitchPreference(
                    checked = config.enabled,
                    onCheckedChange = { checked -> haptic(); state.updatePlatform(info.id) { it.copy(enabled = checked) } },
                    title = "启用此平台",
                    summary = "关闭后规则即使勾选也不会发送",
                )
                TextField(value = credentialInput, onValueChange = { credentialInput = it }, label = info.credentialLabel, modifier = Modifier.fillMaxWidth())
                Text(
                    text = info.credentialHint,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (info.secretField != null) {
                    TextField(value = secretInput, onValueChange = { secretInput = it }, label = "加签密钥（可选）", modifier = Modifier.fillMaxWidth())
                }
                val targetLabel = info.targetLabel
                if (targetLabel != null) {
                    TextField(value = targetInput, onValueChange = { targetInput = it }, label = targetLabel, modifier = Modifier.fillMaxWidth())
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
                        onSelectedIndexChange = { index -> haptic(); state.updatePlatform(info.id) { it.copy(mode = info.modes[index].first) } },
                    )
                }
                OverlayDropdownPreference(
                    items = info.contentTypes.map { it.second },
                    selectedIndex = info.contentTypes.indexOfFirst { it.first == config.contentType }.coerceAtLeast(0),
                    title = "内容格式",
                    onSelectedIndexChange = { index -> haptic(); state.updatePlatform(info.id) { it.copy(contentType = info.contentTypes[index].first) } },
                )
                TextButton(
                    text = "保存并测试发送",
                    onClick = {
                        haptic()
                        state.setCredential(info.id, info.credentialField, credentialInput)
                        info.secretField?.let { state.setCredential(info.id, it, secretInput) }
                        state.updatePlatform(info.id) { it.copy(target = targetInput.trim(), enabled = true) }
                        state.testForwarding(info.id) { results -> dialog = results.joinToString("\n") { it.detail } }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(64.dp))
        }
    }

    dialog?.let { message ->
        WindowDialog(show = true, title = "测试结果", summary = message, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(text = "知道了", onClick = { dismiss?.invoke(); dialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}
