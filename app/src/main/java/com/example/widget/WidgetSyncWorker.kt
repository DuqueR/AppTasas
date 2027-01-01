package com.example.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.KambioApp

/**
 * Lightweight, battery-friendly periodic worker that keeps placed Kambio widgets synced
 * with fresh real exchange rates every 30 minutes while connected to a network.
 * Automatically cancels itself if no Kambio widgets remain on the home screen.
 */
class WidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!WidgetSyncCoordinator.hasActiveWidgets(applicationContext)) {
            WidgetSyncCoordinator.syncPeriodicSchedule(applicationContext)
            return Result.success()
        }

        val app = applicationContext as? KambioApp ?: return Result.success()
        return runCatching {
            val refreshResult = app.container.ratesRepository.refreshRates(
                force = true,
                triggerAlertEvaluation = false
            )
            WidgetSyncCoordinator.updateAllWidgetsDirectly(applicationContext)
            if (refreshResult.success) Result.success() else Result.retry()
        }.getOrElse {
            Result.retry()
        }
    }
}
