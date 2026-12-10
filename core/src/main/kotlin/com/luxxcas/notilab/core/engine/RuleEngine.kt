/**
 * 规则引擎：按安全白名单、来源应用、关键词、类别和优先级求值得出动作。
 */
package com.luxxcas.notilab.core.engine

import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.MatchField
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.policy.SafePackages

data class Evaluation(
    val matched: Boolean,
    val rule: Rule? = null,
    val suppress: Boolean = false,
    val shouldRepost: Boolean = false,
    val title: String? = null,
    val text: String? = null,
    val channelId: String? = null,
    val forwardPlaceholder: Boolean = false,
    val passthroughForward: Boolean = false,
    val reasons: List<String> = emptyList(),
) {
    companion object {
        fun skipped(reason: String) = Evaluation(matched = false, reasons = listOf(reason))
    }
}

/**
 * Pure decision function. It never performs I/O and never throws to callers:
 * any failure yields "do nothing", so the original notification survives.
 */
class RuleEngine {
    /** 对一条通知求值；返回是否命中、要执行的动作以及面向用户的原因说明。 */
    fun evaluate(event: NotificationEvent, config: AppConfig, selfPackage: String): Evaluation =
        runCatching { decide(event, config, selfPackage) }
            .getOrElse { Evaluation.skipped("engine-error:${it.javaClass.simpleName}") }

    private fun decide(event: NotificationEvent, config: AppConfig, selfPackage: String): Evaluation {
        if (event.marker) return Evaluation.skipped("already-rewritten")
        if (event.isOngoing || event.isGroupSummary) return Evaluation.skipped("ongoing-or-group")
        if (event.packageName == selfPackage) return Evaluation.skipped("self")
        if (SafePackages.isProtected(event.packageName)) return Evaluation.skipped("protected-package")

        val ordered = config.rules.filter { it.enabled }.sortedBy { it.priority }
        for (rule in ordered) {
            if (rule.sourcePackages.isNotEmpty() && event.packageName !in rule.sourcePackages) continue
            if (!matches(rule.condition, event)) continue

            if (rule.forwardOnly) {
                return Evaluation(
                    matched = true,
                    rule = rule,
                    forwardPlaceholder = rule.actions.any { it is RuleAction.Forward },
                    passthroughForward = true,
                    reasons = listOf("matched:${rule.id}", "forward-only"),
                )
            }

            val suppress = rule.actions.any { it is RuleAction.Suppress }
            val rewrite = rule.actions.filterIsInstance<RuleAction.Rewrite>().firstOrNull()
            val silence = rule.actions.any { it is RuleAction.Silence }
            val forward = rule.actions.any { it is RuleAction.Forward }
            val newTitle = rewrite?.let { TemplateRenderer.render(it.title, event) }
            val newBody = rewrite?.let { TemplateRenderer.render(it.body, event) }

            return Evaluation(
                matched = true,
                rule = rule,
                suppress = suppress,
                shouldRepost = silence || rewrite != null || forward,
                title = newTitle ?: event.title,
                text = newBody ?: event.text,
                channelId = "notilab_rule_${rule.id}",
                forwardPlaceholder = forward,
                reasons = buildList {
                    add("matched:${rule.id}")
                    if (suppress) add("suppress")
                    if (silence) add("channel:${rule.id}")
                    if (forward) add("forward-placeholder")
                },
            )
        }
        return Evaluation.skipped("no-match")
    }

    private fun matches(condition: Condition, event: NotificationEvent): Boolean = when (condition) {
        Condition.Always -> true
        is Condition.Keyword -> {
            val raw = when (condition.field) {
                MatchField.TITLE -> event.title.orEmpty()
                MatchField.TEXT -> listOfNotNull(event.text, event.subText, event.bigText).joinToString("\n")
                MatchField.ALL -> event.searchableText()
            }
            val haystack = if (condition.caseSensitive) raw else raw.lowercase()
            val needle = if (condition.caseSensitive) condition.value else condition.value.lowercase()
            condition.value.isNotBlank() && haystack.contains(needle)
        }
        is Condition.Category -> event.category != null && event.category in condition.values
        is Condition.AllOf -> condition.items.isNotEmpty() && condition.items.all { matches(it, event) }
        is Condition.AnyOf -> condition.items.isNotEmpty() && condition.items.any { matches(it, event) }
    }
}
