package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.CalculadoraVenezuelaApp

/**
 * Battery-friendly background worker (Play-policy compliant, runs only with NetworkType.CONNECTED)
 * that fetches fresh real rates (BCV, USDT, Euro, BTC) and triggers local variation notifications
 * for the currencies enabled by the user.
 */
class RateAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CalculadoraVenezuelaApp ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.getSnapshot()
        if (!prefs.priceAlertsEnabled || prefs.enabledAlertAssets.isEmpty()) {
            return Result.success()
        }

        return runCatching {
            // Force a real network refresh when WorkManager wakes up so we never miss a rate change due to client TTL
            val refreshResult = container.ratesRepository.refreshRates(force = true)
            if (refreshResult.success) {
                val latest = container.ratesRepository.getActiveRatesOnce()
                RateNotificationManager.evaluateAndNotifyIfChanged(
                    context = applicationContext,
                    preferencesRepository = container.preferencesRepository,
                    newRates = latest
                )
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
