/**
 * 应用主壳：三页签主页 + miuix-nav 二级页面（规则编辑、转发配置），
 * 顶栏操作按页面语义分配，隐私说明由窗口级对话框统一承载。
 */
package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.app.ui.theme.NotiLabTheme
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

/** 二级页面路由：主页承载三个页签，其余页面通过统一返回栈转场。 */
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Home : Route
    @Serializable data class RuleEditor(val ruleId: String) : Route
    @Serializable data object Forwarding : Route
}

private val TAB_TITLES = listOf("规则", "记录", "设置")
private val TAB_SUMMARIES = listOf(
    "监听应用 → 命中条件 → 执行动作",
    "查看与筛选本机通知记录",
    "权限、外观与数据管理",
)
private val TAB_ICONS = listOf(
    MiuixIcons.Symbol.Edit,
    MiuixIcons.Symbol.Book,
    MiuixIcons.Symbol.AppSettings,
)

@Composable
fun AppRoot(state: AppState) {
    val settings by state.settings.collectAsState()
    NotiLabTheme(themeMode = settings.themeMode) {
        val backStack = rememberNavBackStack<Route>(Route.Home)
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            transition = NavTransitions.MiuixDefault,
        ) {
            entry<Route.Home> {
                HomeScreen(
                    state = state,
                    onCreateRule = { backStack.add(Route.RuleEditor("new")) },
                    onEditRule = { backStack.add(Route.RuleEditor(it)) },
                    onOpenForwarding = { backStack.add(Route.Forwarding) },
                )
            }
            entry<Route.RuleEditor> { route ->
                RuleEditorScreen(
                    state = state,
                    ruleId = route.ruleId,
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

        WindowDialog(
            show = !settings.privacyAccepted,
            title = "隐私说明",
            insideMargin = DpSize(16.dp, 16.dp),
            onDismissRequest = {},
        ) {
            Text(
                text = "NotiLab 仅在本机读取和处理通知内容，用于按规则改写通知。规则、记录及平台配置均保存在本机。\n\n" +
                    "如需限制联网，可关闭本应用的联网权限并继续使用本地功能；关闭联网后，通知转发不可用。\n\n" +
                    "通知使用权可随时在系统设置中关闭。\n\n" +
                    "平台配置会包含密钥信息，注意隐私，避免向陌生人泄露平台密钥。",
                style = MiuixTheme.textStyles.body2,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            TextButton(
                text = "我已知晓并继续",
                onClick = { state.updateSettings { it.copy(privacyAccepted = true) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HomeScreen(
    state: AppState,
    onCreateRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onOpenForwarding: () -> Unit,
) {
    val settings by state.settings.collectAsState()
    val hapticFeedback = LocalHapticFeedback.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var managing by rememberSaveable { mutableStateOf(false) }
    var manageActions by remember { mutableStateOf<ManageActions?>(null) }
    val scrollBehavior = MiuixScrollBehavior()

    fun haptic() = hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)

    Scaffold(
        containerColor = MiuixTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = TAB_TITLES[tab],
                largeTitle = TAB_TITLES[tab],
                subtitle = TAB_SUMMARIES[tab],
                scrollBehavior = scrollBehavior,
                actions = {
                    if (managing && manageActions != null) {
                        val actions = manageActions
                        IconButton(onClick = { haptic(); actions?.onSelectAll?.invoke() }) { SelectAllIcon() }
                        IconButton(onClick = { haptic(); actions?.onDelete?.invoke() }) { DeleteIcon() }
                        IconButton(onClick = { haptic(); actions?.onCancel?.invoke() }) { CancelIcon() }
                    } else {
                        if (tab == 0 || tab == 1) {
                            IconButton(onClick = { haptic(); managing = true }) {
                                Image(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                                    contentDescription = "管理${TAB_TITLES[tab]}",
                                )
                            }
                        }
                        if (tab == 0) {
                            IconButton(onClick = { haptic(); onCreateRule() }) {
                                Image(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                                    contentDescription = "新建规则",
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                TAB_TITLES.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = {
                            haptic()
                            tab = index
                            managing = false
                            manageActions = null
                            scrollBehavior.state.contentOffset = 0f
                        },
                        icon = TAB_ICONS[index].toImageVector(),
                        label = label,
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            0 -> RulesScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                onCreate = onCreateRule,
                onEdit = onEditRule,
                managing = managing,
                onManagingChange = { managing = it },
                onManageActions = { manageActions = it },
            )
            1 -> LogsScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                managing = managing,
                onManagingChange = { managing = it },
                onManageActions = { manageActions = it },
            )
            else -> SettingsScreen(
                state = state,
                contentPadding = padding,
                scrollBehavior = scrollBehavior,
                onOpenForwarding = onOpenForwarding,
            )
        }
    }
}
