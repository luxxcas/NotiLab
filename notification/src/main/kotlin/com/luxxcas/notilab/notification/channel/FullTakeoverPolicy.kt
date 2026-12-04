package com.luxxcas.notilab.notification.channel

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.luxxcas.notilab.notification.capture.DiagLog

/**
 * Strategy A support: create one NotiLab channel per source app that mirrors the source
 * channel's sound at creation time. Android channels are immutable afterwards, so if the
 * source app later changes its ringtone this copy will NOT follow - recreate to refresh.
 */
class FullTakeoverPolicy(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun channelIdFor(sourcePackage: String): String = "notilab_echo_${sourcePackage.replace('.', '_')}"

    /** Returns true if a channel was newly created (caller may inform the user). */
    fun ensureEchoChannel(sourcePackage: String, sourceChannelId: String?): Boolean {
        val targetId = channelIdFor(sourcePackage)
        if (manager?.getNotificationChannel(targetId) != null) return false

        val source = sourceChannelId?.let { manager?.getNotificationChannel(it) }
        val importance = source?.importance?.takeIf { it > 0 } ?: NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(targetId, "复刻原声 · $sourcePackage", importance).apply {
            description = "创建时固化来源渠道声音；来源 App 后续改铃声不会跟随"
            if (source != null) {
                source.sound?.let { setSound(it, source.audioAttributes) }
                enableVibration(source.shouldVibrate())
            }
        }
        manager?.createNotificationChannel(channel)
        DiagLog.add("创建复刻原声渠道 $targetId sound=${source?.sound}（创建后不可变）")
        return true
    }
}
