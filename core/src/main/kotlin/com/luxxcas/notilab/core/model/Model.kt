package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

/** Pure notification snapshot. Platform objects (PendingIntent, icons) stay in :notification. */
@Serializable
data class NotificationEvent(
    val key: String,
    val packageName: String,
    val title: String,
    val body: String,
    val bigText: String? = null,
    val postedAt: Long,
    val ongoing: Boolean = false,
    val isGroupSummary: Boolean = false,
    val actionCount: Int = 0
) {
    fun fingerprint(): String = listOf(packageName, title, body, bigText.orEmpty()).joinToString("\u0001")
}

enum class TextField { TITLE, BODY, BIG_TEXT }
enum class TextMode { ANY, ALL }
enum class MatchMode { ALL, ANY }

/** Optional strategy for suppressing the source app's original notification sound. */
enum class SoundStrategy {
    /** Keep current behaviour: original sound and replacement sound may overlap. */
    NONE,
    /** Mute the notification stream briefly around the cancel+notify sequence. Experimental. */
    INSTANT_MUTE,
    /** Source app channel is muted by the user; NotiLab reposts every notification. */
    FULL_TAKEOVER
}

/** Evaluation context built from the event plus pure environment facts. */
data class EvaluationContext(
    val event: NotificationEvent,
    val nowMinuteOfDay: Int,
    val weekday: Int,
    val screenOn: Boolean? = null,
    val charging: Boolean? = null
)

/** Conditions own their evaluation: the engine never switches on condition type. */
@Serializable
sealed interface Condition {
    fun matches(ctx: EvaluationContext): Boolean

    @Serializable
    data class AppPackage(val packages: Set<String>, val exclude: Boolean = false) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean {
            val hit = ctx.event.packageName in packages
            return if (exclude) !hit else hit
        }
    }

    @Serializable
    data class TextMatch(
        val fields: Set<TextField> = setOf(TextField.TITLE, TextField.BODY, TextField.BIG_TEXT),
        val patterns: List<String>,
        val mode: TextMode = TextMode.ANY,
        val ignoreCase: Boolean = true,
        val negate: Boolean = false
    ) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean {
            val texts = fields.map { field ->
                when (field) {
                    TextField.TITLE -> ctx.event.title
                    TextField.BODY -> ctx.event.body
                    TextField.BIG_TEXT -> ctx.event.bigText.orEmpty()
                }
            }
            val normalized = if (ignoreCase) texts.map { it.lowercase() } else texts
            val needles = if (ignoreCase) patterns.map { it.lowercase() } else patterns
            val hit = when (mode) {
                TextMode.ANY -> needles.any { n -> n.isNotEmpty() && normalized.any { it.contains(n) } }
                TextMode.ALL -> needles.isNotEmpty() && needles.all { n -> normalized.any { it.contains(n) } }
            }
            return if (negate) !hit else hit
        }
    }

    @Serializable
    data class TimeWindow(val startMinute: Int, val endMinute: Int) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean {
            val now = ctx.nowMinuteOfDay
            return if (startMinute <= endMinute) now in startMinute..endMinute
            else now >= startMinute || now <= endMinute
        }
    }

    @Serializable
    data class Weekday(val days: Set<Int>) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean = ctx.weekday in days
    }

    @Serializable
    data class ScreenState(val on: Boolean) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean = ctx.screenOn == on
    }

    @Serializable
    data class PowerState(val charging: Boolean) : Condition {
        override fun matches(ctx: EvaluationContext): Boolean = ctx.charging == charging
    }
}

/** Actions describe intent only; side effects are applied by adapters. */
@Serializable
sealed interface RuleAction {
    @Serializable
    data class ReplaceContent(val titleTemplate: String? = null, val bodyTemplate: String? = null) : RuleAction

    @Serializable
    data class ReplaceSound(val profileId: String) : RuleAction

    @Serializable
    data object Suppress : RuleAction

    /** M2: forward the notification to a configured destination. No platform concepts here. */
    @Serializable
    data class Forward(val destinationId: String, val mode: ForwardMode = ForwardMode.VERBATIM) : RuleAction
}

enum class ForwardMode { OFF, VERBATIM, TEMPLATE }

@Serializable
data class Rule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val matchMode: MatchMode = MatchMode.ALL,
    val conditions: List<Condition> = emptyList(),
    val actions: List<RuleAction> = emptyList(),
    val stopOnMatch: Boolean = true,
    val categoryId: String? = null,
    val soundStrategy: SoundStrategy = SoundStrategy.NONE
)

@Serializable
data class KeywordCategory(
    val id: String,
    val label: String,
    val color: String = "#7F77DD"
)

@Serializable
data class SoundProfile(
    val id: String,
    val label: String,
    val channelId: String,
    val silent: Boolean = false
)

@Serializable
data class SoundBinding(
    val scope: BindingScope,
    val targetKey: String,
    val profileId: String,
    val enabled: Boolean = true
)

enum class BindingScope { GLOBAL, APP, CATEGORY, APP_CATEGORY }

data class ResolvedSound(val profileId: String?, val scope: BindingScope?)

/** Engine output. Pure data, no platform objects. */
data class ForwardRequest(
    val destinationId: String,
    val mode: ForwardMode = ForwardMode.VERBATIM
)

data class Decision(
    val matchedRuleId: String? = null,
    val categoryId: String? = null,
    val title: String? = null,
    val body: String? = null,
    val soundProfileId: String? = null,
    val suppress: Boolean = false,
    val soundStrategy: SoundStrategy = SoundStrategy.NONE,
    val forwardRequests: List<ForwardRequest> = emptyList()
) {
    val matched: Boolean get() = matchedRuleId != null
}
