package com.luxxcas.notilab.core.model

import kotlinx.serialization.Serializable

@Serializable
data class LogEntry(
    val id: String,
    val at: Long,
    val time: String = "",
    val packageName: String,
    val ruleId: String? = null,
    val ruleName: String? = null,
    val stage: String,
    val detail: String,
    val title: String? = null,
    val text: String? = null,
    val matched: Boolean = false,
)
