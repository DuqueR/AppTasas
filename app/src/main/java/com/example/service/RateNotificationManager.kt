package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.TargetPriceAlertRepository
import com.example.domain.CurrencyPriceChange
import com.example.domain.MoneyFormatter
import com.example.domain.RateAlertBaseline
import com.example.domain.RateChangeDetector
import com.example.domain.TargetPriceAlertEvaluator
import com.example.domain.TriggeredTargetAlert
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import com.example.ui.theme.TextSizePreference
import com.example.widget.WidgetSyncCoordinator
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

data class NotificationTickerChip(
    val label: String,
    val value: String
)

enum class NotificationBadgeTone(
    @DrawableRes val backgroundRes: Int,
    val textColor: Int
) {
    UP(R.drawable.bg_notif_badge_up, Color.WHITE),
    DOWN(R.drawable.bg_notif_badge_down, Color.WHITE),
    ACCENT(R.drawable.bg_notif_badge_accent, 0xFF102C36.toInt())
}

object RateNotificationManager {

    const val CHANNEL_ID_LOCAL = "rate_alerts_local_channel"
    const val CHANNEL_ID_PUSH = "rate_alerts_push_channel"

    private const val NOTIFICATION_ID_LOCAL = 4102
    private const val NOTIFICATION_ID_PUSH = 4103
    private const val NOTIFICATION_ID_TEST = 4104
    private const val NOTIFICATION_ID_TARGET = 4105
    private const val PERIODIC_WORK_NAME = "kambio_rate_alerts"
    private const val LEGACY_PERIODIC_WORK_NAME = "calculadora_venezuela_rate_alerts"
    private const val NOTIFICATION_ACCENT_COLOR = 0xFFF5A64B.toInt()
    private val evaluationMutex = Mutex()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val localChannel = NotificationChannel(
                CHANNEL_ID_LOCAL,
                "Alertas de tasas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa automáticamente cuando BCV, USDT o Euro cambian de precio."
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(245, 166, 75)
            }

            val pushChannel = NotificationChannel(
                CHANNEL_ID_PUSH,
                "Alertas instantáneas de tasas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos en tiempo real cuando se registran cambios en las tasas."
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

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return true
        return runCatching { powerManager.isIgnoringBatteryOptimizations(context.packageName) }
            .getOrDefault(true)
    }

