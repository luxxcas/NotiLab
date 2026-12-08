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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardTarget
import com.luxxcas.notilab.forwarding.WxPusherGateway
import com.luxxcas.notilab.notification.NotiLabNotificationListenerService
import com.luxxcas.notilab.notification.NotificationChannelManager
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

private val THEME_MODES = listOf("monet-system", "system-static", "light", "dark")
private val THEME_LABELS = listOf("动态色 · 跟随系统", "静态色 · 跟随系统", "浅色", "深色")

@Composable
fun SettingsScreen(state: AppState, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val settings by state.settings.collectAsState()
    val rules by state.rules.collectAsState()
    val listenerConnected by state.listenerConnected.collectAsState()
    val forwarding by state.forwarding.collectAsState()
    val forwardResult by state.forwardResult.collectAsState()

    var showForwardDialog by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }
    var addressInput by remember { mutableStateOf(forwarding.target.address) }
    var templateInput by remember { mutableStateOf(forwarding.template) }
    val forwardModes = WxPusherGateway.modes
    val forwardFormats = WxPusherGateway.contentTypes
    val currentMode = forwarding.target.mode.ifBlank { WxPusherGateway.MODE_TOPIC }
    val currentFormat = forwarding.target.contentType.ifBlank { WxPusherGateway.CONTENT_MARKDOWN }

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

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val raw = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
            if (raw != null) {
                val result = state.importConfig(raw)
                dialog = "配置导入" to if (result.isSuccess) "导入成功。" else "导入失败：${result.exceptionOrNull()?.message.orEmpty()}"
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(state.exportConfig()) }
            dialog = "配置导出" to "已导出到所选位置。"
        }
    }
    val tokenFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val raw = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
            if (!raw.isNullOrBlank()) tokenInput = raw.trim()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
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
                MiuixGroupDivider()
                ArrowPreference(
                    title = "通知发送权限",
                    summary = if (postPermission) "已开启" else "未开启 · 点击授权",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                MiuixGroupDivider()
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
                SwitchPreference(
                    checked = settings.shadowMode,
                    onCheckedChange = { checked -> state.updateSettings { it.copy(shadowMode = checked) } },
                    title = "影子模式",
                    summary = "只记录命中结果，不改动真实通知",
                )
                MiuixGroupDivider()
                OverlayDropdownPreference(
                    items = THEME_LABELS,
                    selectedIndex = THEME_MODES.indexOf(settings.themeMode).coerceAtLeast(0),
                    title = "主题",
                    onSelectedIndexChange = { index -> state.updateSettings { it.copy(themeMode = THEME_MODES[index]) } },
                )
            }
        }

        if (rules.isNotEmpty()) {
            item {
                MiuixGroup("规则提示音") {
                    rules.forEachIndexed { index, rule ->
                        if (index > 0) MiuixGroupDivider()
                        ArrowPreference(
                            title = rule.name,
                            summary = "点击设置本规则的通知声音",
                            onClick = {
                                NotificationChannelManager.ensureChannel(context, rule.id, rule.name)
                                NotificationChannelManager.openChannelSettings(context, rule.id)
                            },
                        )
                    }
                }
            }
        }

        item {
            MiuixGroup("转发（WxPusher）") {
                SwitchPreference(
                    checked = forwarding.enabled,
                    onCheckedChange = { checked -> state.updateForwarding { it.copy(enabled = checked) } },
                    title = "启用转发",
                    summary = "命中规则勾选转发后发送",
                )
                MiuixGroupDivider()
                OverlayDropdownPreference(
                    items = forwardModes.map { it.second },
                    selectedIndex = forwardModes.indexOfFirst { it.first == currentMode }.coerceAtLeast(0),
                    title = "发送模式",
                    onSelectedIndexChange = { index ->
                        val mode = forwardModes[index].first
                        state.updateForwarding {
                            it.copy(target = it.target.copy(platform = WxPusherGateway.PLATFORM, mode = mode))
                        }
                    },
                )
                MiuixGroupDivider()
                OverlayDropdownPreference(
                    items = forwardFormats.map { it.second },
                    selectedIndex = forwardFormats.indexOfFirst { it.first == currentFormat }.coerceAtLeast(0),
                    title = "内容格式",
                    onSelectedIndexChange = { index ->
                        val format = forwardFormats[index].first
                        state.updateForwarding { it.copy(target = it.target.copy(contentType = format)) }
                    },
                )
                MiuixGroupDivider()
                ArrowPreference(
                    title = "WxPusher 设置",
                    summary = "${WxPusherGateway.addressLabel(currentMode)}: ${forwarding.target.address.ifBlank { "未设置" }}",
                    onClick = {
                        tokenInput = state.wxPusherToken()
                        addressInput = forwarding.target.address
                        templateInput = forwarding.template
                        showForwardDialog = true
                    },
                )
                MiuixGroupDivider()
                Text(
                    text = forwardResult?.let {
                        if (it.success) "上次转发：${it.detail}" else "上次转发失败：${it.detail}"
                    } ?: "APP_TOKEN 仅保存在本机加密存储，不随配置导出。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        item {
            MiuixGroup("配置与说明") {
                ArrowPreference(title = "导入配置", summary = "从 JSON 文件恢复规则", onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                })
                MiuixGroupDivider()
                ArrowPreference(title = "导出配置", summary = "把规则保存到 JSON 文件", onClick = {
                    exportLauncher.launch("notilab-config.json")
                })
                MiuixGroupDivider()
                ArrowPreference(title = "隐私说明", summary = "通知内容仅在本机处理", onClick = {
                    dialog = "隐私说明" to (
                        "NotiLab 需要处理通知内容才能按规则替换文案。\n\n" +
                            "规则、日志与凭证均保存在本机；转发内容只发往你配置的平台。\n\n" +
                            "通知使用权可随时在系统设置中关闭。"
                        )
                })
                MiuixGroupDivider()
                ArrowPreference(title = "关于", summary = "版本与开源信息", onClick = {
                    dialog = "关于 NotiLab" to "NotiLab · 按规则改写通知\n开源地址：github.com/luxxcas/NotiLab\n许可证：Apache 2.0"
                })
            }
        }
    }

    if (showForwardDialog) {
        WindowDialog(
            show = true,
            title = "WxPusher 设置",
            summary = "APP_TOKEN 仅保存在本机加密存储，不随配置导出。",
            onDismissRequest = { showForwardDialog = false },
        ) {
            Column {
                TextField(value = tokenInput, onValueChange = { tokenInput = it }, label = "APP_TOKEN", modifier = Modifier.fillMaxWidth())
                TextButton(
                    text = "从文件读取凭证",
                    onClick = { tokenFileLauncher.launch(arrayOf("text/plain", "application/json")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    label = WxPusherGateway.addressLabel(currentMode),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = templateInput,
                    onValueChange = { templateInput = it },
                    label = "消息模板（\$rule / \$title / \$text）",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    text = "保存",
                    onClick = {
                        state.setWxPusherToken(tokenInput)
                        state.updateForwarding {
                            it.copy(
                                target = ForwardTarget(
                                    platform = WxPusherGateway.PLATFORM,
                                    mode = currentMode,
                                    address = addressInput.trim(),
                                    contentType = currentFormat,
                                ),
                                template = templateInput,
                            )
                        }
                        showForwardDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = "保存并测试发送",
                    onClick = {
                        state.setWxPusherToken(tokenInput)
                        state.updateForwarding {
                            it.copy(
                                target = ForwardTarget(
                                    platform = WxPusherGateway.PLATFORM,
                                    mode = currentMode,
                                    address = addressInput.trim(),
                                    contentType = currentFormat,
                                ),
                                template = templateInput,
                            )
                        }
                        showForwardDialog = false
                        state.testForwarding { result -> dialog = "转发测试" to result.detail }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    dialog?.let { (title, summary) ->
        WindowDialog(show = true, title = title, summary = summary, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(
                text = "知道了",
                onClick = { dismiss?.invoke(); dialog = null },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
