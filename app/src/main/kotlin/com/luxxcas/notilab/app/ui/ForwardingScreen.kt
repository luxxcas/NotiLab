/**
 * 转发平台页：独立二级页面，按平台逐项配置凭证、目标与发送格式。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardPlatformInfo
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.PlatformForwardConfig
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun ForwardingScreen(state: AppState, onBack: () -> Unit) {
    val forwarding by state.forwarding.collectAsState()
    val context = LocalContext.current
    var selectedPlatform by remember { mutableStateOf<ForwardPlatformInfo?>(null) }
    var testResult by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.background,
        topBar = {
            SmallTopAppBar(
                title = "通知转发平台",
                navigationIcon = { IconButton(onClick = onBack) { BackIcon() } },
            )
        },
    ) { padding ->
        val platform = selectedPlatform
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 12.dp,
                bottom = padding.calculateBottomPadding() + 64.dp,
                start = 16.dp,
                end = 16.dp,
            ),
        ) {
            item {
                MiuixGroup("转发设置") {
                    SwitchPreference(
                        checked = forwarding.enabled,
                        onCheckedChange = { checked -> state.updateForwarding { it.copy(enabled = checked) } },
                        title = "启用通知转发",
                        summary = "只有规则中勾选的平台才会收到通知",
                    )
                    ForwardPlatforms.all.forEach { info ->
                        val config = forwarding.platforms[info.id]
                        val configured = config?.enabled == true && state.credential(info.id, info.credentialField).isNotBlank()
                        ArrowPreference(
                            title = info.name,
                            summary = if (configured) "已配置 · 点击查看" else "未配置 · 点击设置",
                            onClick = { selectedPlatform = info },
                        )
                    }
                }
            }
            item {
                Text(
                    text = "凭证保存在本机加密存储中。导出平台配置时默认不包含密钥，请谨慎分享备份文件。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                )
            }
        }
        PlatformConfigSheet(
            show = platform != null,
            state = state,
            info = platform ?: ForwardPlatforms.all.first(),
            onDismiss = { selectedPlatform = null },
            onTestResult = { testResult = it },
        )
        }
    }

    WindowDialog(
        show = testResult != null,
        title = "测试结果",
        summary = testResult.orEmpty(),
        insideMargin = DpSize(16.dp, 16.dp),
        onDismissRequest = { testResult = null },
    ) {
        val dismiss = LocalDismissState.current
        Text(
            text = testResult.orEmpty(),
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(12.dp))
        TextButton(
            text = "知道了",
            onClick = { dismiss?.invoke(); testResult = null },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlatformConfigSheet(
    show: Boolean,
    state: AppState,
    info: ForwardPlatformInfo,
    onDismiss: () -> Unit,
    onTestResult: (String) -> Unit,
) {
    val context = LocalContext.current
    val forwarding by state.forwarding.collectAsState()
    val settings by state.settings.collectAsState()
    val haptic = rememberActionHaptics(settings.hapticEnabled)
    val config = forwarding.platforms[info.id] ?: PlatformForwardConfig()

    var credentialInput by remember(info.id, show) { mutableStateOf(state.credential(info.id, info.credentialField)) }
    var secretInput by remember(info.id, show) {
        mutableStateOf(info.secretField?.let { state.credential(info.id, it) }.orEmpty())
    }
    var targetInput by remember(info.id, config.target, show) { mutableStateOf(config.target) }

    OverlayBottomSheet(
        show = show,
        title = info.name,
        startAction = { IconButton(onClick = { haptic(); onDismiss() }) { SheetCloseIcon() } },
        endAction = {
            IconButton(onClick = {
                haptic()
                savePlatform(state, info, config, credentialInput, secretInput, targetInput)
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
                info.targetLabel?.let { label ->
                    TextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = label,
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
                        savePlatform(state, info, config, credentialInput, secretInput, targetInput)
                        state.testForwarding(info.id) { results ->
                            onTestResult(results.joinToString("\n") { it.detail })
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(64.dp))
        }
    }
}

private fun savePlatform(
    state: AppState,
    info: ForwardPlatformInfo,
    config: PlatformForwardConfig,
    credential: String,
    secret: String,
    target: String,
) {
    state.setCredential(info.id, info.credentialField, credential)
    info.secretField?.let { state.setCredential(info.id, it, secret) }
    state.updatePlatform(info.id) { it.copy(target = target.trim(), enabled = true) }
}
