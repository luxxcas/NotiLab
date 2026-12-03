package com.luxxcas.notilab.core

import com.luxxcas.notilab.core.engine.RuleEngineImpl
import com.luxxcas.notilab.core.engine.SoundResolver
import com.luxxcas.notilab.core.model.BindingScope
import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.EvaluationContext
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoreTest {
    private fun ctx(body: String) = EvaluationContext(
        event = NotificationEvent("k", "com.tencent.mm", "微信", body, null, 0L),
        nowMinuteOfDay = 600,
        weekday = 1
    )

    @Test
    fun `wechat mail keyword matches`() {
        val rule = Rule(
            id = "r1", name = "mail", priority = 10,
            conditions = listOf(
                Condition.AppPackage(setOf("com.tencent.mm")),
                Condition.TextMatch(patterns = listOf("##", "QQ邮箱提醒"))
            ),
            actions = listOf(RuleAction.ReplaceSound("sp-mail"))
        )
        val d = RuleEngineImpl().evaluate(ctx("QQ邮箱提醒: 你好"), listOf(rule))
        assertTrue(d.matched)
        assertEquals("sp-mail", d.soundProfileId)
    }

    @Test
    fun `non matching notification stays original`() {
        val rule = Rule(
            id = "r1", name = "mail",
            conditions = listOf(Condition.TextMatch(patterns = listOf("##"))),
            actions = listOf(RuleAction.Suppress)
        )
        val d = RuleEngineImpl().evaluate(ctx("普通消息"), listOf(rule))
        assertEquals(null, d.matchedRuleId)
    }

    @Test
    fun `sound binding precedence`() {
        val bindings = listOf(
            SoundBinding(BindingScope.GLOBAL, "", "global"),
            SoundBinding(BindingScope.APP, "com.tencent.mm", "app"),
            SoundBinding(BindingScope.CATEGORY, "mail", "cat"),
            SoundBinding(BindingScope.APP_CATEGORY, "com.tencent.mm|mail", "appcat")
        )
        val r = SoundResolver()
        assertEquals("appcat", r.resolve("com.tencent.mm", "mail", null, bindings).profileId)
        assertEquals("cat", r.resolve("com.other", "mail", null, bindings).profileId)
        assertEquals("app", r.resolve("com.tencent.mm", null, null, bindings).profileId)
        assertEquals("override", r.resolve("com.tencent.mm", "mail", "override", bindings).profileId)
    }
}
