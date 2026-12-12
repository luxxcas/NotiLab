/**
 * 应用依赖装配入口：集中创建仓库、规则引擎、通知处理器和转发网关。
 */
package com.luxxcas.notilab.app

import android.content.Context
import com.luxxcas.notilab.core.engine.RuleEngine
import com.luxxcas.notilab.core.port.ListenerHealthMonitor
import com.luxxcas.notilab.forwarding.MultiPlatformGateway
import com.luxxcas.notilab.notification.NotificationProcessor
import com.luxxcas.notilab.notification.NotificationProcessorProvider
import com.luxxcas.notilab.storage.DataStoreConfigRepository
import com.luxxcas.notilab.storage.DataStoreLogRepository
import com.luxxcas.notilab.storage.SecureTokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 手工装配根：显式创建依赖，不引入 Hilt 等 DI 框架。 */
class AppContainer(context: Context) : NotificationProcessorProvider {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val configRepository = DataStoreConfigRepository(appContext, scope)
    private val logRepository = DataStoreLogRepository(appContext, scope)

    val engine = RuleEngine()
    override val listenerHealth = ListenerHealthMonitor()
    private val tokenStore = SecureTokenStore(appContext)
    val forwardingGateway = MultiPlatformGateway { platform, field -> tokenStore.credential(platform, field) }
    val state = AppState(
        configRepository = configRepository,
        logRepository = logRepository,
        engine = engine,
        selfPackage = appContext.packageName,
        tokenStore = tokenStore,
        forwardingGateway = forwardingGateway,
        listenerHealth = listenerHealth,
    )

    override val notificationProcessor = NotificationProcessor(
        context = appContext,
        configRepository = configRepository,
        logRepository = logRepository,
        engine = engine,
        selfPackage = appContext.packageName,
        forwardingGateway = forwardingGateway,
        onLogChanged = { state.refreshLogs() },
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
