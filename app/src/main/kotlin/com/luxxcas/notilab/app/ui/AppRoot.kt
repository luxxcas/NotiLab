package com.luxxcas.notilab.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.luxxcas.notilab.R
import com.luxxcas.notilab.app.AppState
import com.luxxcas.notilab.app.ui.theme.NotiLabTheme
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun AppRoot(state: AppState) {
    val settings by state.settings.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // null = rule list; "new" or a rule id = editor.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    NotiLabTheme(themeMode = settings.themeMode) {
        Scaffold(
            containerColor = MiuixTheme.colorScheme.background,
            topBar = {
                SmallTopAppBar(
                    title = when {
                        editing != null -> "规则编辑"
                        tab == 0 -> "NotiLab · 规则"
                        tab == 1 -> "NotiLab · 记录"
                        else -> "NotiLab · 设置"
                    },
                    navigationIcon = {
                        if (editing != null) {
                            IconButton(onClick = { editing = null }) { BackIcon() }
                        }
                    },
                )
            },
            bottomBar = {
                if (editing == null) {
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
                    else -> SettingsScreen(state = state, contentPadding = padding)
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
