package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.KambioApp
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.math.BigDecimal

/**
 * Editorial Kambio "Conversor Rápido" home-screen widget with true 2D responsive sizing:
 * - Compact (< 205dp wide): crisp vertical conversion card
 * - Wide 1-row strip (width >= 205dp, height < 108dp): dedicated horizontal pill + chips + refresh
 * - Standard & Expanded (>= 205dp x 108dp): Deep Petrol hero card + interactive 1·10·20·50 chips
 *   where typography scales proportionally to both width and height without ever clipping vertically.
 */
class QuickRateWidgetProvider : AppWidgetProvider() {

    private fun launchWidgetWork(
        pendingResult: PendingResult,
        block: suspend () -> Unit
    ) {
        widgetScope.launch {
            try {
                withTimeoutOrNull(GO_ASYNC_TIMEOUT_MS) {
                    block()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Widget update failed", t)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetSyncCoordinator.syncPeriodicSchedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetSyncCoordinator.syncPeriodicSchedule(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetSyncCoordinator.syncPeriodicSchedule(context)
        val pendingResult = goAsync()
        launchWidgetWork(pendingResult) {
            appWidgetIds.forEach { widgetId ->
                runCatching { updateSingleWidget(context, appWidgetManager, widgetId) }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        launchWidgetWork(pendingResult) {
            updateSingleWidget(
                context = context,
                manager = appWidgetManager,
                appWidgetId = appWidgetId,
                optionsOverride = newOptions
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_RATE -> {
                if (!isAuthorizedWidgetRequest(context, intent)) return
                val manager = AppWidgetManager.getInstance(context)
                val requestedWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                val pendingResult = goAsync()
                launchWidgetWork(pendingResult) {
                    val startedAt = SystemClock.elapsedRealtime()
                    runCatching {
                        updateSingleWidget(
                            context = context,
                            manager = manager,
                            appWidgetId = requestedWidgetId,
                            isRefreshing = true
                        )
                    }
                    val app = context.applicationContext as? KambioApp
                    withTimeoutOrNull(NETWORK_REFRESH_TIMEOUT_MS) {
                        runCatching {
                            app?.container?.ratesRepository?.refreshRates(
                                force = true,
                                triggerAlertEvaluation = true
                            )
                        }
                    }
                    val remaining = MIN_REFRESH_ANIMATION_MS - (SystemClock.elapsedRealtime() - startedAt)
                    if (remaining > 0L) {
                        delay(remaining)
                    }
                    WidgetSyncCoordinator.updateAllWidgetsDirectly(context)
                }
            }
            ACTION_SELECT_AMOUNT -> {
                if (!isAuthorizedWidgetRequest(context, intent)) return
                val rawAmount = intent.getStringExtra(EXTRA_SELECTED_AMOUNT)
                val parsed = rawAmount?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: return
                if (QUICK_CHIP_AMOUNTS.none { it.compareTo(parsed) == 0 }) return

                val pendingResult = goAsync()
                launchWidgetWork(pendingResult) {
                    val app = context.applicationContext as? KambioApp
                    app?.container?.preferencesRepository?.setWidgetAmount(parsed)
                    WidgetSyncCoordinator.updateAllWidgetsDirectly(context)
                }
            }
            ACTION_WIDGET_PINNED -> {
                WidgetSyncCoordinator.syncPeriodicSchedule(context)
                val pendingResult = goAsync()
                launchWidgetWork(pendingResult) {
                    WidgetSyncCoordinator.updateAllWidgetsDirectly(context)
                }
            }
        }
    }

    private fun isAuthorizedWidgetRequest(context: Context, intent: Intent): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        val activeIds = manager.getAppWidgetIds(
            ComponentName(context, QuickRateWidgetProvider::class.java)
        )
        val requestedWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        return activeIds.isNotEmpty() && requestedWidgetId in activeIds
    }

    companion object {
        private const val TAG = "QuickRateWidget"
        private const val GO_ASYNC_TIMEOUT_MS = 8_500L
        private const val NETWORK_REFRESH_TIMEOUT_MS = 6_500L
        private const val MIN_REFRESH_ANIMATION_MS = 750L
        private const val DEFAULT_WIDTH_DP = 280
        private const val DEFAULT_HEIGHT_DP = 136
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        const val ACTION_REFRESH_RATE = "com.example.widget.ACTION_REFRESH_RATE"
        const val ACTION_SELECT_AMOUNT = "com.example.widget.ACTION_SELECT_AMOUNT"
        const val ACTION_WIDGET_PINNED = "com.example.widget.ACTION_QUICK_PINNED"
        const val EXTRA_SELECTED_AMOUNT = "extra_selected_amount"

        val QUICK_CHIP_AMOUNTS: List<BigDecimal> = listOf(
            BigDecimal.ONE,
            BigDecimal("10"),
            BigDecimal("20"),
            BigDecimal("50")
        )

        fun requestWidgetUpdate(context: Context) {
            WidgetSyncCoordinator.requestAllWidgetsUpdate(context)
        }

        suspend fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            isRefreshing: Boolean = false,
            optionsOverride: Bundle? = null
        ) {
            val app = context.applicationContext as? KambioApp ?: return
            val container = app.container
            val prefs = container.preferencesRepository.getSnapshot()
            val rates = container.ratesRepository.getActiveRatesOnce()

            val options = optionsOverride ?: manager.getAppWidgetOptions(appWidgetId)
            val views = WidgetSyncCoordinator.buildResponsiveRemoteViews(
                context = context,
                options = options,
                defaultWidthDp = DEFAULT_WIDTH_DP,
                defaultHeightDp = DEFAULT_HEIGHT_DP
            ) { size ->
                buildRemoteViewsForSize(
                    context = context,
                    prefs = prefs,
                    rates = rates,
                    size = size,
                    appWidgetId = appWidgetId,
                    isRefreshing = isRefreshing
                )
            }
            manager.updateAppWidget(appWidgetId, views)
        }

        fun buildRemoteViews(
            context: Context,
            prefs: UserPreferences,
            rates: ExchangeRates,
            isSmall: Boolean,
            appWidgetId: Int,
            isRefreshing: Boolean = false
        ): RemoteViews {
            val size = if (isSmall) {
                WidgetSyncCoordinator.WidgetSizeSpec(widthDp = 148, heightDp = 112)
            } else {
                WidgetSyncCoordinator.WidgetSizeSpec(widthDp = DEFAULT_WIDTH_DP, heightDp = DEFAULT_HEIGHT_DP)
            }
            return buildRemoteViewsForSize(
                context = context,
                prefs = prefs,
                rates = rates,
                size = size,
                appWidgetId = appWidgetId,
                isRefreshing = isRefreshing
            )
        }

        fun buildRemoteViewsForSize(
            context: Context,
            prefs: UserPreferences,
            rates: ExchangeRates,
            size: WidgetSyncCoordinator.WidgetSizeSpec,
            appWidgetId: Int,
            isRefreshing: Boolean = false
        ): RemoteViews {
            val fromCurrency = prefs.widgetCurrency
            val toCurrency = if (fromCurrency == Currency.VES) Currency.USD else Currency.VES
            val amount = prefs.widgetAmount
            val converted = CurrencyConverter.convertAmountOrZero(amount, fromCurrency, toCurrency, rates)
            val unitRate = CurrencyConverter.unitRate(fromCurrency, toCurrency, rates)

            val style = prefs.numberFormatStyle
            val decimals = prefs.decimalPlaces
            val formattedAmount = MoneyFormatter.formatNumber(amount, style, 2, stripTrailingZerosIfWhole = true)
            val formattedConverted = MoneyFormatter.formatNumber(
                converted,
                style,
                if (toCurrency == Currency.COP) 0 else decimals,
                stripTrailingZerosIfWhole = true
            )

            val rateLine = if (rates.hasRealRates) {
                MoneyFormatter.formatRatePair(fromCurrency, toCurrency, unitRate, style, decimals)
            } else {
                "Sin tasa guardada"
            }
            val conversionLine = if (rates.hasRealRates) {
                "$formattedAmount ${fromCurrency.shortLabel} → $formattedConverted ${toCurrency.shortLabel}"
            } else {
                "Toca para sincronizar"
            }
            val compactPairLabel = "$formattedAmount ${fromCurrency.shortLabel} → ${toCurrency.shortLabel}"
            val compactValue = if (rates.hasRealRates) {
                "$formattedConverted ${toCurrency.shortLabel}"
            } else {
                "—"
            }
            val freshnessText = if (isRefreshing) {
                "Actualizando…"
            } else {
                WidgetSyncCoordinator.formatWidgetFreshness(
                    updatedAtEpochMillis = rates.updatedAtEpochMillis,
                    isOfflineFallback = rates.isOfflineFallback
                )
            }
            val metaText = if (rates.isOfflineFallback) {
                "Sin conexión · ${rates.sourceName}"
            } else {
                rates.sourceName
            }

            val dark = WidgetSyncCoordinator.resolveDarkTheme(context, prefs.widgetThemeMode)
            val bgRes = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            val secondaryBtnRes = if (dark) R.drawable.widget_btn_secondary_dark else R.drawable.widget_btn_secondary_light
            val inactiveChipRes = if (dark) R.drawable.widget_chip_dark else R.drawable.widget_chip_light
            val dotRes = when {
                isRefreshing -> R.drawable.widget_dot_syncing
                !rates.hasRealRates || rates.isOfflineFallback -> R.drawable.widget_dot_offline
                else -> R.drawable.widget_dot_live
            }
            val primaryColor = if (dark) Color.parseColor("#F5F7F8") else Color.parseColor("#173B47")
            val mutedColor = if (dark) Color.parseColor("#9AB0B9") else Color.parseColor("#617882")
            val syncingColor = if (dark) Color.parseColor("#F8B663") else Color.parseColor("#B86B1A")
            val freshnessColor = if (isRefreshing) syncingColor else mutedColor
            val activeChipTextColor = Color.parseColor("#0E252E")
            val inactiveChipTextColor = if (dark) Color.parseColor("#D6E5EB") else Color.parseColor("#173B47")

            val refreshPending = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                PendingIntent.getBroadcast(
                    context,
                    appWidgetId + 100,
                    Intent(context, QuickRateWidgetProvider::class.java).apply {
                        action = ACTION_REFRESH_RATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                null
            }

            val openAppPending = createAppPendingIntent(context, appWidgetId + 200)
            val textPref = prefs.textSizePreference
            val systemFontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.65f)
            val mode = WidgetSyncCoordinator.classifyQuickRateMode(size)

            return when (mode) {
                WidgetSyncCoordinator.WidgetLayoutMode.COMPACT -> {
                    val showHeader = size.heightDp >= 92
                    val headerOverhead = if (showHeader) 29f else 0f
                    // 14dp root vert pad + headerOverhead + 8dp hero card vert pad
                    val heroTextH = (size.heightDp - 22f - headerOverhead).coerceAtLeast(18f)
                    val heroTextW = (size.widthDp - 38f).coerceAtLeast(64f)
                    val showPairLabel = heroTextH >= 24f

                    val smallBrandSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 11.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 150f,
                        refHeightDp = 110f,
                        maxSlotHeightDp = 18f,
                        minSp = 9.5f,
                        maxSp = 16f,
                        systemFontScale = systemFontScale
                    )
                    val smallMetaSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 9.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 150f,
                        refHeightDp = 110f,
                        maxSlotHeightDp = 16f,
                        minSp = 8.5f,
                        maxSp = 13f,
                        systemFontScale = systemFontScale
                    )
                    val pairSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 10f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 150f,
                        refHeightDp = 110f,
                        text = compactPairLabel,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = ((heroTextH - 2f) * 0.36f).coerceAtLeast(8f),
                        minSp = 8.5f,
                        maxSp = 15f,
                        charWidthEm = 0.56f,
                        systemFontScale = systemFontScale
                    )
                    val rateMaxH = if (showPairLabel) (heroTextH - 2f) * 0.58f else (heroTextH - 2f) * 0.90f
                    val rateSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 15.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 150f,
                        refHeightDp = 110f,
                        text = compactValue,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = rateMaxH.coerceAtLeast(10f),
                        minSp = 11f,
                        maxSp = 28f,
                        charWidthEm = 0.62f,
                        systemFontScale = systemFontScale
                    )

                    RemoteViews(context.packageName, R.layout.widget_quick_rate_small).apply {
                        setInt(R.id.widget_root_small, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_small_refresh, "setBackgroundResource", secondaryBtnRes)
                        setImageViewResource(R.id.widget_small_dot, dotRes)
                        setViewVisibility(
                            R.id.widget_small_header,
                            if (showHeader) View.VISIBLE else View.GONE
                        )

                        setTextColor(R.id.widget_small_title, primaryColor)
                        setTextColor(R.id.widget_small_meta, freshnessColor)
                        setTextViewText(R.id.widget_small_meta, freshnessText)
                        setTextViewText(R.id.widget_small_pair_label, compactPairLabel)
                        setTextViewText(R.id.widget_small_rate, compactValue)
                        setViewVisibility(
                            R.id.widget_small_pair_label,
                            if (showPairLabel) View.VISIBLE else View.GONE
                        )

                        setTextViewTextSize(R.id.widget_small_title, TypedValue.COMPLEX_UNIT_SP, smallBrandSp)
                        setTextViewTextSize(R.id.widget_small_title_bio, TypedValue.COMPLEX_UNIT_SP, smallBrandSp)
                        setTextViewTextSize(R.id.widget_small_meta, TypedValue.COMPLEX_UNIT_SP, smallMetaSp)
                        setTextViewTextSize(R.id.widget_small_pair_label, TypedValue.COMPLEX_UNIT_SP, pairSp)
                        setTextViewTextSize(R.id.widget_small_rate, TypedValue.COMPLEX_UNIT_SP, rateSp)

                        setViewVisibility(
                            R.id.widget_small_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_small_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        setOnClickPendingIntent(R.id.widget_root_small, openAppPending)
                        setOnClickPendingIntent(R.id.widget_small_hero_card, openAppPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_small_refresh, refreshPending)
                        }
                    }
                }

                WidgetSyncCoordinator.WidgetLayoutMode.WIDE_STRIP -> {
                    val showAllFourChips = size.widthDp >= 305
                    val chipsEstimatedW = if (showAllFourChips) 136f else 66f
                    val heroTextW = (size.widthDp - 20f - 28f - 12f - chipsEstimatedW - 20f).coerceAtLeast(80f)
                    val heroTextH = (size.heightDp - 12f - 8f).coerceAtLeast(22f)
                    val showMeta = heroTextH >= 25f
                    val stripMetaLine = if (isRefreshing) {
                        "Actualizando…"
                    } else {
                        "$metaText · $freshnessText"
                    }

                    val convMaxH = if (showMeta) (heroTextH - 2f) * 0.62f else heroTextH * 0.90f
                    val stripConvSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 15.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 310f,
                        refHeightDp = 74f,
                        text = conversionLine,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = convMaxH.coerceAtLeast(11f),
                        minSp = 11f,
                        maxSp = 24f,
                        charWidthEm = 0.60f,
                        systemFontScale = systemFontScale
                    )
                    val stripMetaSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 10f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 310f,
                        refHeightDp = 74f,
                        text = stripMetaLine,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = ((heroTextH - 2f) * 0.34f).coerceAtLeast(8.5f),
                        minSp = 8.5f,
                        maxSp = 14f,
                        charWidthEm = 0.52f,
                        systemFontScale = systemFontScale
                    )
                    val stripChipSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 11f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 310f,
                        refHeightDp = 74f,
                        maxSlotHeightDp = (size.heightDp - 26f).coerceAtLeast(14f),
                        minSp = 9.5f,
                        maxSp = 15f,
                        systemFontScale = systemFontScale
                    )

                    RemoteViews(context.packageName, R.layout.widget_quick_rate_strip).apply {
                        setInt(R.id.widget_root_strip, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_strip_refresh, "setBackgroundResource", secondaryBtnRes)
                        setTextViewText(R.id.widget_strip_conversion, conversionLine)
                        setTextViewText(R.id.widget_strip_meta, stripMetaLine)
                        setTextColor(
                            R.id.widget_strip_meta,
                            if (isRefreshing) Color.parseColor("#F8B663") else Color.parseColor("#BBD0D7")
                        )
                        setViewVisibility(R.id.widget_strip_meta, if (showMeta) View.VISIBLE else View.GONE)

                        setTextViewTextSize(R.id.widget_strip_conversion, TypedValue.COMPLEX_UNIT_SP, stripConvSp)
                        setTextViewTextSize(R.id.widget_strip_meta, TypedValue.COMPLEX_UNIT_SP, stripMetaSp)

                        setViewVisibility(
                            R.id.widget_strip_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_strip_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        val stripChips = listOf(
                            Triple(R.id.widget_strip_chip_1, BigDecimal.ONE, true),
                            Triple(R.id.widget_strip_chip_10, BigDecimal("10"), true),
                            Triple(R.id.widget_strip_chip_20, BigDecimal("20"), showAllFourChips),
                            Triple(R.id.widget_strip_chip_50, BigDecimal("50"), showAllFourChips)
                        )
                        stripChips.forEachIndexed { index, (chipViewId, chipAmount, visible) ->
                            setViewVisibility(chipViewId, if (visible) View.VISIBLE else View.GONE)
                            val isSelected = amount.compareTo(chipAmount) == 0
                            setInt(
                                chipViewId,
                                "setBackgroundResource",
                                if (isSelected) R.drawable.widget_btn_primary else inactiveChipRes
                            )
                            setTextColor(
                                chipViewId,
                                if (isSelected) activeChipTextColor else inactiveChipTextColor
                            )
                            setTextViewTextSize(chipViewId, TypedValue.COMPLEX_UNIT_SP, stripChipSp)
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                val chipIntent = Intent(context, QuickRateWidgetProvider::class.java).apply {
                                    action = ACTION_SELECT_AMOUNT
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    putExtra(EXTRA_SELECTED_AMOUNT, chipAmount.toPlainString())
                                }
                                val chipPending = PendingIntent.getBroadcast(
                                    context,
                                    appWidgetId * 10 + 300 + index,
                                    chipIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                setOnClickPendingIntent(chipViewId, chipPending)
                            }
                        }

                        setOnClickPendingIntent(R.id.widget_root_strip, openAppPending)
                        setOnClickPendingIntent(R.id.widget_strip_hero_card, openAppPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_strip_refresh, refreshPending)
                        }
                    }
                }

