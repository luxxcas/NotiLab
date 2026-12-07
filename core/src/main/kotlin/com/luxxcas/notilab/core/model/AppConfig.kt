package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    val schemaVersion: Int = 1,
    val rules: List<Rule> = emptyList(),
    val settings: AppSettings = AppSettings(),
)

@Serializable
data class AppSettings(
    /** Shadow mode logs decisions without touching real notifications. */
    val shadowMode: Boolean = false,
    val logLimit: Int = 200,
    val themeMode: String = "monet-system",
    val privacyAccepted: Boolean = false,
)
