/**
 * Application 入口：初始化依赖容器并注册通知监听器健康检查。
 */
package com.luxxcas.notilab.app

import android.app.Application
import com.luxxcas.notilab.core.port.ListenerHealthMonitor
import com.luxxcas.notilab.notification.NotificationProcessor
import com.luxxcas.notilab.notification.NotificationProcessorProvider

class NotiLabApp : Application(), NotificationProcessorProvider {
    lateinit var container: AppContainer
        private set

    override val notificationProcessor: NotificationProcessor
        get() = container.notificationProcessor

    override val listenerHealth: ListenerHealthMonitor
        get() = container.listenerHealth

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.init { /* state flows update themselves */ }
    }
}
