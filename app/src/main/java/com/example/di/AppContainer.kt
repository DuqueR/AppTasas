package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.RatesApiService
import com.example.data.repository.HistoryRepository
import com.example.data.repository.RatesRepository
import com.example.data.repository.ShoppingRepository
import com.example.domain.model.MarketRateAsset
import com.example.service.LocalOcrService
import com.example.service.PushNotificationManager
import com.example.service.RateNotificationManager
import com.example.widget.QuickRateWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(val context: Context) {

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.build(context) }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context)
    }

    val apiService: RatesApiService by lazy { RatesApiService.create(context) }

    val ratesRepository: RatesRepository by lazy {
        RatesRepository(
            context = context,
            cachedRateDao = database.cachedRateDao(),
            rateHistoryDao = database.rateHistoryDao(),
            preferencesRepository = preferencesRepository,
            apiService = apiService,
            onRatesUpdated = {
                QuickRateWidgetProvider.requestWidgetUpdate(context)
                backgroundScope.launch {
                    val latest = ratesRepository.getActiveRatesOnce()
                    RateNotificationManager.evaluateAndNotifyIfChanged(
                        context = context,
                        preferencesRepository = preferencesRepository,
                        newRates = latest
                    )
                }
            }
        )
    }

    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(database.historyDao())
    }

    val shoppingRepository: ShoppingRepository by lazy {
        ShoppingRepository(database.shoppingDao())
    }

    val localOcrService: LocalOcrService by lazy { LocalOcrService() }

    fun isFcmConfigured(): Boolean = PushNotificationManager.isFcmConfigured(context)

    suspend fun setPriceAlertsEnabled(enabled: Boolean) {
        preferencesRepository.setPriceAlertsEnabled(enabled)
        val prefs = preferencesRepository.getSnapshot()
        if (enabled) {
            val current = ratesRepository.getActiveRatesOnce()
            if (current.hasRealRates) {
                preferencesRepository.saveAlertBaseline(
                    bcv = current.usdToVes,
                    usdt = current.usdtToVes,
                    eur = current.eurToVes,
                    btc = current.btcToUsd
                )
            }
            RateNotificationManager.schedulePeriodicChecks(
                context = context,
                intervalMinutes = prefs.alertCheckIntervalMinutes,
                replaceExisting = true
            )
        } else {
            RateNotificationManager.cancelPeriodicChecks(context)
        }
        PushNotificationManager.syncSubscriptions(context, prefs, preferencesRepository)
    }

    suspend fun setAlertAssetEnabled(asset: MarketRateAsset, enabled: Boolean) {
        preferencesRepository.setAlertAssetEnabled(asset, enabled)
        val prefs = preferencesRepository.getSnapshot()
        PushNotificationManager.syncSubscriptions(context, prefs, preferencesRepository)
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        preferencesRepository.setPushAlertsEnabled(enabled)
        val prefs = preferencesRepository.getSnapshot()
        PushNotificationManager.syncSubscriptions(context, prefs, preferencesRepository)
    }

    suspend fun setAlertCheckIntervalMinutes(minutes: Int) {
        preferencesRepository.setAlertCheckIntervalMinutes(minutes)
        val prefs = preferencesRepository.getSnapshot()
        if (prefs.priceAlertsEnabled) {
            RateNotificationManager.schedulePeriodicChecks(
                context = context,
                intervalMinutes = prefs.alertCheckIntervalMinutes,
                replaceExisting = true
            )
        }
    }

    suspend fun sendTestRateNotification(): Boolean {
        val prefs = preferencesRepository.getSnapshot()
        val rates = ratesRepository.getActiveRatesOnce()
        val posted = RateNotificationManager.postTestNotification(
            context = context,
            rates = rates,
            style = prefs.numberFormatStyle
        )
        if (posted) {
            preferencesRepository.recordLastAlert("Prueba local enviada correctamente")
        }
        return posted
    }

    suspend fun clearAllLocalData() {
        RateNotificationManager.cancelPeriodicChecks(context)
        PushNotificationManager.unsubscribeAll(context)
        historyRepository.clearAll()
        shoppingRepository.clearAll()
        ratesRepository.clearCachedRates()
        preferencesRepository.clearAll()
        QuickRateWidgetProvider.requestWidgetUpdate(context)
    }
}
