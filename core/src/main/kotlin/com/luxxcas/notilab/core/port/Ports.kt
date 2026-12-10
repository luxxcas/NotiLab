/**
 * 端口接口：定义仓库、转发网关与健康监听到上层之间的边界。
 */
package com.luxxcas.notilab.core.port

import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.ForwardingConfig
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule

/** Config snapshots are read on the NLS callback; persistence is asynchronous. */
interface ConfigRepository {
    fun snapshot(): AppConfig
    fun update(config: AppConfig)
    fun replaceAll(json: String): Result<Unit>
    fun exportJson(): String
}

interface LogRepository {
    fun append(entry: LogEntry)
    fun recent(limit: Int): List<LogEntry>
    fun delete(ids: Set<String>)
    fun pruneBefore(cutoffMillis: Long)
    fun clear()
}

data class ForwardResult(val success: Boolean, val detail: String, val platform: String = "")

/** Implemented by :forwarding; credentials are owned by the adapter, not the config. */
interface ForwardingGateway {
    fun enqueue(
        event: NotificationEvent,
        rule: Rule,
        config: ForwardingConfig,
        onResult: (List<ForwardResult>) -> Unit,
    )
}

interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = java.lang.System.currentTimeMillis()
}
