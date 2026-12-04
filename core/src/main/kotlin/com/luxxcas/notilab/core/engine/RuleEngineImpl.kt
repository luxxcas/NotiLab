package com.luxxcas.notilab.core.engine

import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.Decision
import com.luxxcas.notilab.core.model.EvaluationContext
import com.luxxcas.notilab.core.model.ForwardRequest
import com.luxxcas.notilab.core.model.MatchMode
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.port.RuleEngine

/** Traversal and aggregation only. No switches on condition or action type. */
class RuleEngineImpl : RuleEngine {
    override fun evaluate(ctx: EvaluationContext, rules: List<Rule>): Decision {
        val enabled = rules.filter { it.enabled }.sortedByDescending { it.priority }
        for (rule in enabled) {
            val matched = when (rule.matchMode) {
                MatchMode.ALL -> rule.conditions.all { it.matches(ctx) }
                MatchMode.ANY -> rule.conditions.any { it.matches(ctx) }
            }
            if (!matched) continue

            var decision = Decision(
                matchedRuleId = rule.id,
                categoryId = rule.categoryId,
                soundStrategy = rule.soundStrategy
            )
            for (action in rule.actions) {
                decision = when (action) {
                    is RuleAction.ReplaceContent -> decision.copy(
                        title = action.titleTemplate?.let { render(it, ctx) },
                        body = action.bodyTemplate?.let { render(it, ctx) }
                    )
                    is RuleAction.ReplaceSound -> decision.copy(soundProfileId = action.profileId)
                    is RuleAction.Suppress -> decision.copy(suppress = true)
                    is RuleAction.Forward -> decision.copy(
                        forwardRequests = decision.forwardRequests +
                            ForwardRequest(action.destinationId, action.mode)
                    )
                }
            }
            return decision
        }
        return Decision()
    }

    private fun render(template: String, ctx: EvaluationContext): String {
        val e = ctx.event
        return template
            .replace("{{title}}", e.title)
            .replace("{{body}}", e.body)
            .replace("{{bigText}}", e.bigText.orEmpty())
            .replace("{{package}}", e.packageName)
    }
}
