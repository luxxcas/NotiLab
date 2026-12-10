/**
 * 配置仓库：用 DataStore 持久化配置，并在内存中提供只读快照。
 */
package com.luxxcas.notilab.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.luxxcas.notilab.core.ConfigCodec
import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.port.ConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

private val Context.configStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    by preferencesDataStore(name = "notilab_config")

/**
 * In-memory snapshot for the NLS fast path; DataStore writes happen off-thread.
 * Config reads inside onNotificationPosted never touch disk.
 */
class DataStoreConfigRepository(
    private val context: Context,
    private val scope: CoroutineScope,
) : ConfigRepository {
    private val configKey = stringPreferencesKey("config_json")
    private val current = AtomicReference(AppConfig())

    suspend fun loadInitial() {
        val stored = context.configStore.data.first()[configKey]
        current.set(stored?.let { raw -> runCatching { ConfigCodec.decode(raw) }.getOrNull() } ?: AppConfig())
    }

    override fun snapshot(): AppConfig = current.get()

    override fun update(config: AppConfig) {
        current.set(config)
        scope.launch(Dispatchers.IO) {
            context.configStore.edit { it[configKey] = ConfigCodec.encode(config) }
        }
    }

    override fun replaceAll(json: String): Result<Unit> = runCatching {
        update(ConfigCodec.decode(json))
    }

    override fun exportJson(): String = ConfigCodec.encode(current.get())
}
