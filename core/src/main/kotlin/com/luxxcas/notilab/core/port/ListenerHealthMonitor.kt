/**
 * 通知使用权健康状态：暴露服务是否已连接供设置页显示。
 */
package com.luxxcas.notilab.core.port

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * True only while NotificationListenerService.onListenerConnected has fired.
 * The secure-setting "enabled listeners" list can contain a component that is
 * not actually bound, so it is not a reliable health signal on its own.
 */
class ListenerHealthMonitor {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    fun setConnected(value: Boolean) {
        _connected.value = value
    }
}
