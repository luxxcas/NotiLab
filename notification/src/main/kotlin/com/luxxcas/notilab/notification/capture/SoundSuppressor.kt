package com.luxxcas.notilab.notification.capture

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * Experimental: briefly drop STREAM_NOTIFICATION to 0 around cancel+notify so the source app's
 * already-started ringtone is cut off. Uses setStreamVolume (synchronous, immediate) instead of
 * the deprecated setStreamMute (reference-counted, async, unreliable for already-playing audio).
 *
 * Safety invariants:
 *  - Save the exact original volume and restore it exactly once, synchronously in finally.
 *    setStreamVolume is a GLOBAL setting: unlike setStreamMute it is NOT auto-released on process
 *    death, so the mute window must be as short as the cancel+notify sequence itself.
 *  - 2s watchdog force-restores only as a last-resort guard for a stuck caller.
 *  - Never touch RINGER_MODE_* or any other stream (incoming calls stay audible).
 *  - No notification-policy (DND) permission needed: setStreamVolume works without it.
 *  - fail-open: any exception is swallowed by the caller and the repost still proceeds.
 */
class SoundSuppressor(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val watchdog = Handler(Looper.getMainLooper())
    private var savedVolume: Int? = null
    private val restoreRunnable = Runnable { forceRestore("watchdog timeout") }

    /** Run [block] with the notification stream volume dropped to 0. Returns the block's result. */
    fun <T> withMutedSound(block: () -> T): T {
        var muted = false
        val t0 = System.currentTimeMillis()
        return try {
            val original = audio?.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
            if (original != null && original > 0) {
                savedVolume = original
                audio?.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0)
                muted = true
                watchdog.postDelayed(restoreRunnable, WATCHDOG_MS)
                DiagLog.add("瞬时抑制: 通知流音量 $original -> 0")
            } else {
                DiagLog.add("瞬时抑制跳过: 通知流音量=${original ?: "未知"} (为0或不可读)")
            }
            block()
        } finally {
            if (muted) restore()
            DiagLog.add("瞬时抑制: 序列耗时 ${System.currentTimeMillis() - t0}ms")
        }
    }

    private fun restore() {
        watchdog.removeCallbacks(restoreRunnable)
        val v = savedVolume
        savedVolume = null
        if (v != null) {
            try {
                audio?.setStreamVolume(AudioManager.STREAM_NOTIFICATION, v, 0)
                DiagLog.add("瞬时抑制: 恢复通知流音量 -> $v")
            } catch (e: Exception) {
                DiagLog.add("瞬时抑制恢复失败: ${e.message}")
            }
        }
    }

    /** Called on process/NLS teardown and watchdog expiry. */
    fun forceRestore(reason: String) {
        if (savedVolume != null) {
            DiagLog.add("强制恢复通知音量: $reason")
            restore()
        }
    }

    companion object {
        private const val WATCHDOG_MS = 2000L
    }
}
