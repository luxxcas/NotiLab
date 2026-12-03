package com.luxxcas.notilab.app

import android.content.Context
import com.luxxcas.notilab.notification.capture.CaptureCoordinator
import com.luxxcas.notilab.notification.channel.ChannelManager
import com.luxxcas.notilab.notification.listener.ListenerRegistry
import com.luxxcas.notilab.notification.writer.NotificationRewriter
import com.luxxcas.notilab.storage.JsonConfigStore

/** Manual DI. Single composition root, no annotation processing. */
object AppContainer {
    @Volatile var config: JsonConfigStore? = null
        private set

    fun init(context: Context) {
        val app = context.applicationContext
        val store = JsonConfigStore(app)
        config = store
        ChannelManager.ensureChannels(app, store.snapshot().profiles)

        val rewriter = NotificationRewriter(app)
        val coordinator = CaptureCoordinator(
            config = store,
            rewriter = rewriter,
            cancelOriginal = { key -> ListenerRegistry.cancel(key) },
            selfPackage = app.packageName
        )
        ListenerRegistry.coordinator = coordinator
    }
}
