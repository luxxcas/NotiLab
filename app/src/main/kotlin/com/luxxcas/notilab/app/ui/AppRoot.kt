/**
 * 应用主壳：柔光玻璃顶栏/导航栏 + miuix-nav 二级页面。
 * 主页承载三个页签，规则编辑与转发配置通过统一返回栈转场。
 */
package com.luxxcas.notilab.app.ui

import java.io.File
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.app.ui.theme.NotiLabTheme
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Annotation
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Desktop
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Serializable
sealed interface Route : NavKey {
    @Serializable data object Home : Route
    @Serializable data class RuleEditor(val ruleId: String) : Route
    @Serializable data object Forwarding : Route
}

private val TAB_TITLES = listOf("规则", "记录", "设置")
private val TAB_SUMMARIES = listOf("命中条件并执行动作", "本机通知记录", "权限、外观与数据")
private val TAB_ICONS = listOf(
    MiuixIcons.Symbol.Desktop,
    MiuixIcons.Symbol.Annotation,
    MiuixIcons.Symbol.Settings,
)

@Composable
fun AppRoot(state: AppState) {
    val settings by state.settings.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val marker = File(context.filesDir, "seed_fake_history")
        val v2Marker = File(context.filesDir, "seed_fake_history_v2")
        when {
            v2Marker.exists() -> {
                v2Marker.delete()
                state.prepareFakeHistoryTest()
            }
            marker.exists() -> {
                marker.delete()
                state.appendFakeHistoryLogsForDebug()
            }
        }
    }
    NotiLabTheme(themeMode = settings.themeMode) {
        val backStack = rememberNavBackStack<Route>(Route.Home)
        val systemHaptic = LocalHapticFeedback.current
        val appHaptic = remember(settings.hapticEnabled, systemHaptic) {
            if (settings.hapticEnabled) systemHaptic else NoOpHapticFeedback
        }
        CompositionLocalProvider(
            LocalSystemHapticFeedback provides systemHaptic,
            LocalHapticFeedback provides appHaptic,
        ) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            transition = NavTransitions.MiuixDefault,
        ) {
            entry<Route.Home> {
                HomeScreen(
                    state = state,
                    privacyAccepted = settings.privacyAccepted,
                    onAcceptPrivacy = { state.updateSettings { it.copy(privacyAccepted = true) } },
                    onCreateRule = { backStack.add(Route.RuleEditor("new")) },
                    onEditRule = { backStack.add(Route.RuleEditor(it)) },
                    onOpenForwarding = { backStack.add(Route.Forwarding) },
                )
            }
            entry<Route.RuleEditor> { route ->
                val editorBackdrop = rememberLayerBackdrop()
                RuleEditorScreen(
                    state = state,
                    ruleId = route.ruleId,
                    backdrop = editorBackdrop,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<Route.Forwarding> {
                ForwardingScreen(
                    state = state,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        }
        }
    }
}

@Composable
private fun HomeScreen(
    state: AppState,
    privacyAccepted: Boolean,
    onAcceptPrivacy: () -> Unit,
    onCreateRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onOpenForwarding: () -> Unit,
) {
    val settings by state.settings.collectAsState()
    val hapticFeedback = LocalHapticFeedback.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var managing by rememberSaveable { mutableStateOf(false) }
    var manageActions by remember { mutableStateOf<ManageActions?>(null) }
    var showLogFilter by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val rulesListState = rememberLazyListState()
    val logsListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val backdrop = rememberLayerBackdrop()

    LaunchedEffect(tab) {
        when (tab) {
            0 -> rulesListState.scrollToItem(0)
            1 -> logsListState.scrollToItem(0)
            else -> settingsListState.scrollToItem(0)
        }
        scrollBehavior.state.contentOffset = 0f
    }

    fun haptic() = hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            GlassTopAppBar(
                title = TAB_TITLES[tab],
                isContentScrolled = when (tab) {
                    0 -> rulesListState.canScrollBackward
                    1 -> logsListState.canScrollBackward
                    else -> settingsListState.canScrollBackward
                },
                largeTitle = TAB_TITLES[tab],
                subtitle = TAB_SUMMARIES[tab],
                backdrop = backdrop,
                material = appBarGlassMaterial(),
                scrollBehavior = scrollBehavior,
                actions = {
                    if (managing && manageActions != null) {
                        val actions = manageActions
                        GlassIconButton(onClick = { haptic(); actions?.onSelectAll?.invoke() }) {
                            GlassSymbol(MiuixIcons.Symbol.SelectAll, "全选")
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(onClick = { haptic(); actions?.onDelete?.invoke() }) {
                            GlassSymbol(MiuixIcons.Symbol.Delete, "删除")
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(onClick = { haptic(); actions?.onCancel?.invoke() }) {
                            GlassSymbol(MiuixIcons.Symbol.Close1, "取消管理")
                        }
                    } else {
                        if (tab == 0 || tab == 1) {
                            GlassIconButton(onClick = { haptic(); managing = true }) {
                                GlassSymbol(MiuixIcons.Symbol.MultiSelect, "管理${TAB_TITLES[tab]}")
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        when (tab) {
                            0 -> GlassIconButton(onClick = { haptic(); onCreateRule() }) {
                                GlassSymbol(MiuixIcons.Symbol.Add, "新建规则")
                            }
                            1 -> GlassIconButton(onClick = { haptic(); showLogFilter = true }) {
                                GlassSymbol(MiuixIcons.Symbol.Filter, "筛选记录")
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            GlassNavigationBar(
                items = TAB_ICONS.mapIndexed { index, icon ->
                    GlassNavigationItem(
                        icon = icon.toImageVector(),
                        label = TAB_TITLES[index],
                    )
                },
                selectedIndex = tab,
                onSelect = { index ->
                    haptic()
                    tab = index
                    managing = false
                    manageActions = null
                    showLogFilter = false
                    scrollBehavior.state.contentOffset = 0f
                },
                backdrop = backdrop,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        },
    ) { padding ->
        when (tab) {
            0 -> RulesScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                listState = rulesListState,
                backdrop = backdrop,
                onEdit = onEditRule,
                managing = managing,
                onManagingChange = { managing = it },
                onManageActions = { manageActions = it },
            )
            1 -> LogsScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                listState = logsListState,
                backdrop = backdrop,
                showFilter = showLogFilter,
                onShowFilterChange = { showLogFilter = it },
                managing = managing,
                onManagingChange = { managing = it },
                onManageActions = { manageActions = it },
            )
            else -> SettingsScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                listState = settingsListState,
                backdrop = backdrop,
                onOpenForwarding = onOpenForwarding,
            )
        }
    }

    GlassDialog(
        show = !privacyAccepted,
        onDismissRequest = {},
        backdrop = backdrop,
        maxWidth = 1000.dp,
        outsideMargin = DpSize(16.dp, 0.dp),
        title = "隐私说明",
    ) {
        Text(
            text = "NotiLab 只在本机读取通知，并按你设定的规则改写或转发。规则、记录和平台配置都保存在本机，不会自动上传。",
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(16.dp))
        Text(text = privacySummaryAnnotated(), style = MiuixTheme.textStyles.body2)
        GlassDialogButton(
            onClick = onAcceptPrivacy,
            role = GlassDialogButtonRole.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "知道了", style = MiuixTheme.textStyles.button)
        }
    }
}
