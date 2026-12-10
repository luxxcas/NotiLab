/**
 * 转发网关：把命中事件扇出到规则勾选的多个平台并汇总结果。
 */
package com.luxxcas.notilab.forwarding

import com.luxxcas.notilab.core.model.ForwardPlatforms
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

/** 将一次命中扇出到规则中勾选的每个转发平台，并汇总每个平台的结果。 */
class MultiPlatformGateway(
    private val credential: CredentialProvider,
) : ForwardingGateway {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val senders: Map<String, PlatformSender> = listOf(
        WxPusherSender(), WeComSender(), FeishuSender(), DingTalkSender(),
        TelegramSender(), BarkSender(), ServerChanSender(),
    ).associateBy { it.id }

    override fun enqueue(
        event: NotificationEvent,
        rule: Rule,
        config: ForwardingConfig,
        onResult: (List<ForwardResult>) -> Unit,
    ) {
        scope.launch {
            val platforms = rule.forwardPlatforms.ifEmpty {
                if (rule.actions.any { it is com.luxxcas.notilab.core.model.RuleAction.Forward }) {
                    setOf(ForwardPlatforms.WXPUSTER)
                } else {
                    emptySet()
                }
            }
            val results = platforms.mapNotNull { platform ->
                val platformConfig = config.platforms[platform]
                if (platformConfig == null || !platformConfig.enabled) {
                    ForwardResult(false, "平台未配置或未启用", platform)
                } else {
                    val sender = senders[platform]
                    if (sender == null) {
                        ForwardResult(false, "不支持的平台", platform)
                    } else {
                        runCatching { sender.send(event, rule, platformConfig, credential) }
                            .getOrElse { ForwardResult(false, "网络异常:${it.javaClass.simpleName}", platform) }
                            .copy(platform = platform)
                    }
                }
            }
            withContext(Dispatchers.Main) { onResult(results) }
        }
    }
}
