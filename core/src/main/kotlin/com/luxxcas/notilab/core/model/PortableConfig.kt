/**
 * 可导出配置模型：包含 schema 版本、导出时间与可选的记录、凭证容器。
 */
package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

/** Only rules and non-secret platform settings are shared through import/export. */
@Serializable
data class PortableConfig(
    val schemaVersion: Int = 1,
    val exportedAt: String = "",
    val rules: List<Rule> = emptyList(),
    val platforms: Map<String, PlatformForwardConfig> = emptyMap(),
    val logs: List<LogEntry> = emptyList(),
    /** Only included when the user explicitly backs up platform configurations. */
    val credentials: Map<String, Map<String, String>> = emptyMap(),
)
