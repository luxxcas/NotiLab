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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardPlatformInfo
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.PlatformForwardConfig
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

private val THEME_MODES = listOf("system", "light", "dark")
private val THEME_LABELS = listOf("跟随系统", "浅色", "深色")
private const val SOUND_SUBSCREEN = "rule-sounds"

@Composable
fun SettingsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    subScreen: String? = null,
    onSubScreenChange: (String?) -> Unit = {},
) {
    if (subScreen == SOUND_SUBSCREEN) {
        RuleSoundScreen(state, contentPadding)
        return
    }
    val platform = ForwardPlatforms.find(subScreen.orEmpty())
    if (platform != null) {
        PlatformConfigScreen(state, contentPadding, platform)
        return
    }

    val context = LocalContext.current
    val settings by state.settings.collectAsState()
    val rules by state.rules.collectAsState()
    val listenerConnected by state.listenerConnected.collectAsState()
    val forwarding by state.forwarding.collectAsState()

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
                SwitchPreference(
                    checked = settings.shadowMode,
                    onCheckedChange = { checked -> state.updateSettings { it.copy(shadowMode = checked) } },
                    title = "影子模式",
                    summary = "只记录命中结果，不改动真实通知",
                )
                OverlayDropdownPreference(
                    items = THEME_LABELS,
                    selectedIndex = THEME_MODES.indexOf(settings.themeMode).coerceAtLeast(0),
                    title = "主题",
                    onSelectedIndexChange = { index -> state.updateSettings { it.copy(themeMode = THEME_MODES[index]) } },
                )
            }
        }

        item {
            MiuixGroup("通知声音") {
                ArrowPreference(
                    title = "规则提示音",
                    summary = if (rules.isEmpty()) "还没有规则" else "为每条规则单独设置声音",
                    onClick = { onSubScreenChange(SOUND_SUBSCREEN) },
                )
            }
        }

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

        item {
            MiuixGroup("配置与说明") {
                ArrowPreference(title = "导入配置", summary = "从 JSON 文件恢复规则", onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                })
                ArrowPreference(title = "导出配置", summary = "把规则保存到 JSON 文件", onClick = {
                    exportLauncher.launch("notilab-config.json")
                })
                ArrowPreference(title = "隐私说明", summary = "通知内容仅在本机处理", onClick = {
                    dialog = "隐私说明" to (
                        "NotiLab 需要处理通知内容才能按规则替换文案。\n\n" +
                            "规则、日志与凭证均保存在本机；转发内容只发往你配置的平台。\n\n" +
                            "通知使用权可随时在系统设置中关闭。"
                        )
                })
                ArrowPreference(title = "关于", summary = "版本与开源信息", onClick = {
                    dialog = "关于 NotiLab" to "NotiLab · 按规则改写通知\n开源地址：github.com/luxxcas/NotiLab\n许可证：Apache 2.0"
                })
            }
        }
    }

    dialog?.let { (title, summary) ->
        WindowDialog(show = true, title = title, summary = summary, onDismissRequest = { dialog = null }) {
            val dismiss = LocalDismissState.current
            TextButton(text = "知道了", onClick = { dismiss?.invoke(); dialog = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RuleSoundScreen(state: AppState, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val rules by state.rules.collectAsState()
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
            MiuixGroup("规则提示音") {
                if (rules.isEmpty()) {
                    Text(
                        text = "还没有规则，请先到规则页新建。",
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                } else {
                    rules.forEach { rule ->
                        ArrowPreference(
                            title = rule.name,
                            summary = "点击设置这条规则的通知声音",
                            onClick = {
                                NotificationChannelManager.ensureChannel(context, rule.id, rule.name)
                                NotificationChannelManager.openChannelSettings(context, rule.id)
                            },
                        )
                    }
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
                            dialog = results.joinToString("\n") { "${it.detail}" }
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
