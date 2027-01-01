package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.KambioApp
import com.example.widget.WidgetSyncCoordinator

/**
 * Battery-friendly background worker (Play-policy compliant, runs only with NetworkType.CONNECTED)
 * that fetches fresh real rates (BCV, USDT, Euro, BTC) and evaluates BOTH general variation alerts
 * and continuous user-defined target-price alerts.
 */
class RateAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? KambioApp ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.getSnapshot()
        val activeTargetAlerts = container.targetPriceAlertRepository.getActiveAlertsOnce()

        val shouldRunGeneralAlerts = prefs.priceAlertsEnabled && prefs.enabledAlertAssets.isNotEmpty()
        val shouldRunTargetAlerts = activeTargetAlerts.isNotEmpty()
        if (!shouldRunGeneralAlerts && !shouldRunTargetAlerts) {
            return Result.success()
        }

        return runCatching {
            val refreshResult = container.ratesRepository.refreshRates(
                force = true,
                triggerAlertEvaluation = false
            )
            if (refreshResult.success) {
                container.preferencesRepository.recordLastBackgroundCheck()
                val latest = container.ratesRepository.getActiveRatesOnce()
                WidgetSyncCoordinator.updateAllWidgetsDirectly(applicationContext)
                if (shouldRunGeneralAlerts) {
                    RateNotificationManager.evaluateAndNotifyIfChanged(
                        context = applicationContext,
                        preferencesRepository = container.preferencesRepository,
                        newRates = latest
                    )
                }
                if (shouldRunTargetAlerts) {
                    RateNotificationManager.evaluateTargetAlertsAndNotify(
                        context = applicationContext,
                        targetAlertRepository = container.targetPriceAlertRepository,
                        preferencesRepository = container.preferencesRepository,
                        newRates = latest
                    )
                }
                Result.success()
            } else {
                Result.retry()
            }
        }.getOrElse {
            Result.retry()
        }
    }
}
