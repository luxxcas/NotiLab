package com.luxxcas.notilab.core.port

import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.LogEntry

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
    fun clear()
}

interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = java.lang.System.currentTimeMillis()
}
