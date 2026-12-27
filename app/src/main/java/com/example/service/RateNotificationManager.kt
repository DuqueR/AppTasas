package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.CurrencyPriceChange
import com.example.domain.MoneyFormatter
import com.example.domain.RateAlertBaseline
import com.example.domain.RateChangeDetector
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

object RateNotificationManager {

    const val CHANNEL_ID = "rate_alerts_channel"
    private const val NOTIFICATION_ID = 4102
    private const val PERIODIC_WORK_NAME = "calculadora_venezuela_rate_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Cambios en tasas y monedas",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisa cuando cambian el Dólar BCV, USDT, Euro o Bitcoin junto con su variación."
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun schedulePeriodicChecks(context: Context) {
        ensureChannel(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<RateAlertWorker>(
            30,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicChecks(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    /**
     * Evaluates fresh real rates against the persisted alert baseline.
     * On first real sync, silently seeds the baseline so no false alert is sent.
     * On subsequent real price changes, sends a scannable variation notification and updates baseline.
     */
    suspend fun evaluateAndNotifyIfChanged(
        context: Context,
        preferencesRepository: UserPreferencesRepository,
        newRates: ExchangeRates
    ) {
        if (!newRates.hasRealRates || newRates.sourceType == RateSourceType.MANUAL) return

        val prefs = preferencesRepository.getSnapshot()
        val baseline = RateAlertBaseline(
            bcv = prefs.lastAlertedBcv,
            usdt = prefs.lastAlertedUsdt,
            eur = prefs.lastAlertedEur,
            btc = prefs.lastAlertedBtc
        )

        if (!baseline.hasAnyBaseline) {
            preferencesRepository.saveAlertBaseline(
                bcv = newRates.usdToVes,
                usdt = newRates.usdtToVes,
                eur = newRates.eurToVes,
                btc = newRates.btcToUsd
            )
            return
        }

        val changes = RateChangeDetector.detectChanges(baseline, newRates)
        if (changes.isEmpty()) return

        // Update baseline immediately so we never duplicate the same alert
        preferencesRepository.saveAlertBaseline(
            bcv = newRates.usdToVes,
            usdt = newRates.usdtToVes,
            eur = newRates.eurToVes,
            btc = newRates.btcToUsd
        )

        if (prefs.priceAlertsEnabled && hasNotificationPermission(context)) {
            postPriceChangeNotification(context, changes, prefs.numberFormatStyle)
        }
    }

    fun postPriceChangeNotification(
        context: Context,
        changes: List<CurrencyPriceChange>,
        style: NumberFormatStyle
    ) {
        if (changes.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val lines = changes.map { change ->
            val arrow = if (change.isUp) "▲" else "▼"
            val sign = if (change.isUp) "+" else ""
            val pctStr = "$sign${MoneyFormatter.formatNumber(change.deltaPercent, style, 2)}%"
            val currentStr = if (change.asset == MarketRateAsset.BTC) {
                "$${MoneyFormatter.formatNumber(change.currentValue, style, 0)}"
            } else {
                "${MoneyFormatter.formatNumber(change.currentValue, style, 2)} Bs"
            }
            val diffStr = if (change.asset == MarketRateAsset.BTC) {
                "$sign$${MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 0)}"
            } else {
                val signedAbs = MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 2)
                "${if (change.isUp) "+" else "-"}$signedAbs Bs"
            }
            "${change.asset.shortTitle}: $currentStr  $arrow $pctStr ($diffStr)"
        }

        val title = if (changes.size == 1) {
            val c = changes.first()
            val verb = if (c.isUp) "subió" else "bajó"
            val sign = if (c.isUp) "+" else ""
            "${c.asset.fullTitle} $verb $sign${MoneyFormatter.formatNumber(c.deltaPercent, style, 2)}%"
        } else {
            "Cambio en ${changes.size} tasas de Venezuela"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
        lines.forEach { inboxStyle.addLine(it) }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }
}
