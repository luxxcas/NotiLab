/**
 * 通知监听服务：接收系统通知回调并委托给快速处理器。
 */
package com.luxxcas.notilab.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotiLabNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        (application as? NotificationProcessorProvider)?.listenerHealth?.setConnected(true)
    }

    override fun onListenerDisconnected() {
        (application as? NotificationProcessorProvider)?.listenerHealth?.setConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        if (posted.packageName == packageName) return
        val processor = (application as? NotificationProcessorProvider)?.notificationProcessor ?: return
        processor.onNotificationPosted(posted, this)
    }
}
