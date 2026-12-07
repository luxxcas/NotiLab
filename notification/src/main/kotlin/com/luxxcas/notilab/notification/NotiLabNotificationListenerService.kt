package com.luxxcas.notilab.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotiLabNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        if (posted.packageName == packageName) return
        val processor = (application as? NotificationProcessorProvider)?.notificationProcessor ?: return
        processor.onNotificationPosted(posted, this)
    }
}
