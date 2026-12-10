/**
 * 通知渠道管理：按规则创建独立渠道，且只创建一次避免重置用户声音。
 */
package com.luxxcas.notilab.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object NotificationChannelManager {
    fun channelId(ruleId: String): String = "notilab_rule_$ruleId"

    /** Creates a silent channel once; never resets it, so user sound choices stick. */
    fun ensureChannel(context: Context, ruleId: String, ruleName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val id = channelId(ruleId)
        if (manager.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, "规则 · $ruleName", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "NotiLab 规则级通知渠道，未设置声音时静默"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    fun openChannelSettings(context: Context, ruleId: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId(ruleId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
