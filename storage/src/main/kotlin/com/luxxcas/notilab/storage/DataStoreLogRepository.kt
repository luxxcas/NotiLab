/**
 * 记录仓库：用 DataStore 保存通知与处理阶段记录，支持清理和批量删除。
 */
package com.luxxcas.notilab.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.port.LogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

private val Context.logStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    by preferencesDataStore(name = "notilab_logs")

class DataStoreLogRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    private val limit: Int = 500,
) : LogRepository {
    private val logKey = stringPreferencesKey("entries_json")
    private val json = Json { ignoreUnknownKeys = true }
    private val entries = AtomicReference<List<LogEntry>>(emptyList())

    suspend fun loadInitial() {
        val stored = context.logStore.data.first()[logKey]
        val parsed = stored?.let {
            runCatching { json.decodeFromString(ListSerializer(LogEntry.serializer()), it) }.getOrNull()
        }.orEmpty()
        entries.set(parsed.take(limit))
    }

    override fun append(entry: LogEntry) {
        val withId = if (entry.id.isBlank()) entry.copy(id = UUID.randomUUID().toString()) else entry
        val next = buildList {
            add(withId)
            addAll(entries.get())
        }.take(limit)
        entries.set(next)
        scope.launch(Dispatchers.IO) {
            context.logStore.edit { it[logKey] = json.encodeToString(ListSerializer(LogEntry.serializer()), next) }
        }
    }

    override fun recent(limit: Int): List<LogEntry> = entries.get().take(limit)

    override fun delete(ids: Set<String>) {
        val next = entries.get().filterNot { it.id in ids }
        persist(next)
    }

    override fun pruneBefore(cutoffMillis: Long) {
        val next = entries.get().filter { it.at >= cutoffMillis }
        if (next.size != entries.get().size) persist(next)
    }

    private fun persist(next: List<LogEntry>) {
        entries.set(next)
        scope.launch(Dispatchers.IO) {
            context.logStore.edit { it[logKey] = json.encodeToString(ListSerializer(LogEntry.serializer()), next) }
        }
    }

    override fun clear() {
        entries.set(emptyList())
        scope.launch(Dispatchers.IO) { context.logStore.edit { it.remove(logKey) } }
    }
}
