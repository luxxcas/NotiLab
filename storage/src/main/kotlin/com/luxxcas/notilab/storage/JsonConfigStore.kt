package com.luxxcas.notilab.storage

import android.content.Context
import com.luxxcas.notilab.core.port.AppSnapshot
import com.luxxcas.notilab.core.port.ConfigStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** M0 config: only minimal flags are persisted; rules stay as code defaults. No Room, no SQL. */
@Serializable
private data class StoredConfig(
    val watchedPackages: Set<String> = setOf("com.tencent.mm"),
    val shadowMode: Boolean = false
)

class JsonConfigStore(private val context: Context) : ConfigStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val file: File get() = File(context.filesDir, "notilab_config.json")

    private var current: AppSnapshot = load()

    private fun load(): AppSnapshot {
        val stored = runCatching {
            if (file.exists()) json.decodeFromString<StoredConfig>(file.readText()) else null
        }.getOrNull() ?: StoredConfig()
        return AppSnapshot(
            rules = DefaultRules.all,
            profiles = DefaultRules.profiles,
            watchedPackages = DefaultRules.watchedPackages,
            shadowMode = stored.shadowMode,
            watchAll = false,
            safetyExempt = DefaultRules.safetyPackages
        )
    }

    override fun snapshot(): AppSnapshot = current

    @Synchronized
    override fun update(transform: (AppSnapshot) -> AppSnapshot) {
        current = transform(current)
        runCatching {
            file.writeText(json.encodeToString(StoredConfig(current.watchedPackages, current.shadowMode)))
        }
    }
}
