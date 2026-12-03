package com.luxxcas.notilab.storage

import android.content.Context
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.model.SoundProfile
import com.luxxcas.notilab.core.port.AppSnapshot
import com.luxxcas.notilab.core.port.ConfigStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.subclass
import java.io.File

@Serializable
private data class StoredConfig(
    val rules: List<Rule> = emptyList(),
    val profiles: List<SoundProfile> = emptyList(),
    val bindings: List<SoundBinding> = emptyList(),
    val watchedPackages: Set<String> = emptySet(),
    val shadowMode: Boolean = false
)

/** Immutable in-memory snapshot, JSON file persistence. No Room, no SQL migrations. */
class JsonConfigStore(private val context: Context) : ConfigStore {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        serializersModule = kotlinx.serialization.modules.SerializersModule {
            polymorphic(Condition::class) {
                subclass(Condition.AppPackage::class)
                subclass(Condition.TextMatch::class)
                subclass(Condition.TimeWindow::class)
                subclass(Condition.Weekday::class)
            }
            polymorphic(RuleAction::class) {
                subclass(RuleAction.ReplaceContent::class)
                subclass(RuleAction.ReplaceSound::class)
                subclass(RuleAction.Suppress::class)
            }
        }
    }

    private val file: File get() = File(context.filesDir, "notilab_config.json")
    private var current: AppSnapshot = load()
    private val listeners = mutableListOf<(AppSnapshot) -> Unit>()

    private fun load(): AppSnapshot {
        val text = runCatching { if (file.exists()) file.readText() else null }.getOrNull() ?: return defaultSnapshot()
        val stored = runCatching { json.decodeFromString<StoredConfig>(text) }.getOrNull() ?: return defaultSnapshot()
        return AppSnapshot(
            rules = stored.rules,
            profiles = stored.profiles.ifEmpty { defaultProfiles() },
            bindings = stored.bindings,
            watchedPackages = stored.watchedPackages,
            shadowMode = stored.shadowMode,
            safetyExempt = SAFETY_PACKAGES
        )
    }

    private fun defaultSnapshot() = AppSnapshot(
        rules = DEFAULT_RULES,
        profiles = defaultProfiles(),
        watchedPackages = setOf("com.tencent.mm"),
        safetyExempt = SAFETY_PACKAGES
    )

    private fun defaultProfiles() = listOf(
        SoundProfile("sound-normal", "普通", "notilab_normal"),
        SoundProfile("sound-silent", "静音", "notilab_silent", silent = true)
    )

    override fun snapshot(): AppSnapshot = current

    @Synchronized
    override fun update(transform: (AppSnapshot) -> AppSnapshot) {
        current = transform(current)
        val stored = StoredConfig(
            rules = current.rules,
            profiles = current.profiles,
            bindings = current.bindings,
            watchedPackages = current.watchedPackages,
            shadowMode = current.shadowMode
        )
        runCatching { file.writeText(json.encodeToString(stored)) }
        listeners.toList().forEach { runCatching { it(current) } }
    }

    fun addListener(listener: (AppSnapshot) -> Unit) { listeners.add(listener) }

    companion object {
        /** Default: do not touch calls, SMS, alarms, system updates. */
        val SAFETY_PACKAGES = setOf(
            "com.android.phone", "com.android.dialer", "com.google.android.dialer",
            "com.android.messaging", "com.google.android.apps.messaging",
            "com.android.deskclock", "com.google.android.deskclock",
            "com.android.systemui"
        )

        /** M0 verification rule: WeChat notifications containing ## or QQ mailbox reminder. */
        val DEFAULT_RULES = listOf(
            Rule(
                id = "rule-m0-wechat-mail",
                name = "微信邮箱提醒换音",
                priority = 10,
                conditions = listOf(
                    Condition.AppPackage(setOf("com.tencent.mm")),
                    Condition.TextMatch(patterns = listOf("##", "QQ邮箱提醒"))
                ),
                actions = listOf(
                    RuleAction.ReplaceContent(titleTemplate = "{{title}}", bodyTemplate = "{{body}}"),
                    RuleAction.ReplaceSound("sound-normal")
                )
            )
        )
    }
}
