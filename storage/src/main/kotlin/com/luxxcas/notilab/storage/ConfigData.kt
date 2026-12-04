package com.luxxcas.notilab.storage

import com.luxxcas.notilab.core.model.KeywordCategory
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.model.SoundProfile
import com.luxxcas.notilab.core.model.SoundStrategy
import kotlinx.serialization.Serializable

/** Persisted config. Sealed types (Condition/RuleAction) are auto-polymorphic: no module registration needed. */
@Serializable
data class ConfigData(
    val schemaVersion: Int = 2,
    val rules: List<Rule> = emptyList(),
    val profiles: List<SoundProfile> = emptyList(),
    val categories: List<KeywordCategory> = emptyList(),
    val bindings: List<SoundBinding> = emptyList(),
    val watchedPackages: Set<String> = emptySet(),
    val watchAll: Boolean = false,
    val shadowMode: Boolean = false,
    val privacyAck: Boolean = false,
    val logEnabled: Boolean = true,
    val safetyExempt: Set<String> = emptySet(),
    val nativeSoundStrategy: SoundStrategy = SoundStrategy.NONE
)
