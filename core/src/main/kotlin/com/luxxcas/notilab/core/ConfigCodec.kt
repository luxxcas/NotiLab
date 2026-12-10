/**
 * 配置编解码：统一导入导出与持久化的 JSON wire format。
 */
package com.luxxcas.notilab.core

import com.luxxcas.notilab.core.model.AppConfig
import com.luxxcas.notilab.core.model.ForwardPlatforms
import com.luxxcas.notilab.core.model.LogEntry
import com.luxxcas.notilab.core.model.PortableConfig
import kotlinx.serialization.builtins.ListSerializer
import com.luxxcas.notilab.core.model.PlatformForwardConfig
import com.luxxcas.notilab.core.model.RuleAction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

/** Single source of truth for config wire format (import/export + persistence). */
object ConfigCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(config: AppConfig): String = json.encodeToString(config)

    /**
     * 导出为可读 JSON：带上 schema 版本、导出时间；通知记录只导出原始通知，
     * 避免把标题/正文为 null 的动作日志混进去。
     */
    fun encodePortable(
        config: AppConfig,
        logs: List<LogEntry> = emptyList(),
        includeRules: Boolean = true,
        includePlatforms: Boolean = true,
        includeLogs: Boolean = false,
        credentials: Map<String, Map<String, String>> = emptyMap(),
        includeCredentials: Boolean = false,
    ): String = json.encodeToString(
        PortableConfig(
            exportedAt = Instant.now().toString(),
            rules = if (includeRules) config.rules else emptyList(),
            platforms = if (includePlatforms) config.forwarding.platforms else emptyMap(),
            logs = if (includeLogs) logs.filter { it.stage == "通知" } else emptyList(),
            credentials = if (includeCredentials) credentials else emptyMap(),
        ),
    )

    fun decodePortable(raw: String): PortableConfig = json.decodeFromString(raw)


    fun decode(raw: String): AppConfig {
        val decoded = json.decodeFromString<AppConfig>(raw)
        val rules = decoded.rules.map { rule ->
            if (rule.forwardPlatforms.isEmpty() && rule.actions.any { it is RuleAction.Forward }) {
                rule.copy(forwardPlatforms = setOf(ForwardPlatforms.WXPUSTER))
            } else {
                rule
            }
        }
        val forwarding = if (decoded.forwarding.platforms.isEmpty() && decoded.forwarding.target.address.isNotBlank()) {
            decoded.forwarding.copy(
                platforms = mapOf(
                    ForwardPlatforms.WXPUSTER to PlatformForwardConfig(
                        enabled = decoded.forwarding.enabled,
                        target = decoded.forwarding.target.address,
                        mode = decoded.forwarding.target.mode,
                        contentType = decoded.forwarding.target.contentType,
                    ),
                ),
            )
        } else {
            decoded.forwarding
        }
        return decoded.copy(rules = rules, forwarding = forwarding)
    }
}
