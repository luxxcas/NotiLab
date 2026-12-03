package com.luxxcas.notilab.forwarding

import com.luxxcas.notilab.core.model.Decision

/** Platform adapters implement this in M2. M0 only defines the boundary. */
interface Forwarder {
    val type: DestinationType
    suspend fun send(payload: ForwardPayload): ForwardResult
}

enum class DestinationType { WXPUSHER, DINGTALK, WECOM }

data class ForwardPayload(val title: String, val body: String, val packageName: String)

enum class ForwardResult { SUCCESS, RETRYABLE, FATAL }

/** M2 will replace this stub with a compile-time exhaustive factory. */
object ForwarderRegistry {
    fun get(type: DestinationType): Forwarder? = when (type) {
        DestinationType.WXPUSHER -> null
        DestinationType.DINGTALK -> null
        DestinationType.WECOM -> null
    }
}
