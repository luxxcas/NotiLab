/**
 * 转发平台页：独立二级页面，按平台逐项配置凭证、目标与发送格式。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardPlatformInfo
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.PlatformForwardConfig
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Close3
import top.yukonga.miuix.kmp.icon.symbol.LikeSelected
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Send
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ForwardingScreen(state: AppState, onBack: () -> Unit) {
    val forwarding by state.forwarding.collectAsState()
    val context = LocalContext.current
    var selectedPlatform by remember { mutableStateOf<ForwardPlatformInfo?>(null) }
    var showPlatformSheet by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val backdrop = rememberLayerBackdrop()

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            GlassTopAppBar(
                title = "通知转发平台",
                contentModifier = Modifier.padding(start = AppLayout.TopBarTitleInsetAdjustment),
                isContentScrolled = listState.canScrollBackward,
                subtitle = "配置凭证后即可在规则中启用",
                backdrop = backdrop,
                material = appBarGlassMaterial(),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    GlassIconButton(onClick = onBack) { GlassSymbol(MiuixIcons.Symbol.Back, "返回") }
                },
            )
        },
    ) { padding ->
        val platform = selectedPlatform
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().glassAmbient(backdrop).nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 64.dp,
                start = AppLayout.ScreenHorizontal,
                end = AppLayout.ScreenHorizontal,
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
                            summary = if (configured) "已配置" else "点击配置",
                            onClick = { selectedPlatform = info; showPlatformSheet = true },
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
            show = showPlatformSheet,
            backdrop = backdrop,
            state = state,
            info = platform ?: ForwardPlatforms.all.first(),
            onDismiss = { showPlatformSheet = false },
            onDismissFinished = { selectedPlatform = null },
            onTestResult = { testResult = it },
        )
        }
    }

    GlassDialog(
        show = testResult != null,
        onDismissRequest = { testResult = null },
        backdrop = backdrop,
        maxWidth = 1000.dp,
        outsideMargin = DpSize(AppLayout.ScreenHorizontal, 0.dp),
        title = "测试结果",
        summary = testResult.orEmpty(),
    ) {
        GlassDialogButton(
            onClick = { testResult = null },
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "知道了", style = MiuixTheme.textStyles.button)
        }
    }
}

@Composable
private fun PlatformConfigSheet(
    show: Boolean,
    backdrop: LayerBackdrop,
    state: AppState,
    info: ForwardPlatformInfo,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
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

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        backdrop = backdrop,
        insideMargin = DpSize(AppLayout.ScreenHorizontal, 0.dp),
        progressiveBlur = true,
        title = info.name,
        startAction = { IconButton(onClick = { haptic(); onDismiss() }) { GlassSymbol(MiuixIcons.Symbol.Close1, "关闭") } },
        endAction = {
            IconButton(onClick = {
                haptic()
                savePlatform(state, info, config, credentialInput, secretInput, targetInput)
                onDismiss()
            }) { GlassSymbol(MiuixIcons.Symbol.Ok, "保存") }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(AppLayout.SectionSpacing),
        ) {
            GlassCard(colors = CardDefaults.defaultColors(color = Color.White)) {
                SwitchPreference(
                    checked = config.enabled,
                    onCheckedChange = { checked -> haptic(); state.updatePlatform(info.id) { it.copy(enabled = checked) } },
                    title = "启用此平台",
                    summary = "关闭后规则不再发送",
                )
            }
            TextField(
                value = credentialInput,
                onValueChange = { credentialInput = it },
                label = "请输入 ${info.credentialLabel}",
                colors = appTextFieldColors(),
                useLabelAsPlaceholder = true,
                insideMargin = DpSize(16.dp, 14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = info.credentialHint,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (info.secretField != null) {
                TextField(
                    value = secretInput,
                    onValueChange = { secretInput = it },
                    label = "请输入加签密钥（可选）",
                    colors = appTextFieldColors(),
                    useLabelAsPlaceholder = true,
                    insideMargin = DpSize(16.dp, 14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            info.targetLabel?.let { label ->
                TextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = "请输入 $label",
                    colors = appTextFieldColors(),
                    useLabelAsPlaceholder = true,
                    insideMargin = DpSize(16.dp, 14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = info.targetHint.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            GlassCard(colors = CardDefaults.defaultColors(color = Color.White)) {
                if (info.modes.isNotEmpty()) {
                    GlassDropdownPreference(
                        items = info.modes.map { it.second },
                        selectedIndex = info.modes.indexOfFirst { it.first == config.mode.ifBlank { info.modes.first().first } }.coerceAtLeast(0),
                        title = "发送模式",
                        backdrop = backdrop,
                        onSelectedIndexChange = { index -> haptic(); state.updatePlatform(info.id) { it.copy(mode = info.modes[index].first) } },
                    )
                }
                GlassDropdownPreference(
                    items = info.contentTypes.map { it.second },
                    selectedIndex = info.contentTypes.indexOfFirst { it.first == config.contentType }.coerceAtLeast(0),
                    title = "内容格式",
                    backdrop = backdrop,
                    onSelectedIndexChange = { index -> haptic(); state.updatePlatform(info.id) { it.copy(contentType = info.contentTypes[index].first) } },
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryTextButton(
                text = "测试发送",
                onClick = {
                    haptic()
                    // 仅用当前输入临时试发，回调后恢复原配置；真正的保存由右上角“√”完成。
                    val previousCredential = state.credential(info.id, info.credentialField)
                    val previousSecret = info.secretField?.let { state.credential(info.id, it) }
                    val previousTarget = config.target
                    val previousEnabled = config.enabled
                    savePlatform(state, info, config, credentialInput, secretInput, targetInput)
                    state.testForwarding(info.id) { results ->
                        state.setCredential(info.id, info.credentialField, previousCredential)
                        info.secretField?.let { state.setCredential(info.id, it, previousSecret.orEmpty()) }
                        state.updatePlatform(info.id) { it.copy(target = previousTarget, enabled = previousEnabled) }
                        onTestResult(results.joinToString("\n") { it.detail })
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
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
