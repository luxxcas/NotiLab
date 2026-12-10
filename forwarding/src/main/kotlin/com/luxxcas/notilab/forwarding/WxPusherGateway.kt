/**
 * WxPusher 网关：处理 APP_TOKEN、TopicId/UID 与内容格式映射。
 */
package com.luxxcas.notilab.forwarding

import com.luxxcas.notilab.core.engine.TemplateRenderer
import com.luxxcas.notilab.core.model.ForwardingConfig
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.port.ForwardResult
import com.luxxcas.notilab.core.port.ForwardingGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** WxPusher standard push API. Supports both TopicId broadcast and UID direct send. */
class WxPusherGateway(private val tokenProvider: () -> String) : ForwardingGateway {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun enqueue(
        event: NotificationEvent,
        rule: Rule,
        config: ForwardingConfig,
        onResult: (List<ForwardResult>) -> Unit,
    ) {
        scope.launch {
            val result = runCatching { send(event, rule, config) }
                .getOrElse { ForwardResult(false, "网络异常:${it.javaClass.simpleName}", PLATFORM) }
            withContext(Dispatchers.Main) { onResult(listOf(result)) }
        }
    }

    private fun send(event: NotificationEvent, rule: Rule, config: ForwardingConfig): ForwardResult {
        if (!config.enabled) return ForwardResult(false, "转发未启用")
        if (config.target.platform != PLATFORM) return ForwardResult(false, "转发平台不支持")
        val token = tokenProvider()
        if (token.isBlank()) return ForwardResult(false, "未配置 APP_TOKEN")

        val format = config.target.contentType.ifBlank { CONTENT_MARKDOWN }
        val body = TemplateRenderer.render(config.template, event)
            ?.replace("\$rule", rule.name)
            ?.ifBlank { event.text.orEmpty() }
            ?: event.text.orEmpty()
        val content = renderContent(format, event, rule, body).take(40_000)
        val summary = event.title.orEmpty().ifBlank { body }.take(100)

        val contentType = when (format) {
            CONTENT_MARKDOWN -> 3
            CONTENT_HTML -> 2
            else -> 1
        }

        val payload = JSONObject().apply {
            put("appToken", token)
            put("content", content)
            put("summary", summary)
            put("contentType", contentType)
            when (config.target.mode) {
                MODE_TOPIC -> {
                    val topicId = config.target.address.trim().toIntOrNull()
                        ?: return ForwardResult(false, "TopicId 无效")
                    put("topicIds", JSONArray().put(topicId))
                }
                MODE_UID -> {
                    val uid = config.target.address.trim()
                    if (uid.isEmpty()) return ForwardResult(false, "UID 未配置")
                    put("uids", JSONArray().put(uid))
                }
                else -> return ForwardResult(false, "不支持的发送模式: ${config.target.mode}")
            }
        }

        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        connection.apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connectTimeout = 10_000
            readTimeout = 15_000
            doOutput = true
        }
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        connection.disconnect()

        val json = JSONObject(response)
        val code = json.optInt("code", -1)
        if (code != 1000 || !json.optBoolean("success", false)) {
            return ForwardResult(false, "接口返回 ${json.optString("msg", "未知错误")} (code=$code)")
        }
        val data = json.optJSONArray("data")
        val failed = (0 until (data?.length() ?: 0))
            .mapNotNull { data?.optJSONObject(it) }
            .count { it.optInt("code", -1) != 1000 }
        return if (failed == 0) {
            ForwardResult(true, "发送任务已受理")
        } else {
            ForwardResult(false, "$failed 个目标创建失败")
        }
    }

    private fun renderContent(format: String, event: NotificationEvent, rule: Rule, body: String): String {
        val title = event.title.orEmpty().ifBlank { "通知" }
        val meta = "规则：${rule.name} · 来源：${event.packageName}"
        return when (format) {
            CONTENT_HTML -> "<h3>${escapeHtml(title)}</h3><p>${escapeHtml(body)}</p><blockquote>${escapeHtml(meta)}</blockquote>"
            CONTENT_TEXT -> "$title\n$body\n$meta"
            else -> "**$title**\n\n$body\n\n> $meta"
        }
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    companion object : ForwardingCapabilities {
        const val PLATFORM = "wxpusher"
        const val MODE_TOPIC = "topic"
        const val MODE_UID = "uid"
        const val CONTENT_MARKDOWN = "markdown"
        const val CONTENT_TEXT = "text"
        const val CONTENT_HTML = "html"

        override val platform = PLATFORM
        override val modes = listOf(MODE_TOPIC to "TopicId（群发）", MODE_UID to "UID（单发）")
        override val contentTypes = listOf(
            CONTENT_MARKDOWN to "Markdown（推荐）",
            CONTENT_TEXT to "纯文本",
            CONTENT_HTML to "HTML",
        )
        override fun addressLabel(mode: String) = if (mode == MODE_UID) "UID" else "TopicId"
        override fun validateAddress(mode: String, address: String): String? = when (mode) {
            MODE_TOPIC -> if (address.trim().toIntOrNull() == null) "TopicId 必须是数字" else null
            MODE_UID -> if (address.isBlank()) "UID 不能为空" else null
            else -> "不支持的发送模式"
        }

        private const val ENDPOINT = "https://wxpusher.zjiecode.com/api/send/message"
    }
}

/** UI renders modes/validation from this, so new platforms only add an adapter. */
interface ForwardingCapabilities {
    val platform: String
    val modes: List<Pair<String, String>>
    val contentTypes: List<Pair<String, String>>
    fun addressLabel(mode: String): String
    fun validateAddress(mode: String, address: String): String?
}
