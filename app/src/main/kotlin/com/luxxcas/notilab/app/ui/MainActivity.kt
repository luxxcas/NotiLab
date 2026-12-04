package com.luxxcas.notilab.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.notification.permission.PermissionHelper

class MainActivity : ComponentActivity() {
    private val requestPostNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPostNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize().systemBarsPadding()) {
                    NotiLabApp()
                }
            }
        }
    }
}

@Composable
private fun NotiLabApp() {
    val state = remember { UiState() }
    val ctx = LocalContext.current
    val tabs = listOf("规则", "应用", "声音", "日志", "设置")

    if (state.editingRuleId != null) {
        RuleEditScreen(state, state.editingRuleId!!) { state.editingRuleId = null }
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = state.tab == i,
                        onClick = { state.tab = i },
                        label = { Text(label) },
                        icon = { }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp)) {
            state.revision
            when (state.tab) {
                0 -> RuleListScreen(state)
                1 -> AppsScreen(state)
                2 -> SoundProfilesScreen(state) { openChannel(ctx, it) }
                3 -> LogScreen(state)
                4 -> SettingsScreen(
                    state = state,
                    ctx = ctx,
                    onGrantNls = { ctx.startActivity(PermissionHelper.notificationListenerSettingsIntent()) },
                    onAutostart = { ctx.startActivity(PermissionHelper.appDetailsIntent(ctx)) },
                    onChannel = { openChannel(ctx, it) },
                    onExport = {
                        val json = com.luxxcas.notilab.app.AppContainer.config?.exportJson().orEmpty()
                        com.luxxcas.notilab.notification.capture.DiagLog.add("配置导出 JSON（${json.length} 字）: $json")
                    },
                    onImport = { text -> com.luxxcas.notilab.app.AppContainer.config?.importJson(text) }
                )
            }
        }
    }
}

private fun openChannel(ctx: android.content.Context, channelId: String) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
}
