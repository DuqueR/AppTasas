package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.CalculadoraVenezuelaApp

/**
 * Battery-friendly background worker (Play-policy compliant, runs only with NetworkType.CONNECTED)
 * that checks real rates via the cached Edge CDN / public APIs and notifies the user
 * whenever BCV, USDT, EUR, or BTC changes meaningfully.
 */
class RateAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CalculadoraVenezuelaApp ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.getSnapshot()
        if (!prefs.priceAlertsEnabled) return Result.success()

        return runCatching {
            container.ratesRepository.refreshRates(force = false)
            val latest = container.ratesRepository.getActiveRatesOnce()
            RateNotificationManager.evaluateAndNotifyIfChanged(
                context = applicationContext,
                preferencesRepository = container.preferencesRepository,
                newRates = latest
            )
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
