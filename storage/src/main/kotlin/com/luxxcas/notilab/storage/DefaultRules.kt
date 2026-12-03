package com.luxxcas.notilab.storage

import com.luxxcas.notilab.core.model.Condition
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.model.SoundProfile

/** M0 defaults. M1 will move these to user-editable config persisted as JSON. */
object DefaultRules {
    val profiles = listOf(
        SoundProfile("sound-normal", "普通", "notilab_normal"),
        SoundProfile("sound-silent", "静音", "notilab_silent", silent = true)
    )

    /** Critical packages never rewritten: calls, SMS, alarms, system UI. */
    val safetyPackages = setOf(
        "com.android.phone", "com.android.dialer", "com.google.android.dialer",
        "com.android.messaging", "com.google.android.apps.messaging",
        "com.android.deskclock", "com.google.android.deskclock", "com.android.systemui"
    )

    /** WeChat notifications containing ## or QQ mailbox reminder -> keep text, switch sound. */
    val all = listOf(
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
