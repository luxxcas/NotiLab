/**
 * 通知记录模型：保存原始通知时间、标题正文以及规则处理阶段。
 */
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
