package com.luxxcas.notilab.app

import android.content.Context
import com.luxxcas.notilab.notification.capture.CaptureCoordinator
import com.luxxcas.notilab.notification.capture.SoundSuppressor
import com.luxxcas.notilab.notification.channel.ChannelManager
import com.luxxcas.notilab.notification.channel.FullTakeoverPolicy
import com.luxxcas.notilab.notification.listener.ListenerRegistry
import com.luxxcas.notilab.notification.writer.NotificationRewriter
import com.luxxcas.notilab.storage.JsonConfigStore

/** Manual DI. Single composition root, no annotation processing. */
object AppContainer {
    @Volatile var context: Context? = null
        private set
    @Volatile var config: JsonConfigStore? = null
        private set
    @Volatile var suppressor: SoundSuppressor? = null
        private set
    @Volatile var takeover: FullTakeoverPolicy? = null
        private set

    fun init(context: Context) {
        val app = context.applicationContext
        this.context = app
        val store = JsonConfigStore(app)
        config = store
        val snap = store.snapshot()
        ChannelManager.ensureChannels(app, snap.profiles)

        val suppressor = SoundSuppressor(app)
        val takeover = FullTakeoverPolicy(app)
        this.suppressor = suppressor
        this.takeover = takeover

        // Pre-build echo channels off the hot path for full-takeover apps.
        if (snap.nativeSoundStrategy == com.luxxcas.notilab.core.model.SoundStrategy.FULL_TAKEOVER) {
            snap.watchedPackages.forEach { takeover.ensureEchoChannel(it, null) }
        }

        val coordinator = CaptureCoordinator(
            config = store,
            rewriter = NotificationRewriter(app),
            cancelOriginal = { key -> ListenerRegistry.cancel(key) },
            selfPackage = app.packageName,
            soundSuppressor = suppressor,
            takeoverPolicy = takeover
        )
        ListenerRegistry.coordinator = coordinator
    }

    fun onServiceLost() {
        suppressor?.forceRestore("service lost")
    }
}
