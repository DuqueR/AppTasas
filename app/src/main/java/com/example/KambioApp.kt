package com.example

import android.app.Application
import android.content.res.Configuration
import com.example.di.AppContainer
import com.example.service.PushNotificationManager
import com.example.service.RateNotificationManager
import com.example.ui.theme.ThemeMode
import com.example.widget.WidgetSyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KambioApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastNightModeFlag: Int = Configuration.UI_MODE_NIGHT_UNDEFINED

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        lastNightModeFlag = WidgetSyncCoordinator.nightModeFlag(resources.configuration)
        RateNotificationManager.ensureChannel(this)
        appScope.launch {
            val prefs = container.preferencesRepository.getSnapshot()
            val hasTargets = runCatching {
                container.targetPriceAlertRepository.getActiveAlertsOnce().isNotEmpty()
            }.getOrDefault(false)
            if (prefs.priceAlertsEnabled || hasTargets) {
                RateNotificationManager.schedulePeriodicChecks(
                    context = this@KambioApp,
                    intervalMinutes = prefs.alertCheckIntervalMinutes,
                    replaceExisting = false
                )
            }
            WidgetSyncCoordinator.syncPeriodicSchedule(this@KambioApp)
            PushNotificationManager.syncSubscriptions(
                context = this@KambioApp,
                prefs = prefs,
                preferencesRepository = container.preferencesRepository
            )
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val currentNightMode = WidgetSyncCoordinator.nightModeFlag(newConfig)
        if (currentNightMode != lastNightModeFlag) {
            lastNightModeFlag = currentNightMode
            if (::container.isInitialized && WidgetSyncCoordinator.hasActiveWidgets(this)) {
                appScope.launch {
                    val prefs = container.preferencesRepository.getSnapshot()
                    if (prefs.widgetThemeMode == ThemeMode.SYSTEM) {
                        WidgetSyncCoordinator.updateAllWidgetsDirectly(this@KambioApp)
                    }
                }
            }
        }
    }
}
