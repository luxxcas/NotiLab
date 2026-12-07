package com.luxxcas.notilab.app

import com.luxxcas.notilab.core.engine.Evaluation
import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.core.model.AppSettings
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.Rule
import com.luxxcas.notilab.core.port.ConfigRepository
import com.luxxcas.notilab.core.port.LogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/** Plain state holder owned by the Application; survives Activity recreation. */
class AppState(
    private val configRepository: ConfigRepository,
    private val logRepository: LogRepository,
    private val engine: RuleEngine,
    private val selfPackage: String,
) {
    private val _rules = MutableStateFlow<List<Rule>>(emptyList())
    val rules: StateFlow<List<Rule>> = _rules

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs

    private val _lastTest = MutableStateFlow<Evaluation?>(null)
    val lastTest: StateFlow<Evaluation?> = _lastTest

    fun refresh() {
        val config = configRepository.snapshot()
        _rules.value = config.rules
        _settings.value = config.settings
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

    fun clearLogs() {
        logRepository.clear()
        refreshLogs()
    }

    fun importConfig(raw: String): Result<Unit> = configRepository.replaceAll(raw).also { refresh() }

    fun exportConfig(): String = configRepository.exportJson()

    fun testRule(rule: Rule, sample: NotificationEvent): Evaluation {
        val config = configRepository.snapshot().copy(rules = listOf(rule))
        return engine.evaluate(sample, config, selfPackage).also { _lastTest.value = it }
    }

    companion object {
        fun newRule(): Rule = Rule(
            id = UUID.randomUUID().toString(),
            name = "新规则",
        )
    }
}
