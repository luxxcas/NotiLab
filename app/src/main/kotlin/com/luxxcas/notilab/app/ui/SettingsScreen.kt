/**
 * 设置页：权限、主题、转发平台、导入导出、隐私与检查更新。
 */
package com.luxxcas.notilab.app.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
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
import java.net.HttpURLConnection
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
    val wheelHaptic = rememberWheelHaptics(settings.hapticEnabled)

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
    var customDaysEditing by remember { mutableStateOf(false) }
    val customDaysFocus = remember { FocusRequester() }
    var retentionDraft by remember(settings.logRetentionDays) { mutableIntStateOf(settings.logRetentionDays) }
    var customDaysInput by remember { mutableStateOf("") }

    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrDefault("未知").orEmpty()
    }

    /**
     * 只检查最新正式版：GitHub 的 /releases/latest 会自动忽略 prerelease。
     * 如果没有正式版，接口返回 404，这属于正常情况，不当成网络失败。
     */
    fun checkUpdate() {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val request = URL("https://api.github.com/repos/luxxcas/NotiLab/releases/latest").openConnection() as HttpURLConnection
                    request.connectTimeout = 8000
                    request.readTimeout = 8000
                    request.setRequestProperty("User-Agent", "NotiLab-Android")
                    request.setRequestProperty("Accept", "application/vnd.github+json")
                    // 404 表示目前没有正式版，只有测试版；这是预期结果，不是网络错误。
                    if (request.responseCode == 404) {
                        Triple("", "", true)
                    } else {
                        val body = request.inputStream.bufferedReader().use { it.readText() }
                        val release = JSONObject(body)
                        Triple(release.optString("tag_name").orEmpty(), release.optString("body").orEmpty(), false)
                    }
                }
            }
            val (latest, notes, noStableRelease) = result.getOrElse { error ->
                Log.e("NotiLabUpdate", "GitHub release check failed", error)
                Triple("", "", false)
            }
            val current = versionName.trim().removePrefix("v")
            val incoming = latest.trim().removePrefix("v")
            if (incoming.isNotBlank() && incoming != current) {
                updateDialog = latest to notes.ifBlank { "请前往发布页查看更新内容" }
            } else if (noStableRelease) {
                dialog = "检查更新" to "暂无正式版，当前已是最新测试版"
            } else if (incoming.isBlank()) {
                dialog = "检查更新" to "网络无法连接GitHub"
            } else {
                dialog = "检查更新" to "已是最新版本"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val raw = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
            if (raw != null) {
                val result = state.importConfig(raw, pendingImportRules, pendingImportPlatforms, pendingImportCredentials)
                dialog = "导入配置" to if (result.isSuccess) "导入成功" else "导入失败：${result.exceptionOrNull()?.message.orEmpty()}"
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(state.exportData(pendingExportRules, pendingExportPlatforms, pendingExportLogs, pendingExportCredentials)) }
            dialog = "导出" to "已导出到所选位置"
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
                OverlayDropdownPreference(
                    items = listOf("仅规则", "仅平台配置", "规则+平台配置"),
                    selectedIndex = 0,
                    title = "导入",
                    summary = "导入JSON文件，恢复规则、平台配置",
                    onSelectedIndexChange = { index ->
                        haptic()
                        pendingImportRules = index != 1
                        pendingImportPlatforms = index != 0
                        pendingImportCredentials = index != 0
                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                )
                OverlayDropdownPreference(
                    items = listOf("仅规则", "仅平台配置", "规则+平台配置", "通知记录"),
                    selectedIndex = 0,
                    title = "导出",
                    summary = "导出JSON文件，备份规则、平台配置、通知记录",
                    onSelectedIndexChange = { index ->
                        haptic()
                        pendingExportRules = index == 0 || index == 2
                        pendingExportPlatforms = index == 1 || index == 2
                        pendingExportLogs = index == 3
                        pendingExportCredentials = index == 1 || index == 2
                        exportLauncher.launch(
                            when (index) {
                                1 -> "notilab-platforms.json"
                                2 -> "notilab-rules-and-platforms.json"
                                3 -> "notilab-logs.json"
                                else -> "notilab-rules.json"
                            },
                        )
                    },
                )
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
                            "通知使用权可随时在系统设置中关闭。\n\n" +
                            "平台配置会包含密钥信息，注意隐私，避免向陌生人泄露平台密钥。"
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
            startAction = { IconButton(onClick = { haptic(); showRetentionPicker = false }) { SheetCloseIcon() } },
            endAction = {
                IconButton(onClick = {
                    haptic()
                    // 点击 X 天后直接原地进入输入状态，右上角 ✓ 负责确认，不再多弹一层浮窗。
                if (customDaysEditing) {
                        val days = customDaysInput.toIntOrNull()?.coerceIn(1, 3650)
                        if (days != null) {
                            retentionDraft = days
                            state.updateSettings { it.copy(logRetentionDays = days) }
                        }
                        customDaysEditing = false
                    }
                    showRetentionPicker = false
                }) { SheetCheckIcon() }
            },
            onDismissRequest = { showRetentionPicker = false },
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                NumberPickerWithHaptics(
                    value = retentionDraft,
                    onValueChange = { value ->
                        retentionDraft = value
                        state.updateSettings { current -> current.copy(logRetentionDays = value) }
                    },
                    range = 1..30,
                    label = { "$it 天" },
                    enabled = settings.hapticEnabled,
                    modifier = Modifier.fillMaxWidth(),
                )
                // 点击 X 天后直接原地进入输入状态，右上角 ✓ 负责确认，不再多弹一层浮窗。
                if (customDaysEditing) {
                    LaunchedEffect(Unit) { customDaysFocus.requestFocus() }
                    TextField(
                        value = customDaysInput,
                        onValueChange = { customDaysInput = it },
                        label = "自定义天数",
                        modifier = Modifier.fillMaxWidth().focusRequester(customDaysFocus),
                    )
                } else {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "X 天",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic()
                                    customDaysInput = settings.logRetentionDays.toString()
                                    customDaysEditing = true
                                },
                            ),
                    )
                }
                Spacer(Modifier.height(64.dp))
            }
        }
    }

    dialog?.let { (title, summary) ->
        WindowDialog(
            show = true,
            title = title,
            insideMargin = DpSize(16.dp, 16.dp),
            onDismissRequest = { dialog = null },
        ) {
            val dismiss = LocalDismissState.current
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
            } else {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            TextButton(
                text = "知道了",
                onClick = { dismiss?.invoke(); dialog = null },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    updateDialog?.let { (version, notes) ->
        WindowDialog(
            show = true,
            title = "发现新版本 $version",
            summary = notes,
            insideMargin = DpSize(16.dp, 16.dp),
            onDismissRequest = { updateDialog = null },
        ) {
            val dismiss = LocalDismissState.current
            Spacer(Modifier.height(12.dp))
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
            TextButton(
                text = "稍后",
                onClick = { dismiss?.invoke(); updateDialog = null },
                modifier = Modifier.fillMaxWidth(),
            )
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
            start = 12.dp,
            end = 12.dp,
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
        Column(Modifier.padding(horizontal = 4.dp)) {
            MiuixGroup(info.name, insideMargin = PaddingValues(12.dp)) {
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
        WindowDialog(
            show = true,
            title = "测试结果",
            summary = message,
            insideMargin = DpSize(16.dp, 16.dp),
            onDismissRequest = { dialog = null },
        ) {
            val dismiss = LocalDismissState.current
            TextButton(text = "知道了", onClick = { dismiss?.invoke(); dialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}
