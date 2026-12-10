/**
 * 平台适配器集合：不同平台的请求格式、地址与消息渲染规则。
 */
package com.luxxcas.notilab.forwarding

import com.luxxcas.notilab.core.engine.TemplateRenderer
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.PlatformForwardConfig
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.port.ForwardResult
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.util.Base64

typealias CredentialProvider = (platform: String, field: String) -> String

interface PlatformSender {
    val id: String
    fun send(
        event: NotificationEvent,
        rule: Rule,
        config: PlatformForwardConfig,
        credential: CredentialProvider,
    ): ForwardResult
}

private fun body(event: NotificationEvent, rule: Rule, template: String = "\$text"): String =
    TemplateRenderer.render(template, event)
        ?.replace("\$rule", rule.name)
        ?.ifBlank { event.text.orEmpty() }
        ?: event.text.orEmpty()

private fun title(event: NotificationEvent): String = event.title.orEmpty().ifBlank { "通知" }

private fun http(url: String, body: String, contentType: String = "application/json; charset=utf-8"): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", contentType)
        connectTimeout = 10_000
        readTimeout = 15_000
        doOutput = true
    }
    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    connection.disconnect()
    if (code !in 200..299) throw IllegalStateException("HTTP $code: ${text.take(120)}")
    return text
}

private fun jsonOk(response: String, success: (JSONObject) -> Boolean, message: (JSONObject) -> String): ForwardResult {
    val json = JSONObject(response)
    return if (success(json)) ForwardResult(true, "发送任务已受理") else ForwardResult(false, message(json))
}

class WxPusherSender : PlatformSender {
    override val id = ForwardPlatforms.WXPUSTER

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val token = credential(id, "token")
        if (token.isBlank()) return ForwardResult(false, "未配置 APP_TOKEN")
        val format = config.contentType.ifBlank { "markdown" }
        val content = buildString {
            append("**${title(event)}**\n\n")
            append(body(event, rule))
            append("\n\n> 规则：${rule.name} · 来源：${event.packageName}")
        }.take(40_000)
        val payload = JSONObject().apply {
            put("appToken", token)
            put("content", content)
            put("summary", title(event).take(100))
            put("contentType", when (format) { "html" -> 2; "text" -> 1; else -> 3 })
            if (config.mode == "uid") {
                put("uids", JSONArray().put(config.target.trim()))
            } else {
                put("topicIds", JSONArray().put(config.target.trim().toIntOrNull() ?: return ForwardResult(false, "TopicId 必须是数字")))
            }
        }
        val response = http("https://wxpusher.zjiecode.com/api/send/message", payload.toString())
        val json = JSONObject(response)
        val code = json.optInt("code", -1)
        return if (code == 1000 && json.optBoolean("success", false)) {
            ForwardResult(true, "发送任务已受理")
        } else {
            ForwardResult(false, "接口返回 ${json.optString("msg", "未知错误")} (code=$code)")
        }
    }
}

class WeComSender : PlatformSender {
    override val id = ForwardPlatforms.WECOM

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val key = credential(id, "key")
        if (key.isBlank()) return ForwardResult(false, "未配置 Webhook Key")
        val text = "${title(event)}\n${body(event, rule)}\n规则：${rule.name}"
        val payload = JSONObject().apply {
            put("msgtype", if (config.contentType == "markdown") "markdown" else "text")
            put(if (config.contentType == "markdown") "markdown" else "text", JSONObject().put("content", text))
        }
        val response = http("https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=$key", payload.toString())
        return jsonOk(response, { it.optInt("errcode", -1) == 0 }, { "接口返回 ${it.optString("errmsg", "未知错误")}" })
    }
}

