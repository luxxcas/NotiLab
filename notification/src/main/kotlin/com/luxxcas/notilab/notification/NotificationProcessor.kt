/**
 * 通知快速处理器：负责节流、规则命中、取消重发、失败降级与原始记录。
 */
package com.luxxcas.notilab.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.luxxcas.notilab.core.engine.Evaluation
import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.port.ConfigRepository
import com.luxxcas.notilab.core.port.ForwardingGateway
import com.luxxcas.notilab.core.port.LogRepository
import java.time.Instant
import java.util.UUID

/**
 * 通知快速处理路径：只在同步段做内存判断和取消/重发，日志与持久化交给仓库异步完成。
 * 任意改写失败都会尝试恢复原通知，宁可放过也不吞掉用户的通知。
 */
class NotificationProcessor(
    private val context: Context,
    private val configRepository: ConfigRepository,
    private val logRepository: LogRepository,
    private val engine: RuleEngine,
    private val selfPackage: String,
    private val forwardingGateway: ForwardingGateway? = null,
    private val onLogChanged: (() -> Unit)? = null,
) {
    private val notificationManager: NotificationManager =
        context.getSystemService(NotificationManager::class.java)
            ?: error("NotificationManager unavailable")

    /**
     * 通知主入口：先节流并记录原始通知，再执行规则判断与改写。
     * 这里必须保持轻量，所有磁盘和网络动作都由仓库/网关异步完成。
     */
    fun onNotificationPosted(sbn: StatusBarNotification, listener: NotificationListenerService) {
        val event = NotificationEventMapper.map(sbn)
        if (event.isGroupSummary || event.marker) return

        // 先读取配置并计算内容摘要，后续分流只依赖通知本身，不按应用一刀切。
        val config = configRepository.snapshot()
        val now = System.currentTimeMillis()
        val content = event.searchableText()
        val important = IMPORTANT_CONTENT.containsMatchIn(content)
        val liveLike = event.isOngoing ||
            event.category.equals("progress", true) ||
            event.category.equals("transport", true) ||
            LIVE_CONTENT.containsMatchIn(content)

        // 实时/进度型通知：首条必记录，后续按同一条通知 30 秒采样一次。
        // 带关键语义的消息（完成、失败、验证码等）直接放行，保证重要信息不丢。
        if (liveLike && !important) {
            val state = liveStates.getOrPut(event.packageName + "|" + event.key) { LiveState() }
            synchronized(state) {
                if (now - state.lastAt < 30_000) return
                state.lastAt = now
                state.lastContent = content
            }
        } else {
            val contentKey = "${event.packageName}|${event.key}|${content.take(120)}"
            val lastAt = recentContent[contentKey]
            if (lastAt != null && now - lastAt < 30_000) return
            recentContent[contentKey] = now
            if (recentContent.size > 500) recentContent.clear()
        }

        // 应用级自适应采样：同一应用短时间内大量推送且内容高度相似时，
        // 判定为刷屏源，每 30 秒只保留一条；微信这类内容各异的消息不会被误判。
        if (!important && isAppSpamming(event.packageName, content, now)) {
            val appState = appBursts.getValue(event.packageName)
            synchronized(appState) {
                if (now - appState.lastRecordAt < 30_000) return
                appState.lastRecordAt = now
            }
        }

        val evaluation = engine.evaluate(event, config, selfPackage)
        recordNotification(event, evaluation.matched, evaluation.rule?.id, evaluation.rule?.name)
        logRepository.pruneBefore(
            System.currentTimeMillis() - config.settings.logRetentionDays * 24L * 60 * 60 * 1000,
        )
        if (!evaluation.matched) return

        record(evaluation, event.packageName, "命中", evaluation.reasons.joinToString(" · "))

        if (evaluation.passthroughForward) {
            dispatchForward(event, evaluation, config)
            return
        }

        if (config.settings.shadowMode) {
            record(evaluation, event.packageName, "影子模式", "仅记录，未改动通知")
            return
        }

        try {
            // NLS callback lands ~200ms after posting; cancelling here actually
            // cuts off audio that has already started.
            listener.cancelNotification(sbn.key)
            record(evaluation, event.packageName, "瞬时抑制", "cancelNotification(${sbn.key})")

            if (evaluation.suppress) {
                record(evaluation, event.packageName, "仅抑制", "不重发")
                dispatchForward(event, evaluation, config)
                return
            }

            val rule = requireNotNull(evaluation.rule)
            val channelId = requireNotNull(evaluation.channelId)
            NotificationChannelManager.ensureChannel(context, rule.id, rule.name)

            val extras = Bundle(sbn.notification.extras ?: Bundle.EMPTY).apply {
                putCharSequence(Notification.EXTRA_TITLE, evaluation.title)
                putCharSequence(Notification.EXTRA_TEXT, evaluation.text)
                putBoolean(NotificationEventMapper.MARKER_KEY, true)
            }
            val replacement = Notification.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentIntent(sbn.notification.contentIntent)
                .setDeleteIntent(sbn.notification.deleteIntent)
                .setCategory(sbn.notification.category)
                .setGroup(sbn.notification.group)
                .setGroupSummary(sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0)
                .setSortKey(sbn.notification.sortKey)
                .setOngoing(sbn.notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
                .setOnlyAlertOnce(sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
                .setAutoCancel(sbn.notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
                .addExtras(extras)
                .build()

            notificationManager.notify(sbn.tag, sbn.id, replacement)
            record(evaluation, event.packageName, "替换成功", "channel=$channelId")
            dispatchForward(event, evaluation, config)
        } catch (t: Throwable) {
            // Fail open: never swallow someone else's notification because
            // our rewrite failed. Restore the exact original if possible.
            runCatching { notificationManager.notify(sbn.tag, sbn.id, sbn.notification) }
            record(evaluation, event.packageName, "失败降级", "${t.javaClass.simpleName}: ${t.message.orEmpty()}")
        }
    }

    /** 按规则勾选的平台异步转发；转发使用改写后的文案，但仍保留原始事件身份。 */
    private fun dispatchForward(event: NotificationEvent, evaluation: Evaluation, config: AppConfig) {
        val gateway = forwardingGateway ?: return
        if (!evaluation.forwardPlaceholder || !config.forwarding.enabled) return
        val rule = evaluation.rule ?: return
        // Forwarding uses the rewritten text even when the original is suppressed locally.
        val outgoing = event.copy(title = evaluation.title ?: event.title, text = evaluation.text ?: event.text)
        gateway.enqueue(outgoing, rule, config.forwarding) { results ->
            results.forEach { result ->
                record(
                    evaluation,
                    event.packageName,
                    if (result.success) "转发成功" else "转发失败",
                    "${result.platform}: ${result.detail}",
                )
            }
        }
    }

    /** 保存原始通知，时间戳优先使用系统回调携带的 postedAt，确保记录不被改写影响。 */
    private fun recordNotification(event: NotificationEvent, matched: Boolean, ruleId: String?, ruleName: String?) {
        logRepository.append(
            LogEntry(
                id = UUID.randomUUID().toString(),
                at = if (event.postedAt > 0) event.postedAt else System.currentTimeMillis(),
                time = Instant.ofEpochMilli(if (event.postedAt > 0) event.postedAt else System.currentTimeMillis()).toString(),
                packageName = event.packageName,
                ruleId = ruleId,
                ruleName = ruleName,
                stage = "通知",
                detail = "",
                title = event.title,
                text = event.text,
                matched = matched,
            ),
        )
        onLogChanged?.invoke()
    }

    /** 保存规则处理阶段记录，例如命中、影子模式、替换成功或失败降级。 */
    private fun record(evaluation: Evaluation, packageName: String, stage: String, detail: String) {
        logRepository.append(
            LogEntry(
                id = UUID.randomUUID().toString(),
                at = System.currentTimeMillis(),
                packageName = packageName,
                ruleId = evaluation.rule?.id,
                ruleName = evaluation.rule?.name,
                stage = stage,
                detail = detail,
            ),
        )
        onLogChanged?.invoke()
    }
    private data class LiveState(var lastAt: Long = 0L, var lastContent: String = "")

    /** 应用级滑动窗口：记录最近通知的“去噪内容”，用于判断重复刷屏。 */
    private data class AppBurstState(
        val events: MutableList<Pair<Long, String>> = mutableListOf(),
        var spamUntil: Long = 0L,
        var lastRecordAt: Long = 0L,
    )

    companion object {
        private val recentContent = java.util.concurrent.ConcurrentHashMap<String, Long>()
        private val liveStates = java.util.concurrent.ConcurrentHashMap<String, LiveState>()
        private val appBursts = java.util.concurrent.ConcurrentHashMap<String, AppBurstState>()

        /** 去掉数字、路径、时间、单位等易变内容，只留下语义骨架。 */
        private val NOISE = Regex("[0-9a-f:./\\s%+\\-]+")

        /**
         * 30 秒内同类通知达到 6 条，且去重后不足三分之一，就认为进入刷屏状态。
         * 微信多条消息内容差异化高，不会被判定为刷屏。
         */
        private fun isAppSpamming(packageName: String, content: String, now: Long): Boolean {
            val state = appBursts.getOrPut(packageName) { AppBurstState() }
            return synchronized(state) {
                state.events.removeAll { now - it.first > 30_000 }
                val normalized = NOISE.replace(content.lowercase(), "")
                state.events.add(now to normalized)
                if (state.events.size >= 6) {
                    val distinct = state.events.map { it.second }.toSet().size
                    if (distinct <= (state.events.size + 2) / 3) {
                        state.spamUntil = now + 60_000
                    }
                }
                now < state.spamUntil
            }
        }

        private val LIVE_CONTENT = Regex(
            """正在(下载|上传|同步|缓冲|加载|播放|扫描|安装|更新)|(下载|上传|缓冲|同步|播放|加载)中|进度|剩余|已用|/\s*\d+\s*(秒|分钟|小时)|\d+(?:\.\d+)?\s*(?:%|kb/s|mb/s|gb/s|k/s|m/s|KB|MB|GB)""",
            RegexOption.IGNORE_CASE,
        )
        private val IMPORTANT_CONTENT = Regex(
            "完成|失败|错误|异常|警告|提醒|验证码|支付|到账|收款|转账|登录|" +
                "风险|过期|断连|连接成功|已保存|已准备好|新消息|新版本",
        )
    }
}
