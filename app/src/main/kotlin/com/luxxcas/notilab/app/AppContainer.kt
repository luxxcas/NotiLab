package com.luxxcas.notilab.app

import android.content.Context
import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.forwarding.ForwardingStub
import com.luxxcas.notilab.notification.NotificationProcessor
import com.luxxcas.notilab.notification.NotificationProcessorProvider
import com.luxxcas.notilab.storage.DataStoreConfigRepository
import com.luxxcas.notilab.storage.DataStoreLogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual composition root: explicit dependencies, no DI framework. */
class AppContainer(context: Context) : NotificationProcessorProvider {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val configRepository = DataStoreConfigRepository(appContext, scope)
    private val logRepository = DataStoreLogRepository(appContext, scope)

    val engine = RuleEngine()
    val forwarding = ForwardingStub(logRepository)
    val state = AppState(configRepository, logRepository, engine, appContext.packageName)

    override val notificationProcessor = NotificationProcessor(
        context = appContext,
        configRepository = configRepository,
        logRepository = logRepository,
        engine = engine,
        selfPackage = appContext.packageName,
    )

    fun init(onReady: () -> Unit) {
        scope.launch(Dispatchers.IO) {
            configRepository.loadInitial()
            logRepository.loadInitial()
            state.refresh()
            onReady()
        }
    }
}
