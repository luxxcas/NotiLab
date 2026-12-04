package com.luxxcas.notilab.storage

import android.content.Context
import com.luxxcas.notilab.core.model.KeywordCategory
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.model.SoundProfile
import com.luxxcas.notilab.core.port.AppSnapshot
import com.luxxcas.notilab.core.port.ConfigStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Immutable snapshot + JSON file. Sealed subtypes serialize polymorphically without a module. */
class JsonConfigStore(private val context: Context) : ConfigStore {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val file: File get() = File(context.filesDir, "notilab_config.json")

    private var data: ConfigData = load()
    private val listeners = mutableListOf<(AppSnapshot) -> Unit>()

    private fun load(): ConfigData {
        if (!file.exists()) return defaultData()
        return runCatching { json.decodeFromString<ConfigData>(file.readText()) }
            .getOrNull()?.takeIf { it.schemaVersion == 2 } ?: defaultData()
    }

    private fun defaultData() = ConfigData(
        rules = DefaultRules.all,
        profiles = DefaultRules.profiles,
        categories = DefaultRules.categories,
        watchedPackages = DefaultRules.watchedPackages,
        safetyExempt = DefaultRules.safetyPackages
    )

    private fun persist() { runCatching { file.writeText(json.encodeToString(data)) } }
    private fun publish() { val snap = snapshot(); listeners.toList().forEach { runCatching { it(snap) } } }

    override fun snapshot(): AppSnapshot = AppSnapshot(
        rules = data.rules,
        profiles = data.profiles,
        categories = data.categories,
        bindings = data.bindings,
        watchedPackages = data.watchedPackages,
        watchAll = data.watchAll,
        shadowMode = data.shadowMode,
        safetyExempt = data.safetyExempt,
        privacyAck = data.privacyAck,
        logEnabled = data.logEnabled,
        nativeSoundStrategy = data.nativeSoundStrategy
    )

    @Synchronized
    override fun update(transform: (AppSnapshot) -> AppSnapshot) {
        val next = transform(snapshot())
        data = data.copy(
            rules = next.rules,
            profiles = next.profiles,
            categories = next.categories,
            bindings = next.bindings,
            watchedPackages = next.watchedPackages,
            watchAll = next.watchAll,
            shadowMode = next.shadowMode,
            safetyExempt = next.safetyExempt,
            privacyAck = next.privacyAck,
            logEnabled = next.logEnabled,
            nativeSoundStrategy = next.nativeSoundStrategy
        )
        persist(); publish()
    }

    fun addListener(l: (AppSnapshot) -> Unit) { listeners.add(l) }

    @Synchronized fun upsertRule(rule: Rule) {
        data = data.copy(rules = data.rules.filterNot { it.id == rule.id } + rule); persist(); publish()
    }
    @Synchronized fun deleteRule(id: String) {
        data = data.copy(rules = data.rules.filterNot { it.id == id }); persist(); publish()
    }
    @Synchronized fun upsertProfile(p: SoundProfile) {
        data = data.copy(profiles = data.profiles.filterNot { it.id == p.id } + p); persist(); publish()
    }
    @Synchronized fun deleteProfile(id: String) {
        data = data.copy(
            profiles = data.profiles.filterNot { it.id == id },
            bindings = data.bindings.filterNot { it.profileId == id }
        ); persist(); publish()
    }
    @Synchronized fun upsertCategory(c: KeywordCategory) {
        data = data.copy(categories = data.categories.filterNot { it.id == c.id } + c); persist(); publish()
    }
    @Synchronized fun deleteCategory(id: String) {
        data = data.copy(
            categories = data.categories.filterNot { it.id == id },
            bindings = data.bindings.filterNot { it.targetKey == id },
            rules = data.rules.map { r -> if (r.categoryId == id) r.copy(categoryId = null) else r }
        ); persist(); publish()
    }
    @Synchronized fun upsertBinding(b: SoundBinding) {
        data = data.copy(bindings = data.bindings.filterNot { it.scope == b.scope && it.targetKey == b.targetKey } + b)
        persist(); publish()
    }
    @Synchronized fun setWatched(packages: Set<String>) {
        data = data.copy(watchedPackages = packages); persist(); publish()
    }
    @Synchronized fun setFlag(shadow: Boolean? = null, log: Boolean? = null, privacy: Boolean? = null) {
        data = data.copy(
            shadowMode = shadow ?: data.shadowMode,
            logEnabled = log ?: data.logEnabled,
            privacyAck = privacy ?: data.privacyAck
        ); persist(); publish()
    }

    fun exportJson(): String = json.encodeToString(data)
    @Synchronized fun importJson(text: String): Result<Unit> = runCatching {
        data = json.decodeFromString<ConfigData>(text); persist(); publish()
    }
}
