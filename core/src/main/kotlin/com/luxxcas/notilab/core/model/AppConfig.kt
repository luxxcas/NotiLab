package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    val schemaVersion: Int = 1,
    val rules: List<Rule> = emptyList(),
    val settings: AppSettings = AppSettings(),
    /** No credentials here: APP_TOKEN lives in encrypted device storage. */
    val forwarding: ForwardingConfig = ForwardingConfig(),
)

/**
 * Platform and mode are stable string ids owned by the adapter, not an enum in
 * core. A future platform can add UID / topic / webhook / chat-id modes without
 * changing the serialized schema or the rule engine.
 */
@Serializable
data class ForwardTarget(
    val platform: String = "wxpusher",
    val mode: String = "topic",
    val address: String = "",
    /** Adapter-defined content format id, e.g. markdown / text / html. */
    val contentType: String = "markdown",
)

@Serializable
data class ForwardingConfig(
    val enabled: Boolean = false,
    val target: ForwardTarget = ForwardTarget(),
    /** Body template; title/rule/package are added by the adapter's renderer. */
    val template: String = "\$text",
)

@Serializable
data class AppSettings(
    /** Shadow mode logs decisions without touching real notifications. */
    val shadowMode: Boolean = false,
    val logLimit: Int = 200,
    val themeMode: String = "monet-system",
    val privacyAccepted: Boolean = false,
)
