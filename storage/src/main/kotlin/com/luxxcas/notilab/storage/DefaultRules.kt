package com.luxxcas.notilab.storage

import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.KeywordCategory
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundProfile

/** First-run defaults. Everything here becomes user-editable once persisted. */
object DefaultRules {
    val categories = listOf(KeywordCategory("cat-mail", "邮箱提醒"), KeywordCategory("cat-verify", "验证码"))

    val profiles = listOf(
        SoundProfile("sound-normal", "普通", "notilab_normal"),
        SoundProfile("sound-silent", "静音", "notilab_silent", silent = true)
    )

    /** M0 test sources. M1 will replace with the user-facing app picker. */
    val watchedPackages = setOf("com.tencent.mobileqq", "com.tencent.mm", "com.smjcco.wxpusher")

    /** Critical packages never rewritten: calls, SMS, alarms, system UI. */
    val safetyPackages = setOf(
        "com.android.phone", "com.android.dialer", "com.google.android.dialer",
        "com.android.messaging", "com.google.android.apps.messaging",
        "com.android.deskclock", "com.google.android.deskclock", "com.android.systemui"
    )

    /**
     * M0 verification rule: any message notification containing ## -> keep original text,
     * switch to the "normal" sound profile. Source apps include QQ, WeChat and WxPusher
     * so the three M0 hypotheses can be verified with whichever app is convenient.
     */
    val all = listOf(
        Rule(
            id = "rule-m0-keyword-sound",
            name = "## 关键词换音（M0 验证）",
            priority = 10,
            conditions = listOf(
                Condition.AppPackage(
                    setOf(
                        "com.tencent.mobileqq",
                        "com.tencent.mm",
                        "com.smjcco.wxpusher"
                    )
                ),
                Condition.TextMatch(patterns = listOf("##"))
            ),
            actions = listOf(
                RuleAction.ReplaceContent(titleTemplate = "{{title}}", bodyTemplate = "{{body}}"),
                RuleAction.ReplaceSound("sound-normal")
            )
        )
    )
}
