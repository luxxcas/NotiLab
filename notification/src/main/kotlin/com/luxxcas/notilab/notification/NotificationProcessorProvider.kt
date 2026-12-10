/**
 * 处理器提供接口：解耦通知服务与应用容器。
 */
package com.luxxcas.notilab.notification

import com.luxxcas.notilab.core.port.ListenerHealthMonitor

/** Implemented by Application so the platform service never depends on :app. */
interface NotificationProcessorProvider {
    val notificationProcessor: NotificationProcessor
    val listenerHealth: ListenerHealthMonitor
}
