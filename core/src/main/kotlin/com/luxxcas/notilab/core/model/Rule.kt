/**
 * 规则模型：条件与动作均为 sealed 类型，新增分支由编译器提示补齐。
 */
package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Rule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    /** Empty means "all source apps" — there is no global app gate. */
    val sourcePackages: Set<String> = emptySet(),
    val condition: Condition = Condition.Always,
    val actions: List<RuleAction> = listOf(RuleAction.Rewrite(), RuleAction.Silence),
    val priority: Int = 0,
    /** Platform ids selected by the user; forwarding happens only for these. */
    val forwardPlatforms: Set<String> = emptySet(),
    /** Forward without changing, suppressing or reposting the local notification. */
    val forwardOnly: Boolean = false,
)

@Serializable
enum class MatchField { TITLE, TEXT, ALL }

/** Conditions are a sealed hierarchy so UI forms and evaluation are exhaustive. */
@Serializable
sealed interface Condition {
    @Serializable
    data object Always : Condition

    @Serializable
    data class Keyword(
        val value: String,
        val field: MatchField = MatchField.ALL,
        val caseSensitive: Boolean = false,
    ) : Condition

    @Serializable
    data class Category(val values: Set<String>) : Condition

    @Serializable
    data class AllOf(val items: List<Condition>) : Condition

    @Serializable
    data class AnyOf(val items: List<Condition>) : Condition
}

/** Actions are sealed too; adding one forces every factory/UI to handle it. */
@Serializable
sealed interface RuleAction {
    /** Replace title/body. Null template keeps the original field. */
    @Serializable
    data class Rewrite(val title: String? = null, val body: String? = null) : RuleAction

    /** Repost on this rule's channel; the channel is silent until user changes it. */
    @Serializable
    data object Silence : RuleAction

    /** Cancel the original and do not repost anything. */
    @Serializable
    data object Suppress : RuleAction

    /** Reserved entry point; intentionally does nothing in this release. */
    @Serializable
    data object Forward : RuleAction
}
