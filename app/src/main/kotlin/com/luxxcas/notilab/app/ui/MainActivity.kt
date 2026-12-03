package com.luxxcas.notilab.app.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.notification.capture.DiagLog
import com.luxxcas.notilab.notification.listener.ListenerRegistry
import com.luxxcas.notilab.notification.permission.PermissionHelper

class MainActivity : ComponentActivity() {
    private var tick by mutableStateOf(0)

    private val requestPostNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }

    override fun onResume() {
        super.onResume()
        tick++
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
                Surface(modifier = Modifier.fillMaxSize()) {
                    M0Screen(
                        tick = tick,
                        nlsEnabled = PermissionHelper.isNotificationListenerEnabled(this),
                        serviceConnected = ListenerRegistry.connected,
                        onGrantNls = { startActivity(PermissionHelper.notificationListenerSettingsIntent()) },
                        onAutostart = { startActivity(PermissionHelper.appDetailsIntent(this)) },
                        onSoundNormal = { openChannel("notilab_normal") },
                        onSoundSilent = { openChannel("notilab_silent") }
                    )
                }
            }
        }
    }

    private fun openChannel(channelId: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        runCatching { startActivity(intent) }
    }
}

@Composable
private fun M0Screen(
    tick: Int,
    nlsEnabled: Boolean,
    serviceConnected: Boolean,
    onGrantNls: () -> Unit,
    onAutostart: () -> Unit,
    onSoundNormal: () -> Unit,
    onSoundSilent: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("NotiLab M0 验证版", style = MaterialTheme.typography.headlineSmall)
        Text("用途：验证通知重发点击跳转、渠道换声、OEM 服务重绑")
        Text("NLS 授权: ${if (nlsEnabled) "已开启" else "未开启"}")
        Text("监听服务: ${if (serviceConnected) "已连接" else "未连接"}")
        Button(onClick = onGrantNls) { Text("授予通知读取权限") }
        Button(onClick = onAutostart) { Text("打开应用详情（开启自启动）") }
        Divider(Modifier.padding(vertical = 12.dp))
        Text("声音方案（在系统设置页修改提示音/震动/弹出）", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onSoundNormal) { Text("普通方案设置") }
        Button(onClick = onSoundSilent) { Text("静音方案设置") }
        Divider(Modifier.padding(vertical = 12.dp))
        Text("M0 测试规则：微信通知含 ## 或 QQ邮箱提醒 → 保留原文，换「普通」方案提示音", style = MaterialTheme.typography.titleMedium)
        Text("诊断日志（最近 ${DiagLog.all().size} 条）:", style = MaterialTheme.typography.titleSmall)
        val lines = DiagLog.all().asReversed()
        if (lines.isEmpty()) Text("暂无记录，去微信发一条含 ## 的通知试试") else lines.forEach { Text(it) }
    }
}
