package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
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

    const val CHANNEL_ID_LOCAL = "rate_alerts_local_channel"
    const val CHANNEL_ID_PUSH = "rate_alerts_push_channel"

    private const val NOTIFICATION_ID_LOCAL = 4102
    private const val NOTIFICATION_ID_PUSH = 4103
    private const val NOTIFICATION_ID_TEST = 4104
    private const val PERIODIC_WORK_NAME = "calculadora_venezuela_rate_alerts"
    private const val PETROL_ACCENT_COLOR = 0xFF194756.toInt()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val localChannel = NotificationChannel(
                CHANNEL_ID_LOCAL,
                "Alertas locales de tasas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa automáticamente cuando BCV, USDT o Euro cambian de precio."
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(245, 166, 75)
            }

            val pushChannel = NotificationChannel(
                CHANNEL_ID_PUSH,
                "Notificaciones Push de tasas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas en tiempo real vía Firebase Cloud Messaging (FCM) por variación de divisas."
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(245, 166, 75)
            }

            manager.createNotificationChannel(localChannel)
            manager.createNotificationChannel(pushChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun schedulePeriodicChecks(
        context: Context,
        intervalMinutes: Int = 15,
        replaceExisting: Boolean = false
    ) {
        ensureChannel(context)
        val clampedInterval = intervalMinutes.coerceIn(15, 120).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<RateAlertWorker>(
            clampedInterval,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicChecks(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    /**
     * Evaluates fresh real rates against the persisted alert baseline, honoring the user's
     * selected currencies (BCV, USDT, Euro, BTC).
     */
    suspend fun evaluateAndNotifyIfChanged(
        context: Context,
        preferencesRepository: UserPreferencesRepository,
        newRates: ExchangeRates
    ): Boolean {
        if (!newRates.hasRealRates || newRates.sourceType == RateSourceType.MANUAL) return false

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
            return false
        }

        val enabledAssets = prefs.enabledAlertAssets
        val changes = RateChangeDetector.detectChanges(
            baseline = baseline,
            current = newRates,
            enabledAssets = enabledAssets
        )

        // Always update baseline for all available real rates so re-enabling a currency never fires stale alerts
        preferencesRepository.saveAlertBaseline(
            bcv = newRates.usdToVes,
            usdt = newRates.usdtToVes,
            eur = newRates.eurToVes,
            btc = newRates.btcToUsd
        )

        if (changes.isEmpty()) return false

        val summary = buildSummaryLine(changes.first(), prefs.numberFormatStyle)
        if (prefs.priceAlertsEnabled && hasNotificationPermission(context)) {
            postPriceChangeNotification(
                context = context,
                changes = changes,
                style = prefs.numberFormatStyle,
                isPush = false
            )
            preferencesRepository.recordLastAlert(summary)
            return true
        }
        return false
    }

    fun postPriceChangeNotification(
        context: Context,
        changes: List<CurrencyPriceChange>,
        style: NumberFormatStyle,
        isPush: Boolean = false
    ) {
        if (changes.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val lines = changes.map { change -> buildSummaryLine(change, style) }
        val primaryAsset = changes.first().asset

        val title = if (changes.size == 1) {
            val c = changes.first()
            val verb = if (c.isUp) "subió" else "bajó"
            val sign = if (c.isUp) "+" else ""
            if (c.deltaPercent.compareTo(BigDecimal.ZERO) == 0) {
                "Actualización · ${c.asset.fullTitle}"
            } else {
                "${c.asset.fullTitle} $verb $sign${MoneyFormatter.formatNumber(c.deltaPercent, style, 2)}%"
            }
        } else {
            "Variación en ${changes.size} divisas (Venezuela)"
        }

        val channelId = if (isPush) CHANNEL_ID_PUSH else CHANNEL_ID_LOCAL
        val notificationId = if (isPush) NOTIFICATION_ID_PUSH else NOTIFICATION_ID_LOCAL

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_MARKET_ASSET, primaryAsset.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .setSummaryText(if (isPush) "Alerta Push · Tasas en tiempo real" else "Alerta local · Toca para ver gráfico")
        lines.forEach { inboxStyle.addLine(it) }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(PETROL_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun postGenericPushNotification(
        context: Context,
        title: String,
        body: String,
        targetAsset: MarketRateAsset? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetAsset != null) {
                putExtra(MainActivity.EXTRA_OPEN_MARKET_ASSET, targetAsset.id)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_PUSH,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_PUSH)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(PETROL_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_PUSH, notification)
        }
    }

    /**
     * Dispatches a real local test notification using the device's current cached BCV / USDT / EUR rates
     * so the user can verify permissions, sound, and deep-link navigation immediately.
     */
    fun postTestNotification(
        context: Context,
        rates: ExchangeRates,
        style: NumberFormatStyle
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val lines = buildList {
            if (rates.usdToVes > BigDecimal.ZERO) {
                add("BCV: ${MoneyFormatter.formatNumber(rates.usdToVes, style, 2)} Bs · Monitoreo activo")
            }
            if (rates.usdtToVes > BigDecimal.ZERO) {
                add("USDT: ${MoneyFormatter.formatNumber(rates.usdtToVes, style, 2)} Bs · Monitoreo activo")
            }
            if (rates.eurToVes > BigDecimal.ZERO) {
                add("Euro: ${MoneyFormatter.formatNumber(rates.eurToVes, style, 2)} Bs · Monitoreo activo")
            }
            if (isEmpty()) {
                add("Recibirás avisos automáticos cuando cambien BCV, USDT o Euro.")
            }
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_MARKET_ASSET, MarketRateAsset.BCV.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_TEST,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle("Alertas de tasas listas")
            .setSummaryText("Prueba local · Toca para abrir Tasas")
        lines.forEach { inboxStyle.addLine(it) }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_LOCAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(PETROL_ACCENT_COLOR)
            .setContentTitle("Alertas de tasas listas")
            .setContentText(lines.first())
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST, notification)
            true
        }.getOrDefault(false)
    }

    fun buildSummaryLine(change: CurrencyPriceChange, style: NumberFormatStyle): String {
        val arrow = if (change.isUp) "▲" else "▼"
        val sign = if (change.isUp) "+" else ""
        val currentStr = if (change.asset == MarketRateAsset.BTC) {
            "$${MoneyFormatter.formatNumber(change.currentValue, style, 0)}"
        } else {
            "${MoneyFormatter.formatNumber(change.currentValue, style, 2)} Bs"
        }
        if (change.deltaPercent.compareTo(BigDecimal.ZERO) == 0 && change.deltaValue.compareTo(BigDecimal.ZERO) == 0) {
            return "${change.asset.shortTitle}: $currentStr"
        }
        val pctStr = "$sign${MoneyFormatter.formatNumber(change.deltaPercent, style, 2)}%"
        val diffStr = if (change.asset == MarketRateAsset.BTC) {
            "$sign$${MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 0)}"
        } else {
            val signedAbs = MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 2)
            "${if (change.isUp) "+" else "-"}$signedAbs Bs"
        }
        return "${change.asset.shortTitle}: $currentStr  $arrow $pctStr ($diffStr)"
    }
}
