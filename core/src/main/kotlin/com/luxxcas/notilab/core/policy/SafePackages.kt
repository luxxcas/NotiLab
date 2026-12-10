/**
 * 安全白名单：电话、短信、闹钟等关键系统通知永不改写。
 */
package com.luxxcas.notilab.core.policy

/**
 * Fail-closed allow-list of packages that must never be rewritten or suppressed.
 * Keeping this in core means both the engine and tests see the same policy.
 */
object SafePackages {
    private val PROTECTED = setOf(
        "com.android.phone",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.android.systemui",
        "com.android.keyguard",
        "com.android.server.telecom",
    )

    fun isProtected(packageName: String): Boolean =
        packageName in PROTECTED ||
            packageName.startsWith("com.android.systemui") ||
            packageName.startsWith("com.google.android.deskclock")
}
