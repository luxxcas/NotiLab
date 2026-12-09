package com.luxxcas.notilab.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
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
                                    onClick = { tab = index },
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
                        )
                        1 -> LogsScreen(state = state, contentPadding = padding)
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
                summary = "NotiLab 需要读取通知内容才能按规则改写。规则、日志与凭证仅保存在本机；转发内容只发往你在设置中配置的平台。请确认你已知晓。",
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
