package com.luxxcas.notilab.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.alignByBaseline
import androidx.compose.foundation.layout.Row
import com.luxxcas.notilab.R
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.app.ui.theme.NotiLabTheme
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun AppRoot(state: AppState) {
    val settings by state.settings.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // null = rule list; "new" or a rule id = editor.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsSubScreen by rememberSaveable { mutableStateOf<String?>(null) }
    var managing by rememberSaveable { mutableStateOf(false) }
    var manageActions by remember { mutableStateOf<ManageActions?>(null) }
    val hapticFeedback = LocalHapticFeedback.current
    val scrollBehavior = MiuixScrollBehavior()

    /**
     * 标题与操作项放在同一个 Row 中，使用底部对齐，避免大标题/小标题与
     * bottomContent 分属不同布局容器而产生的尺寸差；这样所有屏幕比例都会一致。
     */
    @Composable
    fun MainTopBarContent(pageTitle: String, collapsed: Boolean) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (collapsed) "NotiLab · $pageTitle" else pageTitle,
                style = if (collapsed) MiuixTheme.textStyles.body1 else MiuixTheme.textStyles.headline1,
                color = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier.alignByBaseline(),
            )
            if (managing && manageActions != null) {
                val manage = manageActions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.offset(y = if (collapsed) (-2).dp else (-4).dp),
                ) {
                    IconButton(onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        manage?.onSelectAll?.invoke()
                    }) { SelectAllIcon() }
                    IconButton(onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        manage?.onDelete?.invoke()
                    }) { DeleteIcon() }
                    IconButton(onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        manage?.onCancel?.invoke()
                    }) { CancelIcon() }
                }
            } else if (tab == 0 || tab == 1) {
                PlainTextAction(
                    text = "管理$pageTitle",
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        managing = true
                    },
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }

    NotiLabTheme(themeMode = settings.themeMode) {
        Scaffold(
            containerColor = MiuixTheme.colorScheme.background,
            topBar = {
                if (settingsSubScreen != null) {
                    SmallTopAppBar(
                        color = MiuixTheme.colorScheme.background,
                        titleColor = MiuixTheme.colorScheme.onBackground,
                        title = when (settingsSubScreen) {
                            "platforms" -> "通知转发平台配置"
                            else -> ForwardPlatforms.find(settingsSubScreen.orEmpty())?.name ?: "设置"
                        },
                        navigationIcon = { IconButton(onClick = { settingsSubScreen = null }) { BackIcon() } },
                    )
                } else {
                    TopAppBar(
                        color = MiuixTheme.colorScheme.background,
                        titleColor = MiuixTheme.colorScheme.onBackground,
                        largeTitleColor = MiuixTheme.colorScheme.onBackground,
                        title = {
                            MainTopBarContent(
                                pageTitle = when (tab) { 0 -> "规则"; 1 -> "记录"; else -> "设置" },
                                collapsed = true,
                            )
                        },
                        largeTitle = {
                            MainTopBarContent(
                                pageTitle = when (tab) { 0 -> "规则"; 1 -> "记录"; else -> "设置" },
                                collapsed = false,
                            )
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            bottomBar = {
                if (editing == null && settingsSubScreen == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.surface),
                    ) {
                        NavigationBar(color = MiuixTheme.colorScheme.surface) {
                            val labels = listOf("规则", "记录", "设置")
                            val icons = listOf(
                                R.drawable.ic_tab_rules,
                                R.drawable.ic_tab_history,
                                R.drawable.ic_tab_settings,
                            )
                            val colors = NavigationBarDefaults.navigationBarItemColors(
                                selectedContentColor = MiuixTheme.colorScheme.primary,
                            )
                            labels.forEachIndexed { index, label ->
                                NavigationBarItem(
                                    selected = tab == index,
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                        tab = index
                                        managing = false
                                        manageActions = null
                                    },
                                    icon = ImageVector.vectorResource(icons[index]),
                                    label = label,
                                    colors = colors,
                                )
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                val currentEditor = editing
                when (tab) {
                    0 -> RulesScreen(
                            state = state,
                            contentPadding = padding,
                            onCreate = { editing = "new" },
                            onEdit = { editing = it },
                            managing = managing && tab == 0,
                            onManagingChange = { managing = it },
                            onManageActions = { manageActions = it },
                        )
                        1 -> LogsScreen(
                            state = state,
                            contentPadding = padding,
                            managing = managing && tab == 1,
                            onManagingChange = { managing = it },
                            onManageActions = { manageActions = it },
                        )
                        else -> SettingsScreen(
                            state = state,
                            contentPadding = padding,
                            subScreen = settingsSubScreen,
                            onSubScreenChange = { settingsSubScreen = it },
                        )
                }
                if (currentEditor != null) {
                    RuleEditorSheet(
                        state = state,
                        ruleId = currentEditor,
                        onDismiss = { editing = null },
                    )
                }
            }
        }

        if (!settings.privacyAccepted) {
            WindowDialog(
                show = true,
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
}
