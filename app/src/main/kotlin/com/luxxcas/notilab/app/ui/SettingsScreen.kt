/**
 * 设置页：权限、外观、转发入口、数据管理与关于；浮层统一由 show 状态驱动。
 */
package com.luxxcas.notilab.app.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.luxxcas.notilab.R
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.notification.NotiLabNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.HttpURLConnection
import java.net.URL

private val THEME_MODES = listOf("system", "light", "dark")
private val THEME_LABELS = listOf("跟随系统", "浅色", "深色")

@Composable
fun SettingsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    listState: LazyListState,
    backdrop: LayerBackdrop,
    onOpenForwarding: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by state.settings.collectAsState()
    val logs by state.logs.collectAsState()
    val listenerConnected by state.listenerConnected.collectAsState()
    val forwarding by state.forwarding.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val systemHaptic = LocalSystemHapticFeedback.current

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
    var pendingRetentionDays by remember { mutableIntStateOf(0) }
    var showRewardSheet by remember { mutableStateOf(false) }
    var showOpenHomeDialog by remember { mutableStateOf(false) }
    var pendingExportRules by remember { mutableStateOf(true) }
    var pendingExportPlatforms by remember { mutableStateOf(true) }
    var pendingExportLogs by remember { mutableStateOf(false) }
    var pendingImportRules by remember { mutableStateOf(true) }
    var pendingImportPlatforms by remember { mutableStateOf(true) }
    var pendingImportCredentials by remember { mutableStateOf(false) }
    var pendingExportCredentials by remember { mutableStateOf(false) }
    val xDays = settings.customRetentionDays
    var retentionDraft by remember(settings.logRetentionDays) { mutableIntStateOf(settings.logRetentionDays) }
    var retentionWheelValue by remember(settings.logRetentionDays) {
        mutableIntStateOf(if (settings.logRetentionDays <= 30) settings.logRetentionDays else 31)
    }
    var customDaysInput by remember(showRetentionPicker, xDays) { mutableStateOf(xDays.toString()) }
    var showInvalidHint by remember(showRetentionPicker) { mutableStateOf(false) }
    var inputEpoch by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    val customDaysState = rememberMiuixTextFieldState(showRetentionPicker to inputEpoch, customDaysInput) { text ->
        customDaysInput = text
        val days = text.toIntOrNull()
        if (days != null && days in 31..365) {
            retentionWheelValue = 31
            retentionDraft = days
            showInvalidHint = false
        } else if (text.isNotBlank()) {
            showInvalidHint = true
        }
    }
    val customDaysValue = customDaysInput.toIntOrNull()
    val showCustomDaysError = showInvalidHint

    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrDefault("未知").orEmpty()
    }

    fun checkUpdate() {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val request = URL("https://api.github.com/repos/luxxcas/NotiLab/releases/latest").openConnection() as HttpURLConnection
                    request.connectTimeout = 8000
                    request.readTimeout = 8000
                    request.setRequestProperty("User-Agent", "NotiLab-Android")
                    request.setRequestProperty("Accept", "application/vnd.github+json")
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
                dialog = "检查更新" to "网络无法连接 GitHub"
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
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer ->
                writer.write(state.exportData(pendingExportRules, pendingExportPlatforms, pendingExportLogs, pendingExportCredentials))
            }
            dialog = "导出" to "已导出到所选位置"
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().glassAmbient(backdrop).nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + AppLayout.ListBottom,
            start = AppLayout.ScreenHorizontal,
            end = AppLayout.ScreenHorizontal,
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
                    title = "后台保持运行",
                    summary = "务必设置允许自启、省电策略无限制等",
                    onClick = {
                        haptic()
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )
            }
        }

        item {
            MiuixGroup("外观与反馈") {
                GlassDropdownPreference(
                    items = THEME_LABELS,
                    selectedIndex = THEME_MODES.indexOf(settings.themeMode).coerceAtLeast(0),
                    title = "主题",
                    backdrop = backdrop,
                    onSelectedIndexChange = { index -> haptic(); state.updateSettings { it.copy(themeMode = THEME_MODES[index]) } },
                )
                SwitchPreference(
                    checked = settings.hapticEnabled,
                    onCheckedChange = { checked ->
                        state.updateSettings { it.copy(hapticEnabled = checked) }
                        if (checked) systemHaptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    },
                    title = "操作振动反馈",
                    summary = "点击、切换与确认时提供短促振动",
                )
            }
        }

        item {
            MiuixGroup("通知转发") {
                ArrowPreference(
                    title = "转发平台配置",
                    summary = if (forwarding.enabled) "转发已启用 · 点击管理" else "转发未启用 · 点击配置",
                    onClick = { haptic(); onOpenForwarding() },
                )
            }
        }

        item {
            MiuixGroup("数据管理") {
                GlassDropdownPreference(
                    items = listOf("仅规则", "仅平台配置", "规则+平台配置"),
                    selectedIndex = 0,
                    title = "导入",
                    summary = "从 JSON 文件恢复规则与平台配置",
                    backdrop = backdrop,
                    onSelectedIndexChange = { index ->
                        haptic()
                        pendingImportRules = index != 1
                        pendingImportPlatforms = index != 0
                        pendingImportCredentials = index != 0
                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                )
                GlassDropdownPreference(
                    items = listOf("仅规则", "仅平台配置", "规则+平台配置", "通知记录"),
                    selectedIndex = 0,
                    title = "导出",
                    summary = "备份规则、平台配置或通知记录",
                    backdrop = backdrop,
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
                ArrowPreference(
                    title = "通知记录保存时间",
                    summary = "最近 ${settings.logRetentionDays} 天",
                    onClick = { haptic(); showRetentionPicker = true },
                )
            }
        }

        item {
            MiuixGroup("关于") {
                ArrowPreference(
                    title = "隐私说明",
                    summary = "通知内容仅在本机处理",
                    onClick = {
                        haptic()
                        dialog = "隐私说明" to PRIVACY_SUMMARY
                    },
                )
                ArrowPreference(
                    title = "项目主页",
                    summary = "github.com/luxxcas/NotiLab",
                    onClick = { haptic(); showOpenHomeDialog = true },
                )
                ArrowPreference(
                    title = "检查更新",
                    summary = "当前版本 $versionName · 点击检查",
                    onClick = { haptic(); checkUpdate() },
                )
                ArrowPreference(
                    title = "给作者打Call",
                    bottomAction = { RewardHint() },
                    onClick = { haptic(); showRewardSheet = true },
                    holdDownState = showRewardSheet,
                )
            }
        }
    }

    // 关闭/确认前先 clearFocus，避免输入法在浮层退场瞬间闪烁。
    GlassBottomSheet(
        show = showRetentionPicker,
        onDismissRequest = { focusManager.clearFocus(); showRetentionPicker = false },
        backdrop = backdrop,
        progressiveBlur = true,
        title = "通知记录保存时间",
        startAction = { GlassIconButton(onClick = { haptic(); focusManager.clearFocus(); showRetentionPicker = false }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = {
            GlassIconButton(onClick = {
                haptic()
                val customDays = customDaysValue?.takeIf { it in 31..365 }
                if (retentionWheelValue == 31 && customDays == null) {
                    showInvalidHint = true
                    customDaysInput = xDays.toString()
                    inputEpoch++
                } else {
                    val days = if (retentionWheelValue == 31) customDays!! else retentionDraft
                    focusManager.clearFocus()
                    retentionDraft = days
                    val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
                    val hasOldRecords = logs.any { it.at < cutoff }
                    showRetentionPicker = false
                    if (days < settings.logRetentionDays && hasOldRecords) {
                        pendingRetentionDays = days
                    } else {
                        state.updateSettings { current ->
                            current.copy(
                                logRetentionDays = days,
                                customRetentionDays = if (days > 30) days else current.customRetentionDays,
                            )
                        }
                        state.pruneLogs(days)
                    }
                }
            }) { GlassSymbol(MiuixIcons.Symbol.Ok, "确定") }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(AppLayout.CardSpacing),
        ) {
            // 自主设计（非 Miuix 原生）：X 天为第 31 个轮盘档；仅保存时才写回持久化值。
            NumberPickerWithHaptics(
                value = retentionWheelValue,
                onValueChange = { slot ->
                    retentionWheelValue = slot
                    retentionDraft = if (slot <= 30) slot else xDays
                },
                range = 1..31,
                label = { slot ->
                    if (slot <= 30) "$slot 天" else "${customDaysInput.toIntOrNull()?.takeIf { it in 31..365 } ?: xDays} 天"
                },
                enabled = settings.hapticEnabled,
                modifier = Modifier.fillMaxWidth(),
            )
            // 自主设计：提示置于输入框上方居左；非法输入时原地替换文案与颜色，不改输入框内容。
            Text(
                text = if (showCustomDaysError) "请正确输入有效数字" else "自定义X天数，数值仅31~365有效",
                style = MiuixTheme.textStyles.footnote1,
                color = if (showCustomDaysError) {
                    MiuixTheme.colorScheme.error
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            TextField(
                state = customDaysState,
                label = "请输入数值（天数：31-365）",
                colors = appSheetTextFieldColors(),
                useLabelAsPlaceholder = true,
                // 自主设计（未采用 Miuix TextField 默认边框）：1.dp outline 描边用于解决玻璃浮层边界不清。
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MiuixTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(AppLayout.WheelSheetBottomSpacer))
        }
    }

    GlassDialog(
        show = pendingRetentionDays > 0,
        onDismissRequest = { pendingRetentionDays = 0 },
        backdrop = backdrop,
        maxWidth = AppLayout.DialogMaxWidth,
        outsideMargin = AppLayout.DialogOutsideMargin,
        title = "修改保存日期",
    ) {
        Text(
            text = "检测到存在保存日期之前的历史通知记录，修改保存日期将会删除之前的历史通知记录，请慎重",
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(12.dp))
        GlassDialogButton(
            onClick = {
                val days = pendingRetentionDays
                state.updateSettings { current ->
                    current.copy(
                        logRetentionDays = days,
                        customRetentionDays = if (days > 30) days else current.customRetentionDays,
                    )
                }
                state.pruneLogs(days)
                pendingRetentionDays = 0
            },
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "确认修改", style = MiuixTheme.textStyles.button)
        }
        Spacer(Modifier.height(8.dp))
        GlassDialogButton(
            onClick = { pendingRetentionDays = 0 },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "取消", style = MiuixTheme.textStyles.button)
        }
    }

    GlassDialog(
        show = showRewardSheet,
        onDismissRequest = { showRewardSheet = false },
        backdrop = backdrop,
        largeScreen = true,
        maxWidth = AppLayout.DialogMaxWidth,
        outsideMargin = AppLayout.DialogOutsideMargin,
        title = "给作者打Call",
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.author_reward_code),
                contentDescription = "赞赏码",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            RewardHint()
            Spacer(Modifier.height(AppLayout.SheetBottomSpacer))
        }
    }

    GlassDialog(
        show = showOpenHomeDialog,
        onDismissRequest = { showOpenHomeDialog = false },
        backdrop = backdrop,
        maxWidth = AppLayout.DialogMaxWidth,
        outsideMargin = AppLayout.DialogOutsideMargin,
        title = "打开项目主页",
    ) {
        Text(
            text = "将在浏览器中打开 github.com/luxxcas/NotiLab，是否继续？",
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(12.dp))
        GlassDialogButton(
            onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luxxcas/NotiLab"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                showOpenHomeDialog = false
            },
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "打开浏览器", style = MiuixTheme.textStyles.button)
        }
        Spacer(Modifier.height(8.dp))
        GlassDialogButton(
            onClick = { showOpenHomeDialog = false },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "取消", style = MiuixTheme.textStyles.button)
        }
    }

    GlassDialog(
        show = dialog != null,
        onDismissRequest = { dialog = null },
        backdrop = backdrop,
        maxWidth = AppLayout.DialogMaxWidth,
        outsideMargin = AppLayout.DialogOutsideMargin,
        title = dialog?.first.orEmpty(),
    ) {
        if (dialog?.first == "隐私说明") {
            Text(
                text = "NotiLab 只在本机读取通知，并按你设定的规则改写或转发。规则、记录和平台配置都保存在本机，不会自动上传。",
                style = MiuixTheme.textStyles.body2,
                textAlign = TextAlign.Start,
            )
            Spacer(Modifier.height(16.dp))
            Text(text = privacySummaryAnnotated(), style = MiuixTheme.textStyles.body2)
        } else {
            Text(
                text = dialog?.second.orEmpty(),
                style = MiuixTheme.textStyles.body2,
                textAlign = TextAlign.Start,
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassDialogButton(
            onClick = { dialog = null },
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "知道了", style = MiuixTheme.textStyles.button)
        }
    }

    GlassDialog(
        show = updateDialog != null,
        onDismissRequest = { updateDialog = null },
        backdrop = backdrop,
        maxWidth = AppLayout.DialogMaxWidth,
        outsideMargin = AppLayout.DialogOutsideMargin,
        title = "发现新版本 ${updateDialog?.first.orEmpty()}",
    ) {
        Text(
            text = updateDialog?.second.orEmpty(),
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(12.dp))
        GlassDialogButton(
            onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luxxcas/NotiLab/releases/latest"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                updateDialog = null
            },
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(0.5f),
        ) {
            Text(text = "前往下载", style = MiuixTheme.textStyles.button)
        }
        GlassDialogButton(
            onClick = { updateDialog = null },
            modifier = Modifier.fillMaxWidth(0.5f),
        ) {
            Text(text = "稍后", style = MiuixTheme.textStyles.button)
        }
    }
}

@Composable
private fun RewardHint() {
    Text(
        text = buildAnnotatedString {
            append("Buy Me a ")
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append("Coffee") }
            append(" Mixue")
        },
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

private const val PRIVACY_SUMMARY =
    "NotiLab 只在本机读取通知，并按你设定的规则改写或转发。规则、记录和平台配置都保存在本机，不会自动上传。\n\n" +
        "• 通知使用权可在系统设置中随时关闭。\n\n" +
        "• 导出的平台配置包含平台凭证，请勿分享给陌生人，以免泄露。\n\n" +
        "• 可以关闭本应用的联网权限，继续使用本地功能，但关闭后将无法使用转发功能。"
