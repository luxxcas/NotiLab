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

/** Single source of truth for config wire format (import/export + persistence). */
object ConfigCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(config: AppConfig): String = json.encodeToString(config)

    fun encodePortable(config: AppConfig, includePlatforms: Boolean = true): String = json.encodeToString(
        PortableConfig(
            rules = config.rules,
            platforms = if (includePlatforms) config.forwarding.platforms else emptyMap(),
        ),
    )

    fun decodePortable(raw: String): PortableConfig = json.decodeFromString(raw)

    fun encodeLogs(logs: List<LogEntry>): String =
        json.encodeToString(ListSerializer(LogEntry.serializer()), logs)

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
