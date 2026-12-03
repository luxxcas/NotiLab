package com.luxxcas.notilab.notification.capture

import android.util.Log

/** In-memory + logcat diagnostic ring. Redacted: no full notification bodies. */
object DiagLog {
    private const val TAG = "NotiLabDiag"
    private val entries = ArrayDeque<String>()
    private const val MAX = 80

    @Synchronized
    fun add(line: String) {
        Log.d(TAG, line)
        entries.addLast("${System.currentTimeMillis()} $line")
        while (entries.size > MAX) entries.removeFirst()
    }

    @Synchronized
    fun all(): List<String> = entries.toList()
}
