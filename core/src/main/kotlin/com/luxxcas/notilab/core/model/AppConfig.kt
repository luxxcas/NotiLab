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

@Serializable
enum class ForwardMode { TOPIC, UID }

@Serializable
data class ForwardingConfig(
    val enabled: Boolean = false,
    val mode: ForwardMode = ForwardMode.TOPIC,
    val topicId: String = "",
    val uid: String = "",
    val template: String = "[\$rule] \$title\n\$text",
)

@Serializable
data class AppSettings(
    /** Shadow mode logs decisions without touching real notifications. */
    val shadowMode: Boolean = false,
    val logLimit: Int = 200,
    val themeMode: String = "monet-system",
    val privacyAccepted: Boolean = false,
)
