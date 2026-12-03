package com.luxxcas.notilab.notification.channel

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.luxxcas.notilab.core.model.SoundProfile

/** Channels are immutable once created; users change sound/vibration in system settings. */
object ChannelManager {
    fun ensureChannels(context: Context, profiles: List<SoundProfile>) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = profiles.map { p ->
            val importance = if (p.silent) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_HIGH
            NotificationChannel(p.channelId, p.label, importance).apply {
                description = "NotiLab sound profile: ${p.label}"
                if (p.silent) {
                    setSound(null, null)
                    enableVibration(false)
                } else {
                    enableVibration(true)
                }
            }
        }
        manager.createNotificationChannels(channels)
    }

    fun channelIdFor(profiles: List<SoundProfile>, profileId: String?): String =
        profiles.firstOrNull { it.id == profileId }?.channelId
            ?: profiles.firstOrNull()?.channelId
            ?: "notilab_normal"
}
