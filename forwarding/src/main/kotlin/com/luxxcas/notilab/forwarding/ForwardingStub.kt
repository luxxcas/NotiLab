package com.luxxcas.notilab.forwarding

import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.port.LogRepository
import java.util.UUID

/** The rule action is visible in the UI, but delivery is intentionally unimplemented. */
class ForwardingStub(private val logRepository: LogRepository) {
    val isAvailable: Boolean = false

    fun recordPlaceholder(ruleName: String) {
        logRepository.append(
            LogEntry(
                id = UUID.randomUUID().toString(),
                at = System.currentTimeMillis(),
                packageName = "",
                ruleName = ruleName,
                stage = "转发占位",
                detail = "转发功能尚未启用",
            ),
        )
    }
}
