package com.luxxcas.notilab.notification.capture

import android.service.notification.StatusBarNotification
import com.luxxcas.notilab.core.engine.RuleEngineImpl
import com.luxxcas.notilab.core.engine.SoundResolver
import com.luxxcas.notilab.core.model.EvaluationContext
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.port.ConfigStore
import com.luxxcas.notilab.notification.writer.NotificationRewriter
import java.util.Calendar

/** Fast lane: synchronous, in-memory, no I/O. Cancel and repost happen adjacently. */
class CaptureCoordinator(
    private val config: ConfigStore,
    private val rewriter: NotificationRewriter,
    private val cancelOriginal: (String) -> Unit,
    private val selfPackage: String
) {
    private val ruleEngine = RuleEngineImpl()
    private val soundResolver = SoundResolver()
    private val lastFingerprint = mutableMapOf<String, String>()

    /** Critical packages never rewritten, even if the user adds them to the watch list. */
    private val SAFETY_ALWAYS_BLOCK = setOf(
        "com.android.phone", "com.android.dialer", "com.google.android.dialer",
        "com.android.messaging", "com.google.android.apps.messaging",
        "com.android.deskclock", "com.google.android.deskclock", "com.android.systemui"
    )

    fun onPosted(sbn: StatusBarNotification, event: NotificationEvent) {
        val snapshot = config.snapshot()
        if (sbn.packageName == selfPackage) return
        if (event.ongoing || event.isGroupSummary) return
        if (event.packageName in SAFETY_ALWAYS_BLOCK) return
        if (!snapshot.watchAll && event.packageName !in snapshot.watchedPackages) return

        val fp = event.fingerprint()
        if (lastFingerprint[event.key] == fp) {
            DiagLog.add("跳过：同 key 内容未变 ${event.packageName}")
            return
        }

        val cal = Calendar.getInstance()
        val ctx = EvaluationContext(
            event = event,
            nowMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE),
            weekday = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> 7
                else -> cal.get(Calendar.DAY_OF_WEEK) - 1
            }
        )
        val decision = ruleEngine.evaluate(ctx, snapshot.rules)
        lastFingerprint[event.key] = fp

        if (!decision.matched) {
            DiagLog.add("未命中 ${event.packageName}: ${event.title.take(20)}")
            return
        }

        val sound = soundResolver.resolve(
            event.packageName, decision.categoryId, decision.soundProfileId, snapshot.bindings
        )
        val resolved = if (sound.profileId != null) decision.copy(soundProfileId = sound.profileId) else decision
        DiagLog.add("命中 rule=${decision.matchedRuleId} sound=${sound.profileId} scope=${sound.scope}")

        if (snapshot.shadowMode) {
            DiagLog.add("影子模式：不改写")
            return
        }

        if (resolved.suppress) {
            runCatching { cancelOriginal(event.key) }
            return
        }

        runCatching {
            cancelOriginal(event.key)
            val result = rewriter.repost(sbn, event, resolved, snapshot.profiles)
            DiagLog.add(if (result.isSuccess) "替换成功 -> ${event.key}" else "替换失败: ${result.exceptionOrNull()?.message}")
        }.onFailure { DiagLog.add("替换异常，保留原通知: ${it.message}") }
    }

    fun onRemoved(key: String) {
        lastFingerprint.remove(key)
        rewriter.forget(key)
    }
}
