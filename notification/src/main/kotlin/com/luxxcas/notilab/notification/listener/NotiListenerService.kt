package com.luxxcas.notilab.notification.listener

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.notification.R
import com.luxxcas.notilab.notification.capture.CaptureCoordinator
import com.luxxcas.notilab.notification.capture.DiagLog

/** Thin entry: normalize only, delegate to the coordinator. No rule logic here. */
class NotiListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        DiagLog.add("NLS connected")
        ListenerRegistry.onConnected(this)
    }

    override fun onListenerDisconnected() {
        ListenerRegistry.onDisconnected()
        ListenerRegistry.coordinator?.onServiceLost()
        DiagLog.add("NLS disconnected")
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val coordinator = ListenerRegistry.coordinator ?: return
        val extras = sbn.notification.extras ?: return
        val flags = sbn.notification.flags
        val event = NotificationEvent(
            key = sbn.key,
            packageName = sbn.packageName,
            title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty(),
            body = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty(),
            bigText = extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString(),
            postedAt = sbn.postTime,
            ongoing = flags and android.app.Notification.FLAG_ONGOING_EVENT != 0,
            isGroupSummary = flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0,
            actionCount = sbn.notification.actions?.size ?: 0
        )
        coordinator.onPosted(sbn, event)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        ListenerRegistry.coordinator?.onRemoved(sbn.key)
    }
}

object ListenerRegistry {
    @Volatile var coordinator: CaptureCoordinator? = null
    private var service: NotiListenerService? = null

    @Volatile var connected: Boolean = false
        private set

    fun onConnected(svc: NotiListenerService) { service = svc; connected = true }
    fun onDisconnected() { service = null; connected = false }
    fun cancel(key: String) { service?.cancelNotification(key) }
}
