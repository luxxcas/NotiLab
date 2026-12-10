/**
 * 转发平台目录：各平台的稳定 id、凭证字段与 UI 展示元数据。
 */
package com.luxxcas.notilab.core.model

/** Static UI metadata for supported forwarding platforms. */
data class ForwardPlatformInfo(
    val id: String,
    val name: String,
    val credentialLabel: String,
    val credentialField: String,
    val credentialHint: String,
    val secretField: String? = null,
    val targetLabel: String?,
    val targetHint: String?,
    val modes: List<Pair<String, String>> = emptyList(),
    val contentTypes: List<Pair<String, String>> = listOf("text" to "纯文本", "markdown" to "Markdown"),
)

object ForwardPlatforms {
    val WXPUSTER = "wxpusher"
    val WECOM = "wecom"
    val FEISHU = "feishu"
    val DINGTALK = "dingtalk"
    val TELEGRAM = "telegram"
    val BARK = "bark"
    val SERVERCHAN = "serverchan"

    val all = listOf(
        ForwardPlatformInfo(
            id = WXPUSTER,
            name = "WxPusher",
            credentialLabel = "APP_TOKEN",
            credentialField = "token",
            credentialHint = "在 WxPusher 应用页复制，形如 AT_xxx",
            targetLabel = "接收目标",
            targetHint = "TopicId 填数字；UID 填 UID_xxx",
            modes = listOf("topic" to "TopicId（群发）", "uid" to "UID（单发）"),
        ),
        ForwardPlatformInfo(
            id = WECOM,
            name = "企业微信",
            credentialLabel = "Webhook Key",
            credentialField = "key",
            credentialHint = "群机器人地址中 key= 后面的内容",
            targetLabel = null,
            targetHint = null,
        ),
        ForwardPlatformInfo(
            id = FEISHU,
            name = "飞书",
            credentialLabel = "Webhook Token",
            credentialField = "token",
            credentialHint = "自定义机器人地址最后一段",
            targetLabel = null,
            targetHint = null,
        ),
        ForwardPlatformInfo(
            id = DINGTALK,
            name = "钉钉",
            credentialLabel = "access_token",
            credentialField = "token",
            secretField = "secret",
            credentialHint = "群机器人地址中 access_token= 后面的内容",
            targetLabel = null,
            targetHint = null,
        ),
        ForwardPlatformInfo(
            id = TELEGRAM,
            name = "Telegram",
            credentialLabel = "Bot Token",
            credentialField = "token",
            credentialHint = "向 @BotFather 申请，形如 123456:ABC",
            targetLabel = "Chat ID",
            targetHint = "你的用户 ID 或群 ID",
        ),
        ForwardPlatformInfo(
            id = BARK,
            name = "Bark",
            credentialLabel = "Device Key",
            credentialField = "key",
            credentialHint = "Bark App 首页显示的推送 key",
            targetLabel = null,
            targetHint = null,
        ),
        ForwardPlatformInfo(
            id = SERVERCHAN,
            name = "Server酱",
            credentialLabel = "SendKey",
            credentialField = "key",
            credentialHint = "形如 SCT 开头的一串字符",
            targetLabel = null,
            targetHint = null,
        ),
    )

    fun find(id: String): ForwardPlatformInfo? = all.firstOrNull { it.id == id }
}
