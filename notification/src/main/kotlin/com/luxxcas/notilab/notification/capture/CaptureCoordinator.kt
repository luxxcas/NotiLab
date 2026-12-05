package com.luxxcas.notilab.notification.capture

import android.service.notification.StatusBarNotification
import com.luxxcas.notilab.core.engine.RuleEngineImpl
import com.luxxcas.notilab.core.engine.SoundResolver
import com.luxxcas.notilab.core.model.Decision
import com.luxxcas.notilab.core.model.EvaluationContext
import com.luxxcas.notilab.core.model.NotificationEvent
import com.luxxcas.notilab.core.model.SoundStrategy
import com.luxxcas.notilab.core.port.ConfigStore
import com.luxxcas.notilab.notification.channel.FullTakeoverPolicy
import com.luxxcas.notilab.notification.writer.NotificationRewriter
import java.util.Calendar

/** Fast lane: synchronous, in-memory, no I/O. Cancel and repost happen adjacently. */
class CaptureCoordinator(
    private val config: ConfigStore,
    private val rewriter: NotificationRewriter,
    private val cancelOriginal: (String) -> Unit,
    private val selfPackage: String,
    private val soundSuppressor: SoundSuppressor? = null,
    private val takeoverPolicy: FullTakeoverPolicy? = null
) {
    private val ruleEngine = RuleEngineImpl()
    private val soundResolver = SoundResolver()
    private val lastFingerprint = mutableMapOf<String, String>()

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
        // No global watched-app gate: each rule declares its own source apps via
        // Condition.AppPackage. Every notification reaches the rule engine so rule A only
        // handles app A and rule B only handles app B, independent of each other.

        val fp = event.fingerprint()
        if (lastFingerprint[event.key] == fp) return
        lastFingerprint[event.key] = fp

        // Dev build: log the full notification text (no redaction) to help diagnose rules.
        DiagLog.add("收到通知 pkg=${event.packageName} key=${event.key} title=[${event.title}] body=[${event.body}] big=[${event.bigText.orEmpty()}]")

        val ctx = EvaluationContext(
            event = event,
            nowMinuteOfDay = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) },
            weekday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK).let { if (it == Calendar.SUNDAY) 7 else it - 1 }
        )
        val decision = ruleEngine.evaluate(ctx, snapshot.rules)
        val strategy = effectiveStrategy(decision, snapshot.nativeSoundStrategy)

        // Full takeover: non-matching notifications from apps that are declared as a source
        // by at least one rule are still reposted via an echo channel. Apps no rule cares
        // about are left untouched, so takeover scope is defined by rules, not a global list.
        if (!decision.matched) {
            val declaredSource = snapshot.rules.any { r ->
                r.conditions.filterIsInstance<com.luxxcas.notilab.core.model.Condition.AppPackage>()
                    .any { it.packages.contains(event.packageName) && !it.exclude }
            }
            if (strategy == SoundStrategy.FULL_TAKEOVER && takeoverPolicy != null && declaredSource) {
                val echo = takeoverPolicy.channelIdFor(event.packageName)
                val echoProfile = com.luxxcas.notilab.core.model.SoundProfile(
                    id = "echo_${event.packageName}", label = "复刻原声", channelId = echo
                )
                repost(sbn, event, Decision(), SoundStrategy.NONE, snapshot.profiles + echoProfile)
            } else {
                DiagLog.add("未命中 ${event.packageName}: ${event.title} / ${event.body}")
            }
            return
        }

        val sound = soundResolver.resolve(
            event.packageName, decision.categoryId, decision.soundProfileId, snapshot.bindings
        )
        val resolved = if (sound.profileId != null) decision.copy(soundProfileId = sound.profileId) else decision
        DiagLog.add("命中 rule=${decision.matchedRuleId} sound=${sound.profileId} scope=${sound.scope} strategy=$strategy")

        if (snapshot.shadowMode) {
            DiagLog.add("影子模式：不改写")
            return
        }
        if (resolved.suppress) {
            runCatching { cancelOriginal(event.key) }
            return
        }
        repost(sbn, event, resolved, strategy, snapshot.profiles)
    }

    private fun effectiveStrategy(
        decision: Decision,
        global: SoundStrategy
    ): SoundStrategy = when {
        decision.soundStrategy != SoundStrategy.NONE -> decision.soundStrategy
        else -> global
    }

    private fun repost(
        sbn: StatusBarNotification,
        event: NotificationEvent,
        decision: Decision,
        strategy: SoundStrategy,
        profiles: List<com.luxxcas.notilab.core.model.SoundProfile>
    ) {
        val sequence = {
            cancelOriginal(event.key)
            val result = rewriter.repost(sbn, event, decision, profiles)
            DiagLog.add(if (result.isSuccess) "替换成功 -> ${event.key}" else "替换失败: ${result.exceptionOrNull()?.message}")
        }
        runCatching {
            if (strategy == SoundStrategy.INSTANT_MUTE && soundSuppressor != null) {
                soundSuppressor.withMutedSound(sequence)
            } else {
                sequence()
            }
        }.onFailure { DiagLog.add("替换异常，保留原通知: ${it.message}") }
    }

    fun onRemoved(key: String) {
        lastFingerprint.remove(key)
        rewriter.forget(key)
    }

    fun onServiceLost() { soundSuppressor?.forceRestore("NLS disconnected") }
}
