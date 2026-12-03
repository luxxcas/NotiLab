package com.luxxcas.notilab.notification.writer

import android.app.NotificationManager
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.luxxcas.notilab.core.model.Decision
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.SoundProfile
import com.luxxcas.notilab.notification.channel.ChannelManager
import com.luxxcas.notilab.notification.R

/** Write-only adapter. Original PendingIntent is reused directly from the Sbn held here. */
class NotificationRewriter(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val tagIds = mutableMapOf<String, Pair<String, Int>>()

    fun repost(
        sbn: StatusBarNotification,
        event: NotificationEvent,
        decision: Decision,
        profiles: List<SoundProfile>
    ): Result<Unit> = runCatching {
        val (tag, id) = tagIds.getOrPut(event.key) { "notilab_${event.key.hashCode()}" to event.key.hashCode() }
        val channelId = ChannelManager.channelIdFor(profiles, decision.soundProfileId)
        val title = decision.title ?: event.title
        val body = decision.body ?: event.body

        val builder = NotificationCompat.Builder(context, channelId)
        sbn.notification.extras?.let { builder.addExtras(it) } // copy first, explicit fields win
        builder.setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        // Key M0 hypothesis: does the rewritten notification still open the original chat?
        sbn.notification.contentIntent?.let { builder.setContentIntent(it) }
        if (event.bigText != null && decision.body == null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(event.bigText))
        }

        manager.notify(tag, id, builder.build())
    }

    fun forget(key: String) { tagIds.remove(key) }
}
