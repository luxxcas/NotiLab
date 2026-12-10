/**
 * 平台无关通知事件：只保留规则判断和转发所需的纯数据。
 */
package com.luxxcas.notilab.core.model

/**
 * Platform-neutral view of a notification. Deliberately contains no
 * PendingIntent / Bundle / Context: the Android layer keeps the original
 * StatusBarNotification and reuses its contentIntent when reposting.
 */
data class NotificationEvent(
    val key: String,
    val packageName: String,
    val id: Int,
    val tag: String?,
    val title: String?,
    val text: String?,
    val subText: String?,
    val bigText: String?,
    val category: String?,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val postedAt: Long,
    /** Set on notifications this app reposted, to stop feedback loops. */
    val marker: Boolean = false,
) {
    fun searchableText(): String = buildString {
        append(title.orEmpty()).append('\n')
        append(text.orEmpty()).append('\n')
        append(subText.orEmpty()).append('\n')
        append(bigText.orEmpty())
    }
}
