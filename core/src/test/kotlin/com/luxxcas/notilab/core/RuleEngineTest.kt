/**
 * 规则引擎单元测试：覆盖条件组合、优先级与动作结果。
 */
package com.luxxcas.notilab.core

import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.ForwardTarget
import com.luxxcas.notilab.core.model.ForwardingConfig
import com.luxxcas.notilab.core.model.MatchField
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private val engine = RuleEngine()

    private fun event(
        packageName: String = "com.example.chat",
        title: String = "Alice",
        text: String = "hello world",
        marker: Boolean = false,
    ) = NotificationEvent(
        key = "0|$packageName|1",
        packageName = packageName,
        id = 1,
        tag = null,
        title = title,
        text = text,
        subText = null,
        bigText = null,
        category = "msg",
        isOngoing = false,
        isGroupSummary = false,
        postedAt = 1L,
        marker = marker,
    )

    private fun rule(
        id: String = "r1",
        packages: Set<String> = emptySet(),
        condition: Condition = Condition.Keyword("hello"),
        actions: List<RuleAction> = listOf(RuleAction.Rewrite("新:\$title", "新:\$text"), RuleAction.Silence),
        priority: Int = 0,
    ) = Rule(id, id, true, packages, condition, actions, priority)

    @Test
    fun keywordMatchesTextAndTemplatesAreRendered() {
        val evaluation = engine.evaluate(event(), AppConfig(rules = listOf(rule())), "com.luxxcas.notilab")
        assertTrue(evaluation.matched)
        assertEquals("新:Alice", evaluation.title)
        assertEquals("新:hello world", evaluation.text)
        assertEquals("notilab_rule_r1", evaluation.channelId)
    }

    @Test
    fun rulesForOtherAppsDoNotInterfere() {
        val rules = listOf(
            rule("chat", setOf("com.example.chat")),
            rule("mail", setOf("com.example.mail"), Condition.Keyword("hello")),
        )
        val evaluation = engine.evaluate(event(), AppConfig(rules = rules), "com.luxxcas.notilab")
        assertTrue(evaluation.matched)
        assertEquals("chat", evaluation.rule?.id)
    }

    @Test
    fun lowerPriorityWins() {
        val rules = listOf(rule("low", priority = 0), rule("high", priority = 10))
        assertEquals("low", engine.evaluate(event(), AppConfig(rules = rules), "self").rule?.id)
    }

    @Test
    fun protectedPackagesAndRepostedNotificationsAreSkipped() {
        assertTrue(engine.evaluate(event(packageName = "com.android.phone"), AppConfig(rules = listOf(rule())), "self").reasons.contains("protected-package"))
        assertTrue(engine.evaluate(event(marker = true), AppConfig(rules = listOf(rule())), "self").reasons.contains("already-rewritten"))
    }

    @Test
    fun suppressDoesNotRepost() {
        val evaluation = engine.evaluate(
            event(),
            AppConfig(rules = listOf(rule(actions = listOf(RuleAction.Suppress)))),
            "self",
        )
        assertTrue(evaluation.matched)
        assertTrue(evaluation.suppress)
        assertFalse(evaluation.shouldRepost)
    }

    @Test
    fun suppressWithForwardKeepsForwardFlag() {
        val evaluation = engine.evaluate(
            event(),
            AppConfig(rules = listOf(rule(actions = listOf(RuleAction.Suppress, RuleAction.Forward)))),
            "self",
        )
        assertTrue(evaluation.suppress)
        assertTrue(evaluation.forwardPlaceholder)
        assertTrue(evaluation.shouldRepost)
    }

    @Test
    fun compositeConditionsAreExhaustive() {
        val condition = Condition.AllOf(
            listOf(
                Condition.Keyword("hello", MatchField.TEXT),
                Condition.AnyOf(listOf(Condition.Keyword("alice"), Condition.Category(setOf("msg")))),
            ),
        )
        assertTrue(engine.evaluate(event(), AppConfig(rules = listOf(rule(condition = condition))), "self").matched)
    }

    @Test
    fun configRoundTripPreservesRuleActions() {
        val config = AppConfig(rules = listOf(rule()))
        assertEquals(config, ConfigCodec.decode(ConfigCodec.encode(config)))
    }

    @Test
    fun configRoundTripPreservesForwardingSettingsWithoutToken() {
        val config = AppConfig(
            forwarding = ForwardingConfig(
                enabled = true,
                target = ForwardTarget(platform = "wxpusher", mode = "topic", address = "49120"),
            ),
        )
        val encoded = ConfigCodec.encode(config)
        assertFalse(encoded.contains("AT_"))
        val decoded = ConfigCodec.decode(encoded)
        assertTrue(decoded.forwarding.enabled)
        assertEquals("49120", decoded.forwarding.platforms["wxpusher"]?.target)
    }
}