class FeishuSender : PlatformSender {
    override val id = ForwardPlatforms.FEISHU

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val token = credential(id, "token")
        if (token.isBlank()) return ForwardResult(false, "未配置 Webhook Token")
        val text = "${title(event)}\n${body(event, rule)}\n规则：${rule.name}"
        val payload = JSONObject().apply {
            put("msg_type", "text")
            put("content", JSONObject().put("text", text))
        }
        val response = http("https://open.feishu.cn/open-apis/bot/v2/hook/$token", payload.toString())
        return jsonOk(response, { it.optInt("code", -1) == 0 || it.optInt("StatusCode", -1) == 0 }, { "接口返回 ${it.optString("msg", "未知错误")}" })
    }
}

class DingTalkSender : PlatformSender {
    override val id = ForwardPlatforms.DINGTALK

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val token = credential(id, "token")
        if (token.isBlank()) return ForwardResult(false, "未配置 access_token")
        var endpoint = "https://oapi.dingtalk.com/robot/send?access_token=$token"
        val secret = credential(id, "secret")
        if (secret.isNotBlank()) {
            val timestamp = System.currentTimeMillis().toString()
            val sign = hmacSha256Base64(secret, "$timestamp\n$secret")
            endpoint += "&timestamp=$timestamp&sign=${URLEncoder.encode(sign, "UTF-8")}"
        }
        val text = "${title(event)}\n${body(event, rule)}\n规则：${rule.name}"
        val payload = JSONObject().apply {
            put("msgtype", "text")
            put("text", JSONObject().put("content", text))
        }
        val response = http(endpoint, payload.toString())
        return jsonOk(response, { it.optInt("errcode", -1) == 0 }, { "接口返回 ${it.optString("errmsg", "未知错误")}" })
    }

    private fun hmacSha256Base64(secret: String, content: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return Base64.getEncoder().encodeToString(mac.doFinal(content.toByteArray(Charsets.UTF_8)))
    }
}

class TelegramSender : PlatformSender {
    override val id = ForwardPlatforms.TELEGRAM

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val token = credential(id, "token")
        if (token.isBlank()) return ForwardResult(false, "未配置 Bot Token")
        if (config.target.isBlank()) return ForwardResult(false, "未配置 Chat ID")
        val text = "${title(event)}\n${body(event, rule)}\n规则：${rule.name}"
        val payload = JSONObject().apply {
            put("chat_id", config.target.trim())
            put("text", text)
        }
        val response = http("https://api.telegram.org/bot$token/sendMessage", payload.toString())
        return jsonOk(response, { it.optBoolean("ok", false) }, { "接口返回 ${it.optString("description", "未知错误")}" })
    }
}

class BarkSender : PlatformSender {
    override val id = ForwardPlatforms.BARK

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val key = credential(id, "key")
        if (key.isBlank()) return ForwardResult(false, "未配置 Device Key")
        val payload = JSONObject().apply {
            put("device_key", key)
            put("title", title(event))
            put("body", body(event, rule))
            put("group", rule.name)
        }
        val response = http("https://api.day.app/push", payload.toString())
        return jsonOk(response, { it.optInt("code", -1) == 200 }, { "接口返回 ${it.optString("message", "未知错误")}" })
    }
}

class ServerChanSender : PlatformSender {
    override val id = ForwardPlatforms.SERVERCHAN

    override fun send(event: NotificationEvent, rule: Rule, config: PlatformForwardConfig, credential: CredentialProvider): ForwardResult {
        val key = credential(id, "key")
        if (key.isBlank()) return ForwardResult(false, "未配置 SendKey")
        val form = "title=" + URLEncoder.encode(title(event).take(32), "UTF-8") +
            "&desp=" + URLEncoder.encode(body(event, rule), "UTF-8")
        val response = http("https://sctapi.ftqq.com/$key.send", form, "application/x-www-form-urlencoded")
        val json = JSONObject(response)
        val code = json.optInt("code", -1)
        return if (code == 0) ForwardResult(true, "发送任务已受理") else ForwardResult(false, "接口返回 ${json.optString("message", "未知错误")} (code=$code)")
    }
}
