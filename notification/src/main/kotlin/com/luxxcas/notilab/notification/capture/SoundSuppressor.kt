package com.luxxcas.notilab.notification.capture

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.luxxcas.notilab.notification.capture.DiagLog

/**
 * Experimental: briefly mute STREAM_NOTIFICATION around cancel+notify so the source app's
 * already-started ringtone is cut off. NEVER enabled by default.
 *
 * Safety invariants:
 *  - setStreamMute is reference-counted: mute/unmute must pair exactly.
 *  - 2s watchdog force-restores even if the caller crashes mid-sequence.
 *  - API 23+ requires notification policy access; without it we degrade to no-op.
 *  - Never touch RINGER_MODE_* (that would silence calls too).
 */
class SoundSuppressor(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val watchdog = android.os.Handler(android.os.Looper.getMainLooper())
    private var activeMutes = 0
    private val restoreRunnable = Runnable { forceRestore("watchdog timeout") }

    private fun canMute(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return nm?.isNotificationPolicyAccessGranted == true
    }

    /** Run [block] with the notification stream muted. Returns the block's result. */
    fun <T> withMutedSound(block: () -> T): T {
        var muted = false
        return try {
            if (canMute()) {
                @Suppress("DEPRECATION")
                audio?.setStreamMute(AudioManager.STREAM_NOTIFICATION, true)
                activeMutes++
                muted = true
                watchdog.postDelayed(restoreRunnable, WATCHDOG_MS)
            } else {
                DiagLog.add("瞬时抑制跳过：未授予勿扰访问权限")
            }
            block()
        } finally {
            if (muted) restore()
        }
    }

    private fun restore() {
        watchdog.removeCallbacks(restoreRunnable)
        repeat(activeMutes.coerceAtLeast(0)) {
            @Suppress("DEPRECATION")
            audio?.setStreamMute(AudioManager.STREAM_NOTIFICATION, false)
        }
        activeMutes = 0
    }

    /** Called on process/NLS teardown and watchdog expiry. */
    fun forceRestore(reason: String) {
        if (activeMutes > 0) {
            DiagLog.add("强制恢复通知音频流: $reason (mutes=$activeMutes)")
            restore()
        }
    }

    companion object {
        private const val WATCHDOG_MS = 2000L
    }
}
