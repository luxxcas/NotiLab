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
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Close3
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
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

    NotiLabTheme(themeMode = settings.themeMode) {
        Scaffold(
            containerColor = MiuixTheme.colorScheme.background,
            topBar = {
                if (editing != null) {
                    SmallTopAppBar(
                        color = MiuixTheme.colorScheme.background,
                        titleColor = MiuixTheme.colorScheme.onBackground,
                        title = "规则编辑",
                        navigationIcon = { IconButton(onClick = { editing = null }) { BackIcon() } },
                    )
                } else if (settingsSubScreen != null) {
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
                        title = when (tab) {
                            0 -> "NotiLab · 规则"
                            1 -> "NotiLab · 记录"
                            else -> "NotiLab · 设置"
                        },
                        largeTitle = when (tab) {
                            0 -> "规则"
                            1 -> "记录"
                            else -> "设置"
                        },
                        scrollBehavior = scrollBehavior,
                        actions = {
                            if (managing && manageActions != null) {
                                val manage = manageActions
                                IconButton(onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                    manage?.onSelectAll?.invoke()
                                }) {
                                    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll), contentDescription = "全选")
                                }
                                IconButton(onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                    manage?.onDelete?.invoke()
                                }) { DeleteIcon() }
                                IconButton(onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                    manage?.onCancel?.invoke()
                                }) {
                                    Image(painter = rememberSymbolPainter(MiuixIcons.Symbol.Close3), contentDescription = "取消")
                                }
                            }
                        },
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
                if (currentEditor != null) {
                    RuleEditorScreen(
                        state = state,
                        ruleId = currentEditor,
                        contentPadding = padding,
                        onDone = { editing = null },
                    )
                } else {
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
                }
            }
        }

        if (!settings.privacyAccepted) {
            WindowDialog(
                show = true,
                title = "隐私说明",
                summary = "NotiLab 只在本机读取通知并按规则改写。规则、记录和凭证都保存在本机。\n\n如果担心隐私，可以关闭本 App 的联网权限，继续纯本地使用；但关闭联网后，转发功能将无法使用。",
                onDismissRequest = {},
            ) {
                TextButton(
                    text = "我已知晓并继续",
                    onClick = { state.updateSettings { it.copy(privacyAccepted = true) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
