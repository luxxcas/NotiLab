/**
 * 模板渲染：把通知字段与占位符替换为规则指定的新文案。
 */
package com.luxxcas.notilab.core.engine

import com.luxxcas.notilab.core.model.NotificationEvent

/** Tiny, deterministic template language: no reflection, no script evaluation. */
object TemplateRenderer {
    fun render(template: String?, event: NotificationEvent): String? {
        if (template == null) return null
        return template
            .replace("\$title", event.title.orEmpty())
            .replace("\$text", event.text.orEmpty())
            .replace("\$subtext", event.subText.orEmpty())
            .replace("\$bigtext", event.bigText.orEmpty())
            .replace("\$package", event.packageName)
            .replace("*title*", event.title.orEmpty())
            .replace("*text*", event.text.orEmpty())
    }
}
