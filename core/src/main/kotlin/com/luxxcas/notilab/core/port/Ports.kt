package com.luxxcas.notilab.core.port

import com.luxxcas.notilab.core.model.Decision
import com.luxxcas.notilab.core.model.EvaluationContext
import com.luxxcas.notilab.core.model.KeywordCategory
import com.luxxcas.notilab.core.model.ResolvedSound
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.SoundStrategy
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.model.SoundProfile

interface RuleEngine {
    fun evaluate(ctx: EvaluationContext, rules: List<Rule>): Decision
}

interface SoundProfileResolver {
    fun resolve(
        packageName: String,
        categoryId: String?,
        ruleOverrideProfileId: String?,
        bindings: List<SoundBinding>
    ): ResolvedSound
}

/** The rewrite side effect. Implemented by :notification. */
interface NotificationSink {
    fun apply(decision: Decision): Result<Unit>
}

/** Immutable config snapshot holder. Implemented by :storage. */
interface ConfigStore {
    fun snapshot(): AppSnapshot
    fun update(transform: (AppSnapshot) -> AppSnapshot)
}

data class AppSnapshot(
    val rules: List<Rule> = emptyList(),
    val profiles: List<SoundProfile> = emptyList(),
    val categories: List<KeywordCategory> = emptyList(),
    val bindings: List<SoundBinding> = emptyList(),
    val watchedPackages: Set<String> = emptySet(),
    val watchAll: Boolean = false,
    val shadowMode: Boolean = false,
    val safetyExempt: Set<String> = emptySet(),
    val privacyAck: Boolean = false,
    val logEnabled: Boolean = true,
    val nativeSoundStrategy: SoundStrategy = SoundStrategy.NONE
)
