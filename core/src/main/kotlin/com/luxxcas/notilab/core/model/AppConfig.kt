/**
 * 应用配置模型：规则、转发设置与全局偏好的顶层数据结构。
 */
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
data class PlatformForwardConfig(
    val enabled: Boolean = false,
    /** TopicId / UID / chat id / webhook key depending on the platform. */
    val target: String = "",
    val mode: String = "",
    val contentType: String = "markdown",
)

@Serializable
data class ForwardingConfig(
    val enabled: Boolean = false,
    /** Kept only so old configs can be migrated into [platforms]. */
    val target: ForwardTarget = ForwardTarget(),
    val platforms: Map<String, PlatformForwardConfig> = emptyMap(),
    /** Body template; title/rule/package are added by the adapter's renderer. */
    val template: String = "\$text",
)

@Serializable
data class AppSettings(
    /** Shadow mode logs decisions without touching real notifications. */
    val shadowMode: Boolean = false,
    val logLimit: Int = 500,
    val logRetentionDays: Int = 7,
    /** X 天自定义档的默认值；用户输入新的合法天数后会更新。 */
    val customRetentionDays: Int = 90,
    val themeMode: String = "system",
    val hapticEnabled: Boolean = true,
    val privacyAccepted: Boolean = false,
)