                WidgetSyncCoordinator.WidgetLayoutMode.STANDARD -> {
                    val rateMetaLine = "$rateLine · $metaText"
                    val brandSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 13.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = 24f,
                        minSp = 11.5f,
                        maxSp = 22f,
                        systemFontScale = systemFontScale
                    )
                    val freshnessSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 11f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = 22f,
                        minSp = 9.5f,
                        maxSp = 17f,
                        systemFontScale = systemFontScale
                    )
                    val chipSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 12f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = (size.heightDp * 0.16f).coerceIn(14f, 28f),
                        minSp = 10f,
                        maxSp = 19f,
                        systemFontScale = systemFontScale
                    )

                    val estHeaderH = maxOf(26f, brandSp * systemFontScale * 1.28f)
                    val estChipsH = maxOf(26f, chipSp * systemFontScale * 1.28f + 8f)
                    // 12dp root vertical padding + 5dp hero top margin + 5dp chips top margin + 8dp hero inner padding = 30dp
                    val heroTextH = (size.heightDp - 30f - estHeaderH - estChipsH).coerceAtLeast(18f)
                    val heroTextW = (size.widthDp - 48f).coerceAtLeast(110f)

                    val conversionSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 19f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        text = conversionLine,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = ((heroTextH - 2f) * 0.62f).coerceAtLeast(10f),
                        minSp = 12f,
                        maxSp = 36f,
                        charWidthEm = 0.60f,
                        systemFontScale = systemFontScale
                    )
                    val rateMetaSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 11f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        text = rateMetaLine,
                        maxSlotWidthDp = heroTextW,
                        maxSlotHeightDp = ((heroTextH - 2f) * 0.34f).coerceAtLeast(8f),
                        minSp = 8.5f,
                        maxSp = 19f,
                        charWidthEm = 0.52f,
                        systemFontScale = systemFontScale
                    )

                    RemoteViews(context.packageName, R.layout.widget_quick_rate_medium).apply {
                        setInt(R.id.widget_root_medium, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_medium_refresh, "setBackgroundResource", secondaryBtnRes)
                        setImageViewResource(R.id.widget_medium_dot, dotRes)

                        setTextColor(R.id.widget_medium_title, primaryColor)
                        setTextColor(R.id.widget_medium_freshness, freshnessColor)

                        setTextViewTextSize(R.id.widget_medium_title, TypedValue.COMPLEX_UNIT_SP, brandSp)
                        setTextViewTextSize(R.id.widget_medium_title_bio, TypedValue.COMPLEX_UNIT_SP, brandSp)
                        setTextViewTextSize(R.id.widget_medium_freshness, TypedValue.COMPLEX_UNIT_SP, freshnessSp)
                        setTextViewTextSize(R.id.widget_medium_conversion, TypedValue.COMPLEX_UNIT_SP, conversionSp)
                        setTextViewTextSize(R.id.widget_medium_rate_meta, TypedValue.COMPLEX_UNIT_SP, rateMetaSp)

                        setViewVisibility(
                            R.id.widget_medium_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_medium_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        setTextViewText(R.id.widget_medium_freshness, freshnessText)
                        setTextViewText(R.id.widget_medium_conversion, conversionLine)
                        setTextViewText(R.id.widget_medium_rate_meta, rateMetaLine)

                        val chips = listOf(
                            R.id.widget_chip_1 to BigDecimal.ONE,
                            R.id.widget_chip_10 to BigDecimal("10"),
                            R.id.widget_chip_20 to BigDecimal("20"),
                            R.id.widget_chip_50 to BigDecimal("50")
                        )
                        chips.forEachIndexed { index, (chipViewId, chipAmount) ->
                            val isSelected = amount.compareTo(chipAmount) == 0
                            setInt(
                                chipViewId,
                                "setBackgroundResource",
                                if (isSelected) R.drawable.widget_btn_primary else inactiveChipRes
                            )
                            setTextColor(
                                chipViewId,
                                if (isSelected) activeChipTextColor else inactiveChipTextColor
                            )
                            setTextViewTextSize(chipViewId, TypedValue.COMPLEX_UNIT_SP, chipSp)
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                val chipIntent = Intent(context, QuickRateWidgetProvider::class.java).apply {
                                    action = ACTION_SELECT_AMOUNT
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    putExtra(EXTRA_SELECTED_AMOUNT, chipAmount.toPlainString())
                                }
                                val chipPending = PendingIntent.getBroadcast(
                                    context,
                                    appWidgetId * 10 + 300 + index,
                                    chipIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                setOnClickPendingIntent(chipViewId, chipPending)
                            }
                        }

                        setOnClickPendingIntent(R.id.widget_root_medium, openAppPending)
                        setOnClickPendingIntent(R.id.widget_medium_hero_card, openAppPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_medium_refresh, refreshPending)
                        }
                    }
                }
            }
        }

        private fun createAppPendingIntent(
            context: Context,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
