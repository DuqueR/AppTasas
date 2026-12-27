package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.service.RateNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CalculadoraVenezuelaApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RateNotificationManager.ensureChannel(this)
        appScope.launch {
            val prefs = container.preferencesRepository.getSnapshot()
            if (prefs.priceAlertsEnabled) {
                RateNotificationManager.schedulePeriodicChecks(this@CalculadoraVenezuelaApp)
            }
        }
    }
}