    /**
     * Play-policy-compliant deep link to Kambio's standard Android App Info settings screen
     * where the user can set Battery usage to "Unrestricted" ("Sin restricciones") without
     * declaring the restricted REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission.
     */
    fun openAppBatterySettings(context: Context) {
        val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appDetailsIntent) }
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
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
            .build()

        runCatching {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)
            wm.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun cancelPeriodicChecks(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        }
    }

    suspend fun evaluateAndNotifyIfChanged(
        context: Context,
        preferencesRepository: UserPreferencesRepository,
        newRates: ExchangeRates
    ): Boolean = evaluationMutex.withLock {
        if (!newRates.hasRealRates || newRates.sourceType == RateSourceType.MANUAL) return@withLock false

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
            return@withLock false
        }

        val enabledAssets = prefs.enabledAlertAssets
        val changes = RateChangeDetector.detectChanges(
            baseline = baseline,
            current = newRates,
            enabledAssets = enabledAssets
        )
        val changedAssets = changes.map { it.asset }.toSet()

        fun nextBaseline(asset: MarketRateAsset, prevVal: BigDecimal, currVal: BigDecimal): BigDecimal {
            return if (prevVal <= BigDecimal.ZERO || asset !in enabledAssets || asset in changedAssets) {
                currVal
            } else {
                prevVal
            }
        }

        preferencesRepository.saveAlertBaseline(
            bcv = nextBaseline(MarketRateAsset.BCV, baseline.bcv, newRates.usdToVes),
            usdt = nextBaseline(MarketRateAsset.USDT, baseline.usdt, newRates.usdtToVes),
            eur = nextBaseline(MarketRateAsset.EUR, baseline.eur, newRates.eurToVes),
            btc = nextBaseline(MarketRateAsset.BTC, baseline.btc, newRates.btcToUsd)
        )

        if (changes.isEmpty()) return@withLock false

        val summary = buildSummaryLine(changes.first(), prefs.numberFormatStyle)
        if (prefs.priceAlertsEnabled && hasNotificationPermission(context)) {
            postPriceChangeNotification(
                context = context,
                changes = changes,
                style = prefs.numberFormatStyle,
                isPush = false,
                currentRates = newRates,
                textSizePreference = prefs.textSizePreference
            )
            preferencesRepository.recordLastAlert(summary)
            return@withLock true
        }
        return@withLock false
    }

    suspend fun evaluateTargetAlertsAndNotify(
        context: Context,
        targetAlertRepository: TargetPriceAlertRepository,
        preferencesRepository: UserPreferencesRepository,
        newRates: ExchangeRates
    ): Int = evaluationMutex.withLock {
        if (!newRates.hasRealRates || newRates.sourceType == RateSourceType.MANUAL) return@withLock 0
        val activeAlerts = targetAlertRepository.getActiveAlertsOnce()
        if (activeAlerts.isEmpty()) return@withLock 0

        val eval = TargetPriceAlertEvaluator.evaluate(activeAlerts, newRates)
        if (eval.updatedAlerts.isNotEmpty()) {
            targetAlertRepository.updateEvaluatedAlerts(eval.updatedAlerts)
        }
        if (eval.triggered.isEmpty() || !hasNotificationPermission(context)) {
            return@withLock 0
        }

        val prefs = preferencesRepository.getSnapshot()
        postTargetAlertNotifications(
            context = context,
            triggered = eval.triggered,
            style = prefs.numberFormatStyle,
            currentRates = newRates,
            textSizePreference = prefs.textSizePreference
        )
        val first = eval.triggered.first()
        val priceFormatted = formatAssetPrice(first.alert.asset, first.currentPrice, prefs.numberFormatStyle)
        preferencesRepository.recordLastAlert("Objetivo ${first.alert.asset.shortTitle}: $priceFormatted")
        return@withLock eval.triggered.size
    }

    fun postTargetAlertNotifications(
        context: Context,
        triggered: List<TriggeredTargetAlert>,
        style: NumberFormatStyle,
        currentRates: ExchangeRates? = null,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ) {
        if (triggered.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val primary = triggered.first()
        val heroPrice = formatAssetPrice(primary.alert.asset, primary.currentPrice, style)
        val targetStr = formatAssetPrice(primary.alert.asset, primary.alert.targetPrice, style)
        val heroSubtitle = if (triggered.size == 1) {
            "${shortDisplayLabel(primary.alert.asset)} · Meta ${primary.alert.direction.shortSymbol} $targetStr"
        } else {
            "${shortDisplayLabel(primary.alert.asset)} · +${triggered.size - 1} metas más"
        }
        val chips = buildList {
            triggered.take(3).forEach { item ->
                add(
                    NotificationTickerChip(
                        label = item.alert.asset.shortTitle,
                        value = formatCompactValue(item.alert.asset, item.currentPrice, style)
                    )
                )
            }
            if (size < 3 && currentRates != null) {
                buildSnapshotChips(currentRates, style).forEach { chip ->
                    if (size < 3 && none { it.label == chip.label }) {
                        add(chip)
                    }
                }
            }
        }

        val notification = buildKambioCardNotification(
            context = context,
            channelId = CHANNEL_ID_LOCAL,
            notificationId = NOTIFICATION_ID_TARGET,
            heroPrice = heroPrice,
            heroSubtitle = heroSubtitle,
            badgeText = "★ Meta",
            badgeTone = NotificationBadgeTone.ACCENT,
            chips = chips,
            fallbackTitle = "Meta alcanzada · ${primary.alert.asset.shortTitle}",
            fallbackText = "$heroPrice (${primary.alert.direction.shortSymbol} $targetStr)",
            primaryAsset = primary.alert.asset,
            category = NotificationCompat.CATEGORY_ALARM,
            textSizePreference = textSizePreference
        )

        notifySafely(context, NOTIFICATION_ID_TARGET, notification)
    }

    fun postPriceChangeNotification(
        context: Context,
        changes: List<CurrencyPriceChange>,
        style: NumberFormatStyle,
        isPush: Boolean = false,
        currentRates: ExchangeRates? = null,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ) {
        if (changes.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val primary = changes.first()
        val heroPrice = formatAssetPrice(primary.asset, primary.currentValue, style)
        val hasDelta = primary.deltaPercent.compareTo(BigDecimal.ZERO) != 0 ||
            primary.deltaValue.compareTo(BigDecimal.ZERO) != 0

        val badgeTone = when {
            !hasDelta -> NotificationBadgeTone.ACCENT
            primary.isUp -> NotificationBadgeTone.UP
            else -> NotificationBadgeTone.DOWN
        }
        val badgeText = if (hasDelta) {
            val arrow = if (primary.isUp) "▲" else "▼"
            val sign = if (primary.isUp) "+" else ""
            "$arrow $sign${MoneyFormatter.formatNumber(primary.deltaPercent, style, 1)}%"
        } else {
            "● Actualizado"
        }

        val heroSubtitle = if (hasDelta) {
            val diffCompact = formatSignedDiff(primary, style)
            "${shortDisplayLabel(primary.asset)} · $diffCompact"
        } else {
            shortDisplayLabel(primary.asset)
        }

        val chips = buildList {
            changes.take(3).forEach { c ->
                add(
                    NotificationTickerChip(
                        label = c.asset.shortTitle,
                        value = formatCompactValue(c.asset, c.currentValue, style)
                    )
                )
            }
            if (size < 3 && currentRates != null) {
                buildSnapshotChips(currentRates, style).forEach { chip ->
                    if (size < 3 && none { it.label == chip.label }) {
                        add(chip)
                    }
                }
            }
        }

        val fallbackTitle = if (hasDelta) {
            "${primary.asset.shortTitle} ${if (primary.isUp) "subió" else "bajó"} ${if (primary.isUp) "+" else ""}${MoneyFormatter.formatNumber(primary.deltaPercent, style, 1)}%"
        } else {
            "${shortDisplayLabel(primary.asset)} actualizado"
        }
        val fallbackText = "$heroPrice · $badgeText"

        val channelId = if (isPush) CHANNEL_ID_PUSH else CHANNEL_ID_LOCAL
        val notificationId = if (isPush) NOTIFICATION_ID_PUSH else NOTIFICATION_ID_LOCAL

        val notification = buildKambioCardNotification(
            context = context,
            channelId = channelId,
            notificationId = notificationId,
            heroPrice = heroPrice,
            heroSubtitle = heroSubtitle,
            badgeText = badgeText,
            badgeTone = badgeTone,
            chips = chips,
            fallbackTitle = fallbackTitle,
            fallbackText = fallbackText,
            primaryAsset = primary.asset,
            category = NotificationCompat.CATEGORY_STATUS,
            textSizePreference = textSizePreference
        )

        notifySafely(context, notificationId, notification)
    }

    fun postGenericPushNotification(
        context: Context,
        title: String,
        body: String,
        targetAsset: MarketRateAsset? = null,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val asset = targetAsset ?: MarketRateAsset.BCV
        val notification = buildKambioCardNotification(
            context = context,
            channelId = CHANNEL_ID_PUSH,
            notificationId = NOTIFICATION_ID_PUSH,
            heroPrice = title.trim().take(28),
            heroSubtitle = body.trim().take(42),
            badgeText = "● Kambio",
            badgeTone = NotificationBadgeTone.ACCENT,
            chips = emptyList(),
            fallbackTitle = title.trim(),
            fallbackText = body.trim(),
            primaryAsset = asset,
            category = NotificationCompat.CATEGORY_STATUS,
            textSizePreference = textSizePreference
        )

        notifySafely(context, NOTIFICATION_ID_PUSH, notification)
    }

    /**
     * Dispatches a live Option 3 Kambio card test notification with the current cached
     * BCV / USDT / EUR rates so the user sees the exact production notification immediately.
     */
    fun postTestNotification(
        context: Context,
        rates: ExchangeRates,
        style: NumberFormatStyle,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val notification = buildTestCardNotification(context, rates, style, textSizePreference)
        return notifySafely(context, NOTIFICATION_ID_TEST, notification)
    }

    private fun notifySafely(
        context: Context,
        notificationId: Int,
        notification: Notification
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    internal fun buildTestCardNotification(
        context: Context,
        rates: ExchangeRates,
        style: NumberFormatStyle,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ): Notification {
        val chips = buildSnapshotChips(rates, style)
        val hasBcv = rates.usdToVes > BigDecimal.ZERO
        val heroPrice = when {
            hasBcv -> "${MoneyFormatter.formatNumber(rates.usdToVes, style, 2)} Bs"
            rates.usdtToVes > BigDecimal.ZERO -> "${MoneyFormatter.formatNumber(rates.usdtToVes, style, 2)} Bs"
            else -> "Alertas listas"
        }
        val heroSubtitle = when {
            hasBcv -> "Dólar BCV · Monitoreo activo"
            rates.usdtToVes > BigDecimal.ZERO -> "USDT · Monitoreo activo"
            else -> "BCV, USDT y Euro en tiempo real"
        }
        val primaryAsset = if (hasBcv) MarketRateAsset.BCV else MarketRateAsset.USDT

        return buildKambioCardNotification(
            context = context,
            channelId = CHANNEL_ID_LOCAL,
            notificationId = NOTIFICATION_ID_TEST,
            heroPrice = heroPrice,
            heroSubtitle = heroSubtitle,
            badgeText = "● En vivo",
            badgeTone = NotificationBadgeTone.ACCENT,
            chips = chips,
            fallbackTitle = "Dólar BCV · $heroPrice",
            fallbackText = chips.joinToString(" · ") { "${it.label} ${it.value}" }.ifBlank { heroSubtitle },
            primaryAsset = primaryAsset,
            category = NotificationCompat.CATEGORY_STATUS,
            textSizePreference = textSizePreference
        )
    }

    internal fun buildKambioCardNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        heroPrice: String,
        heroSubtitle: String,
        badgeText: String,
        badgeTone: NotificationBadgeTone,
        chips: List<NotificationTickerChip>,
        fallbackTitle: String,
        fallbackText: String,
        primaryAsset: MarketRateAsset,
        category: String,
        textSizePreference: TextSizePreference = TextSizePreference.NORMAL
    ): Notification {
        val openChartIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_MARKET_ASSET, primaryAsset.id)
        }
        val openChartPending = PendingIntent.getActivity(
            context,
            notificationId * 10 + 1,
            openChartIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openCalcIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, MainActivity.SHORTCUT_USD_BS)
        }
        val openCalcPending = PendingIntent.getActivity(
            context,
            notificationId * 10 + 2,
            openCalcIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val systemFontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.65f)

        val collapsedHeroSp = WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 17.5f,
            preference = textSizePreference,
            text = heroPrice,
            shrinkThresholdChars = 13,
            minSp = 12.5f,
            maxSlotHeightDp = 24f,
            systemFontScale = systemFontScale
        )
        val expandedHeroSp = WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 19.5f,
            preference = textSizePreference,
            text = heroPrice,
            shrinkThresholdChars = 13,
            minSp = 13.5f,
            maxSlotHeightDp = 28f,
            systemFontScale = systemFontScale
        )
        val collapsedSubtitleSp = WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 11.5f,
            preference = textSizePreference,
            minSp = 9.5f,
            maxSlotHeightDp = 15f,
            systemFontScale = systemFontScale
        )
        val expandedSubtitleSp = WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 12f,
            preference = textSizePreference,
            minSp = 10f,
            maxSlotHeightDp = 17f,
            systemFontScale = systemFontScale
        )
        val badgeSp = WidgetSyncCoordinator.scaledWidgetSp(
            baseSp = 11.5f,
            preference = textSizePreference,
            minSp = 9.5f,
            maxSlotHeightDp = 17f,
            systemFontScale = systemFontScale
        )

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_kambio_collapsed).apply {
            setTextViewText(R.id.notif_hero_price, heroPrice)
            setTextViewTextSize(R.id.notif_hero_price, TypedValue.COMPLEX_UNIT_SP, collapsedHeroSp)
            setTextViewText(R.id.notif_hero_subtitle, heroSubtitle)
            setTextViewTextSize(R.id.notif_hero_subtitle, TypedValue.COMPLEX_UNIT_SP, collapsedSubtitleSp)
            setTextViewText(R.id.notif_delta_badge, badgeText)
            setTextViewTextSize(R.id.notif_delta_badge, TypedValue.COMPLEX_UNIT_SP, badgeSp)
            setInt(R.id.notif_delta_badge, "setBackgroundResource", badgeTone.backgroundRes)
            setTextColor(R.id.notif_delta_badge, badgeTone.textColor)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_kambio_expanded).apply {
            setTextViewText(R.id.notif_hero_price, heroPrice)
            setTextViewTextSize(R.id.notif_hero_price, TypedValue.COMPLEX_UNIT_SP, expandedHeroSp)
            setTextViewText(R.id.notif_hero_subtitle, heroSubtitle)
            setTextViewTextSize(R.id.notif_hero_subtitle, TypedValue.COMPLEX_UNIT_SP, expandedSubtitleSp)
            setTextViewText(R.id.notif_delta_badge, badgeText)
            setTextViewTextSize(R.id.notif_delta_badge, TypedValue.COMPLEX_UNIT_SP, badgeSp)
            setInt(R.id.notif_delta_badge, "setBackgroundResource", badgeTone.backgroundRes)
            setTextColor(R.id.notif_delta_badge, badgeTone.textColor)

            if (chips.isEmpty()) {
                setViewVisibility(R.id.notif_tickers_row, View.GONE)
            } else {
                setViewVisibility(R.id.notif_tickers_row, View.VISIBLE)
                bindChip(
                    this,
                    chips.getOrNull(0),
                    R.id.notif_chip_1,
                    R.id.notif_chip_1_label,
                    R.id.notif_chip_1_value,
                    textSizePreference,
                    systemFontScale
                )
                bindChip(
                    this,
                    chips.getOrNull(1),
                    R.id.notif_chip_2,
                    R.id.notif_chip_2_label,
                    R.id.notif_chip_2_value,
                    textSizePreference,
                    systemFontScale
                )
                bindChip(
                    this,
                    chips.getOrNull(2),
                    R.id.notif_chip_3,
                    R.id.notif_chip_3_label,
                    R.id.notif_chip_3_value,
                    textSizePreference,
                    systemFontScale
                )
            }
        }

        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_kambio)
            .setColor(NOTIFICATION_ACCENT_COLOR)
            .setContentTitle(fallbackTitle)
            .setContentText(fallbackText)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setCustomHeadsUpContentView(collapsedViews)
            .addAction(0, "Calcular", openCalcPending)
            .addAction(0, "Gráfico", openChartPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(category)
            .setAutoCancel(true)
            .setContentIntent(openChartPending)
            .build()
    }

    private fun bindChip(
        views: RemoteViews,
        chip: NotificationTickerChip?,
        containerId: Int,
        labelId: Int,
        valueId: Int,
        textSizePreference: TextSizePreference,
        systemFontScale: Float
    ) {
        if (chip == null) {
            views.setViewVisibility(containerId, View.GONE)
        } else {
            val labelSp = WidgetSyncCoordinator.scaledWidgetSp(
                baseSp = 10f,
                preference = textSizePreference,
                minSp = 8.5f,
                maxSlotHeightDp = 14f,
                systemFontScale = systemFontScale
            )
            val valueSp = WidgetSyncCoordinator.scaledWidgetSp(
                baseSp = 12f,
                preference = textSizePreference,
                text = chip.value,
                shrinkThresholdChars = 9,
                minSp = 9f,
                maxSlotHeightDp = 17f,
                systemFontScale = systemFontScale
            )
            views.setViewVisibility(containerId, View.VISIBLE)
            views.setTextViewText(labelId, chip.label)
            views.setTextViewTextSize(labelId, TypedValue.COMPLEX_UNIT_SP, labelSp)
            views.setTextViewText(valueId, chip.value)
            views.setTextViewTextSize(valueId, TypedValue.COMPLEX_UNIT_SP, valueSp)
        }
    }

    private fun buildSnapshotChips(rates: ExchangeRates, style: NumberFormatStyle): List<NotificationTickerChip> {
        return buildList {
            if (rates.usdToVes > BigDecimal.ZERO) {
                add(NotificationTickerChip("BCV", MoneyFormatter.formatNumber(rates.usdToVes, style, 2)))
            }
            if (rates.usdtToVes > BigDecimal.ZERO) {
                add(NotificationTickerChip("USDT", MoneyFormatter.formatNumber(rates.usdtToVes, style, 2)))
            }
            if (rates.eurToVes > BigDecimal.ZERO) {
                add(NotificationTickerChip("EUR", MoneyFormatter.formatNumber(rates.eurToVes, style, 2)))
            }
        }
    }

    private fun shortDisplayLabel(asset: MarketRateAsset): String = when (asset) {
        MarketRateAsset.BCV -> "Dólar BCV"
        MarketRateAsset.USDT -> "Tether USDT"
        MarketRateAsset.EUR -> "Euro BCV"
        MarketRateAsset.BTC -> "Bitcoin"
    }

    private fun formatAssetPrice(asset: MarketRateAsset, value: BigDecimal, style: NumberFormatStyle): String {
        return if (asset == MarketRateAsset.BTC) {
            "$${MoneyFormatter.formatNumber(value, style, 0)}"
        } else {
            "${MoneyFormatter.formatNumber(value, style, 2)} Bs"
        }
    }

    private fun formatCompactValue(asset: MarketRateAsset, value: BigDecimal, style: NumberFormatStyle): String {
        return if (asset == MarketRateAsset.BTC) {
            "$${MoneyFormatter.formatNumber(value, style, 0)}"
        } else {
            MoneyFormatter.formatNumber(value, style, 2)
        }
    }

    private fun formatSignedDiff(change: CurrencyPriceChange, style: NumberFormatStyle): String {
        val sign = if (change.isUp) "+" else "-"
        return if (change.asset == MarketRateAsset.BTC) {
            "$sign$${MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 0)}"
        } else {
            "$sign${MoneyFormatter.formatNumber(change.deltaValue.abs(), style, 2)} Bs"
        }
    }

    fun buildSummaryLine(change: CurrencyPriceChange, style: NumberFormatStyle): String {
        val arrow = if (change.isUp) "▲" else "▼"
        val sign = if (change.isUp) "+" else ""
        val currentStr = formatAssetPrice(change.asset, change.currentValue, style)
        if (change.deltaPercent.compareTo(BigDecimal.ZERO) == 0 && change.deltaValue.compareTo(BigDecimal.ZERO) == 0) {
            return "${change.asset.shortTitle} $currentStr"
        }
        val pctStr = "$sign${MoneyFormatter.formatNumber(change.deltaPercent, style, 1)}%"
        return "${change.asset.shortTitle} $currentStr $arrow $pctStr"
    }
}
