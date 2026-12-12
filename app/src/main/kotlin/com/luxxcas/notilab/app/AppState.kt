/**
 * 应用级状态容器：持有设置、规则、记录等 StateFlow，供 Compose 页面读写。
 */
package com.luxxcas.notilab.app

import com.luxxcas.notilab.core.ConfigCodec
import com.luxxcas.notilab.core.engine.Evaluation
import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.core.model.AppSettings
import com.luxxcas.notilab.core.model.ForwardingConfig
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.model.RuleAction
import com.luxxcas.notilab.core.port.ConfigRepository
import com.luxxcas.notilab.core.port.ForwardResult
import com.luxxcas.notilab.core.port.ForwardingGateway
import com.luxxcas.notilab.core.port.ListenerHealthMonitor
import com.luxxcas.notilab.core.port.LogRepository
import com.luxxcas.notilab.storage.SecureTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/** 由 Application 持有的普通状态容器，Activity 重建后状态不丢失。 */
class AppState(
    private val configRepository: ConfigRepository,
    private val logRepository: LogRepository,
    private val engine: RuleEngine,
    private val selfPackage: String,
    private val tokenStore: SecureTokenStore,
    private val forwardingGateway: ForwardingGateway,
    listenerHealth: ListenerHealthMonitor,
) {
    val listenerConnected: StateFlow<Boolean> = listenerHealth.connected

    private val _rules = MutableStateFlow<List<Rule>>(emptyList())
    val rules: StateFlow<List<Rule>> = _rules

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs

    private val _lastTest = MutableStateFlow<Evaluation?>(null)
    val lastTest: StateFlow<Evaluation?> = _lastTest

    private val _forwarding = MutableStateFlow(ForwardingConfig())
    val forwarding: StateFlow<ForwardingConfig> = _forwarding

    private val _forwardResult = MutableStateFlow<List<ForwardResult>?>(null)
    val forwardResult: StateFlow<List<ForwardResult>?> = _forwardResult

    fun refresh() {
        val config = configRepository.snapshot()
        _rules.value = config.rules
        _settings.value = config.settings
        _forwarding.value = config.forwarding
        refreshLogs()
    }

    fun refreshLogs() {
        _logs.value = logRepository.recent(200)
    }

    fun saveRule(rule: Rule) {
        val current = configRepository.snapshot()
        val exists = current.rules.any { it.id == rule.id }
        val next = if (exists) current.rules.map { if (it.id == rule.id) rule else it } else current.rules + rule
        configRepository.update(current.copy(rules = next))
        refresh()
    }

    fun deleteRules(ids: Set<String>) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(rules = current.rules.filterNot { it.id in ids }))
        refresh()
    }

    fun deleteRule(id: String) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(rules = current.rules.filterNot { it.id == id }))
        refresh()
    }

    fun duplicateRule(id: String) {
        val current = configRepository.snapshot()
        val source = current.rules.firstOrNull { it.id == id } ?: return
        val copy = source.copy(id = UUID.randomUUID().toString(), name = "${source.name} 副本")
        configRepository.update(current.copy(rules = current.rules + copy))
        refresh()
    }

    fun toggleRule(id: String, enabled: Boolean) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(rules = current.rules.map { if (it.id == id) it.copy(enabled = enabled) else it }))
        refresh()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(settings = transform(current.settings)))
        refresh()
    }

    fun updateForwarding(transform: (ForwardingConfig) -> ForwardingConfig) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(forwarding = transform(current.forwarding)))
        refresh()
    }

    fun credential(platform: String, field: String): String = tokenStore.credential(platform, field)

    fun setCredential(platform: String, field: String, value: String) =
        tokenStore.setCredential(platform, field, value)

    fun allCredentials(): Map<String, Map<String, String>> =
        com.luxxcas.notilab.core.model.ForwardPlatforms.all.associate { info ->
            val fields = buildList {
                add(info.credentialField)
                info.secretField?.let { add(it) }
            }
            info.id to fields.associateWith { credential(info.id, it) }.filterValues { it.isNotBlank() }
        }

    fun updatePlatform(platform: String, transform: (com.luxxcas.notilab.core.model.PlatformForwardConfig) -> com.luxxcas.notilab.core.model.PlatformForwardConfig) {
        updateForwarding { current ->
            val existing = current.platforms[platform] ?: com.luxxcas.notilab.core.model.PlatformForwardConfig()
            current.copy(platforms = current.platforms + (platform to transform(existing)))
        }
    }

    fun setRuleForwardPlatforms(ruleId: String, platforms: Set<String>) {
        val current = configRepository.snapshot()
        configRepository.update(current.copy(rules = current.rules.map {
            if (it.id == ruleId) it.copy(forwardPlatforms = platforms) else it
        }))
        refresh()
    }

    fun testForwarding(platform: String, onResult: (List<ForwardResult>) -> Unit) {
        val config = configRepository.snapshot().forwarding.copy(enabled = true)
        val sample = NotificationEvent(
            key = "forward-test|0",
            packageName = "com.luxxcas.notilabdemo",
            id = 0,
            tag = null,
            title = "微信消息 · NotiLabTest",
            text = "转发链路测试",
            subText = null,
            bigText = null,
            category = "msg",
            isOngoing = false,
            isGroupSummary = false,
            postedAt = System.currentTimeMillis(),
        )
        val rule = Rule(
            id = "forward-test",
            name = "转发测试",
            actions = listOf(RuleAction.Forward),
            forwardPlatforms = setOf(platform),
        )
        forwardingGateway.enqueue(sample, rule, config) { results ->
            _forwardResult.value = results
            results.forEach { result ->
                logRepository.append(
                    LogEntry(
                        id = UUID.randomUUID().toString(),
                        at = System.currentTimeMillis(),
                        packageName = "",
                        stage = "转发测试",
                        detail = "${result.platform}: ${result.detail}",
                    ),
                )
            }
            onResult(results)
        }
    }

    fun deleteLogs(ids: Set<String>) {
        logRepository.delete(ids)
        refreshLogs()
    }

    fun pruneLogs(retentionDays: Int) {
        logRepository.pruneBefore(System.currentTimeMillis() - retentionDays * 24L * 60 * 60 * 1000)
        refreshLogs()
    }

    /** 仅用于本地调试：先把保存期调到 30 天，再写入历史通知，避免启动时被 1 天策略清掉。 */
    fun prepareFakeHistoryTest() {
        updateSettings { current -> current.copy(logRetentionDays = 30) }
        appendFakeHistoryLogsForDebug()
    }

    /** 仅用于本地调试：写入若干历史通知，便于验证保存时间缩短的误删提示。 */
    fun appendFakeHistoryLogsForDebug() {
        val now = System.currentTimeMillis()
        val samples = listOf(
            1 to ("测试应用A" to "一天前的历史通知"),
            2 to ("测试应用B" to "两天前的历史通知"),
            4 to ("测试应用C" to "四天前的历史通知"),
            7 to ("测试应用D" to "七天前的历史通知"),
            10 to ("测试应用E" to "十天前的历史通知"),
            15 to ("测试应用F" to "十五天前的历史通知"),
        )
        samples.forEach { (days, content) ->
            val at = now - days * 24L * 60 * 60 * 1000
            logRepository.append(
                LogEntry(
                    id = "debug-history-$days",
                    at = at,
                    time = java.time.Instant.ofEpochMilli(at).toString(),
                    packageName = "com.luxxcas.notilab.debug",
                    stage = "通知",
                    detail = "",
                    title = content.first,
                    text = content.second,
                ),
            )
        }
        refreshLogs()
    }

    fun clearLogs() {
        logRepository.clear()
        refreshLogs()
    }

    fun importConfig(
        raw: String,
        includeRules: Boolean = true,
        includePlatforms: Boolean = true,
        includeCredentials: Boolean = false,
    ): Result<Unit> = runCatching {
        val portable = ConfigCodec.decodePortable(raw)
        val current = configRepository.snapshot()
        configRepository.update(
            current.copy(
                rules = if (includeRules) portable.rules else current.rules,
                forwarding = current.forwarding.copy(
                    platforms = if (includePlatforms) portable.platforms else current.forwarding.platforms,
                ),
            ),
        )
        if (includeCredentials) {
            portable.credentials.forEach { (platform, fields) ->
                fields.forEach { (field, value) -> setCredential(platform, field, value) }
            }
        }
        refresh()
    }

    fun exportData(
        includeRules: Boolean = true,
        includePlatforms: Boolean = true,
        includeLogs: Boolean = false,
        includeCredentials: Boolean = false,
    ): String = ConfigCodec.encodePortable(
        configRepository.snapshot(),
        logRepository.recent(Int.MAX_VALUE),
        includeRules,
        includePlatforms,
        includeLogs,
        allCredentials(),
        includeCredentials,
    )

    fun testRule(rule: Rule, sample: NotificationEvent): Evaluation {
        val config = configRepository.snapshot().copy(rules = listOf(rule))
        return engine.evaluate(sample, config, selfPackage).also { _lastTest.value = it }
    }

    companion object {
        fun newRule(): Rule = Rule(
            id = UUID.randomUUID().toString(),
            name = "",
        )
    }
}
