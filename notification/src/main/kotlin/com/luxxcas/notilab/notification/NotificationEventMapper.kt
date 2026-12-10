/**
 * 通知映射器：把 StatusBarNotification 转成平台无关的纯数据事件。
 */
package com.luxxcas.notilab.notification

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.luxxcas.notilab.core.model.NotificationEvent

object NotificationEventMapper {
    const val MARKER_KEY = "notilab_rewritten"

    fun map(sbn: StatusBarNotification): NotificationEvent {
        val extras = sbn.notification.extras
        fun text(key: String): String? = extras?.getCharSequence(key)?.toString()
        val flags = sbn.notification.flags
        return NotificationEvent(
            key = sbn.key,
            packageName = sbn.packageName,
            id = sbn.id,
            tag = sbn.tag,
            title = text(Notification.EXTRA_TITLE),
            text = text(Notification.EXTRA_TEXT),
            subText = text(Notification.EXTRA_SUB_TEXT),
            bigText = text(Notification.EXTRA_BIG_TEXT),
            category = sbn.notification.category,
            isOngoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
            isGroupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
            postedAt = sbn.postTime,
            marker = extras?.getBoolean(MARKER_KEY, false) == true,
        )
    }
}
