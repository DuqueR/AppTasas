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
import com.example.domain.MoneyFormatter
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.math.BigDecimal

/**
 * Editorial Kambio "Monitor de Tasas" home-screen widget with true 2D responsive sizing:
 * - Compact (< 205dp wide): BCV + USDT stacked cards + optional spread badge
 * - Wide 1-row strip (width >= 205dp, height < 110dp): 1x4 horizontal currency strip (BCV|USDT|EUR|BTC)
 * - Standard & Expanded (>= 205dp x 110dp): symmetrical 2x2 grid where card values, labels, brand,
 *   and spread badge scale proportionally to both width and height with zero vertical clipping.
 */
class RatesBoardWidgetProvider : AppWidgetProvider() {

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
                Log.w(TAG, "Rates board widget update failed", t)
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
            ACTION_REFRESH_BOARD -> {
                val manager = AppWidgetManager.getInstance(context)
                val activeIds = manager.getAppWidgetIds(
                    ComponentName(context, RatesBoardWidgetProvider::class.java)
                )
                val requestedWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (activeIds.isEmpty() || requestedWidgetId !in activeIds) {
                    return
                }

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
            ACTION_WIDGET_PINNED -> {
                WidgetSyncCoordinator.syncPeriodicSchedule(context)
                val pendingResult = goAsync()
                launchWidgetWork(pendingResult) {
                    WidgetSyncCoordinator.updateAllWidgetsDirectly(context)
                }
            }
        }
    }

    companion object {
        private const val TAG = "RatesBoardWidget"
        private const val GO_ASYNC_TIMEOUT_MS = 8_500L
        private const val NETWORK_REFRESH_TIMEOUT_MS = 6_500L
        private const val MIN_REFRESH_ANIMATION_MS = 750L
        private const val DEFAULT_WIDTH_DP = 280
        private const val DEFAULT_HEIGHT_DP = 136
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        const val ACTION_REFRESH_BOARD = "com.example.widget.ACTION_REFRESH_BOARD"
        const val ACTION_WIDGET_PINNED = "com.example.widget.ACTION_BOARD_PINNED"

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
                WidgetSyncCoordinator.WidgetSizeSpec(widthDp = 152, heightDp = 122)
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
            val style = prefs.numberFormatStyle
            val decimals = prefs.decimalPlaces
            val hasReal = rates.hasRealRates

            val bcvNumber = if (hasReal && rates.usdToVes > BigDecimal.ZERO) {
                MoneyFormatter.formatNumber(rates.usdToVes, style, decimals)
            } else null
            val usdtNumber = if (hasReal && rates.usdtToVes > BigDecimal.ZERO) {
                MoneyFormatter.formatNumber(rates.usdtToVes, style, decimals)
            } else null
            val eurNumber = if (hasReal && rates.eurToVes > BigDecimal.ZERO) {
                MoneyFormatter.formatNumber(rates.eurToVes, style, decimals)
            } else null

            val bcvText = bcvNumber?.let { "$it Bs" } ?: "—"
            val usdtText = usdtNumber?.let { "$it Bs" } ?: "—"
            val eurText = eurNumber?.let { "$it Bs" } ?: "—"
            val btcText = if (hasReal && rates.btcToUsd > BigDecimal.ZERO) {
                "$${MoneyFormatter.formatNumber(rates.btcToUsd, style, 0)}"
            } else {
                "—"
            }

            val spreadText = if (hasReal) {
                WidgetSyncCoordinator.formatSpreadBadge(rates.usdToVes, rates.usdtToVes, style)
            } else {
                null
            }
            val freshnessText = if (isRefreshing) {
                "Actualizando…"
            } else {
                WidgetSyncCoordinator.formatWidgetFreshness(
                    updatedAtEpochMillis = rates.updatedAtEpochMillis,
                    isOfflineFallback = rates.isOfflineFallback
                )
            }

            val dark = WidgetSyncCoordinator.resolveDarkTheme(context, prefs.widgetThemeMode)
            val bgRes = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            val cardRes = if (dark) R.drawable.widget_card_dark else R.drawable.widget_card_light
            val secondaryRes = if (dark) R.drawable.widget_btn_secondary_dark else R.drawable.widget_btn_secondary_light
            val spreadBgRes = if (dark) R.drawable.widget_pill_spread_dark else R.drawable.widget_pill_spread_light
            val dotRes = when {
                isRefreshing -> R.drawable.widget_dot_syncing
                !hasReal || rates.isOfflineFallback -> R.drawable.widget_dot_offline
                else -> R.drawable.widget_dot_live
            }

            val primaryColor = if (dark) Color.parseColor("#F5F7F8") else Color.parseColor("#173B47")
            val mutedColor = if (dark) Color.parseColor("#9AB0B9") else Color.parseColor("#617882")
            val usdtAccent = if (dark) Color.parseColor("#4ADE80") else Color.parseColor("#168052")
            val spreadTextColor = if (dark) Color.parseColor("#F8B663") else Color.parseColor("#B86B1A")
            val freshnessColor = if (isRefreshing) spreadTextColor else mutedColor

            val refreshPending = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                PendingIntent.getBroadcast(
                    context,
                    appWidgetId + 1100,
                    Intent(context, RatesBoardWidgetProvider::class.java).apply {
                        action = ACTION_REFRESH_BOARD
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                null
            }

            val openBcvPending = createMarketPendingIntent(context, MarketRateAsset.BCV, appWidgetId + 1200)
            val openUsdtPending = createMarketPendingIntent(context, MarketRateAsset.USDT, appWidgetId + 1300)
            val openEurPending = createMarketPendingIntent(context, MarketRateAsset.EUR, appWidgetId + 1400)
            val openBtcPending = createMarketPendingIntent(context, MarketRateAsset.BTC, appWidgetId + 1500)

            val textPref = prefs.textSizePreference
            val systemFontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.65f)
            val mode = WidgetSyncCoordinator.classifyRatesBoardMode(size)

            return when (mode) {
                WidgetSyncCoordinator.WidgetLayoutMode.COMPACT -> {
                    val showHeader = size.heightDp >= 96
                    val showSpread = spreadText != null && size.heightDp >= 122
                    val headerOverhead = if (showHeader) 29f else 0f
                    val spreadOverhead = if (showSpread) 22f else 0f
                    // 14dp root vert pad + headerOverhead + 4dp gap between rows + spreadOverhead; 4dp card vert pad
                    val rowTextH = ((size.heightDp - 14f - headerOverhead - 4f - spreadOverhead) / 2f - 4f).coerceAtLeast(13f)
                    val valueSlotW = (size.widthDp - 20f - 16f - 44f).coerceAtLeast(52f)
                    val compactBcv = if (size.widthDp < 145) (bcvNumber ?: "—") else bcvText
                    val compactUsdt = if (size.widthDp < 145) (usdtNumber ?: "—") else usdtText

                    val smallBrandSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 11.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 152f,
                        refHeightDp = 122f,
                        maxSlotHeightDp = 18f,
                        minSp = 9.5f,
                        maxSp = 16f,
                        systemFontScale = systemFontScale
                    )
                    val smallLabelSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 9.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 152f,
                        refHeightDp = 122f,
                        maxSlotHeightDp = minOf(16f, rowTextH * 0.86f),
                        minSp = 8.2f,
                        maxSp = 13.5f,
                        systemFontScale = systemFontScale
                    )
                    val bcvSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 12.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 152f,
                        refHeightDp = 122f,
                        text = compactBcv,
                        maxSlotWidthDp = valueSlotW,
                        maxSlotHeightDp = rowTextH * 0.90f,
                        minSp = 9.5f,
                        maxSp = 20f,
                        charWidthEm = 0.61f,
                        systemFontScale = systemFontScale
                    )
                    val usdtSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 12.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 152f,
                        refHeightDp = 122f,
                        text = compactUsdt,
                        maxSlotWidthDp = valueSlotW,
                        maxSlotHeightDp = rowTextH * 0.90f,
                        minSp = 9.5f,
                        maxSp = 20f,
                        charWidthEm = 0.61f,
                        systemFontScale = systemFontScale
                    )
                    val uniformCompactValueSp = minOf(bcvSp, usdtSp)

                    RemoteViews(context.packageName, R.layout.widget_rates_board_small).apply {
                        setInt(R.id.widget_board_root_small, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_board_small_bcv_row, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_small_usdt_row, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_small_refresh, "setBackgroundResource", secondaryRes)
                        setInt(R.id.widget_board_small_spread, "setBackgroundResource", spreadBgRes)
                        setImageViewResource(R.id.widget_board_small_dot, dotRes)
                        setViewVisibility(
                            R.id.widget_board_small_header,
                            if (showHeader) View.VISIBLE else View.GONE
                        )

                        setTextColor(R.id.widget_board_small_brand_kam, primaryColor)
                        setTextColor(R.id.widget_board_small_freshness, freshnessColor)
                        setTextColor(R.id.widget_board_small_bcv_label, mutedColor)
                        setTextColor(R.id.widget_board_small_bcv_value, primaryColor)
                        setTextColor(R.id.widget_board_small_usdt_label, usdtAccent)
                        setTextColor(R.id.widget_board_small_usdt_value, primaryColor)
                        setTextColor(R.id.widget_board_small_spread, spreadTextColor)

                        setTextViewTextSize(R.id.widget_board_small_brand_kam, TypedValue.COMPLEX_UNIT_SP, smallBrandSp)
                        setTextViewTextSize(R.id.widget_board_small_brand_bio, TypedValue.COMPLEX_UNIT_SP, smallBrandSp)
                        setTextViewTextSize(R.id.widget_board_small_freshness, TypedValue.COMPLEX_UNIT_SP, smallLabelSp)
                        setTextViewTextSize(R.id.widget_board_small_bcv_label, TypedValue.COMPLEX_UNIT_SP, smallLabelSp)
                        setTextViewTextSize(R.id.widget_board_small_usdt_label, TypedValue.COMPLEX_UNIT_SP, smallLabelSp)
                        setTextViewTextSize(R.id.widget_board_small_spread, TypedValue.COMPLEX_UNIT_SP, smallLabelSp)
                        setTextViewTextSize(R.id.widget_board_small_bcv_value, TypedValue.COMPLEX_UNIT_SP, uniformCompactValueSp)
                        setTextViewTextSize(R.id.widget_board_small_usdt_value, TypedValue.COMPLEX_UNIT_SP, uniformCompactValueSp)

                        setViewVisibility(
                            R.id.widget_board_small_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_board_small_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        setTextViewText(R.id.widget_board_small_freshness, freshnessText)
                        setTextViewText(R.id.widget_board_small_bcv_value, compactBcv)
                        setTextViewText(R.id.widget_board_small_usdt_value, compactUsdt)
                        if (showSpread) {
                            setViewVisibility(R.id.widget_board_small_spread, View.VISIBLE)
                            setTextViewText(R.id.widget_board_small_spread, spreadText)
                        } else {
                            setViewVisibility(R.id.widget_board_small_spread, View.GONE)
                        }

                        setOnClickPendingIntent(R.id.widget_board_root_small, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_small_bcv_row, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_small_usdt_row, openUsdtPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_board_small_refresh, refreshPending)
                        }
                    }
                }

                WidgetSyncCoordinator.WidgetLayoutMode.WIDE_STRIP -> {
                    val showBtcTile = size.widthDp >= 285
                    val tileCount = if (showBtcTile) 4 else 3
                    val tileWidthDp = ((size.widthDp - 16f - 26f - (tileCount * 4f)) / tileCount)
                    val tileTextW = (tileWidthDp - 14f).coerceAtLeast(42f)
                    val tileTextH = (size.heightDp - 12f - 8f).coerceAtLeast(22f)

                    val includeBsSuffix = tileWidthDp >= 96f
                    val stripBcv = if (includeBsSuffix) bcvText else (bcvNumber ?: "—")
                    val stripUsdt = if (includeBsSuffix) usdtText else (usdtNumber ?: "—")
                    val stripEur = if (includeBsSuffix) eurText else (eurNumber ?: "—")

                    val stripLabelSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 9.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 320f,
                        refHeightDp = 74f,
                        maxSlotHeightDp = ((tileTextH - 2f) * 0.32f).coerceAtLeast(8.5f),
                        minSp = 8f,
                        maxSp = 15f,
                        systemFontScale = systemFontScale
                    )
                    val valMaxH = ((tileTextH - 2f) * 0.64f).coerceAtLeast(11f)
                    val stripValues = buildList {
                        add(stripBcv)
                        add(stripUsdt)
                        add(stripEur)
                        if (showBtcTile) add(btcText)
                    }
                    val stripValueSp = stripValues.minOf { txt ->
                        WidgetSyncCoordinator.fitWidgetTextSp(
                            baseSp = 13.5f,
                            preference = textPref,
                            widgetWidthDp = size.widthDp,
                            widgetHeightDp = size.heightDp,
                            refWidthDp = 320f,
                            refHeightDp = 74f,
                            text = txt,
                            maxSlotWidthDp = tileTextW,
                            maxSlotHeightDp = valMaxH,
                            minSp = 9.5f,
                            maxSp = 24f,
                            charWidthEm = 0.61f,
                            systemFontScale = systemFontScale
                        )
                    }

                    RemoteViews(context.packageName, R.layout.widget_rates_board_strip).apply {
                        setInt(R.id.widget_board_root_strip, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_board_strip_card_bcv, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_strip_card_usdt, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_strip_card_eur, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_strip_card_btc, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_strip_refresh, "setBackgroundResource", secondaryRes)

                        setTextColor(R.id.widget_board_strip_bcv_label, mutedColor)
                        setTextColor(R.id.widget_board_strip_bcv_value, primaryColor)
                        setTextColor(R.id.widget_board_strip_usdt_label, usdtAccent)
                        setTextColor(R.id.widget_board_strip_usdt_value, primaryColor)
                        setTextColor(R.id.widget_board_strip_eur_label, mutedColor)
                        setTextColor(R.id.widget_board_strip_eur_value, primaryColor)
                        setTextColor(R.id.widget_board_strip_btc_label, spreadTextColor)
                        setTextColor(R.id.widget_board_strip_btc_value, primaryColor)

                        setTextViewTextSize(R.id.widget_board_strip_bcv_label, TypedValue.COMPLEX_UNIT_SP, stripLabelSp)
                        setTextViewTextSize(R.id.widget_board_strip_usdt_label, TypedValue.COMPLEX_UNIT_SP, stripLabelSp)
                        setTextViewTextSize(R.id.widget_board_strip_eur_label, TypedValue.COMPLEX_UNIT_SP, stripLabelSp)
                        setTextViewTextSize(R.id.widget_board_strip_btc_label, TypedValue.COMPLEX_UNIT_SP, stripLabelSp)

                        setTextViewTextSize(R.id.widget_board_strip_bcv_value, TypedValue.COMPLEX_UNIT_SP, stripValueSp)
                        setTextViewTextSize(R.id.widget_board_strip_usdt_value, TypedValue.COMPLEX_UNIT_SP, stripValueSp)
                        setTextViewTextSize(R.id.widget_board_strip_eur_value, TypedValue.COMPLEX_UNIT_SP, stripValueSp)
                        setTextViewTextSize(R.id.widget_board_strip_btc_value, TypedValue.COMPLEX_UNIT_SP, stripValueSp)

                        setTextViewText(R.id.widget_board_strip_bcv_value, stripBcv)
                        setTextViewText(R.id.widget_board_strip_usdt_value, stripUsdt)
                        setTextViewText(R.id.widget_board_strip_eur_value, stripEur)
                        setTextViewText(R.id.widget_board_strip_btc_value, btcText)
                        setViewVisibility(
                            R.id.widget_board_strip_card_btc,
                            if (showBtcTile) View.VISIBLE else View.GONE
                        )

                        setViewVisibility(
                            R.id.widget_board_strip_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_board_strip_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        setOnClickPendingIntent(R.id.widget_board_root_strip, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_strip_card_bcv, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_strip_card_usdt, openUsdtPending)
                        setOnClickPendingIntent(R.id.widget_board_strip_card_eur, openEurPending)
                        setOnClickPendingIntent(R.id.widget_board_strip_card_btc, openBtcPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_board_strip_refresh, refreshPending)
                        }
                    }
                }

                WidgetSyncCoordinator.WidgetLayoutMode.STANDARD -> {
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
                        baseSp = 10.5f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = 22f,
                        minSp = 9f,
                        maxSp = 17f,
                        systemFontScale = systemFontScale
                    )
                    val spreadSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 10f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = 18f,
                        minSp = 8.5f,
                        maxSp = 15f,
                        systemFontScale = systemFontScale
                    )

                    val estHeaderH = maxOf(26f, brandSp * systemFontScale * 1.28f)
                    // 12dp root vert pad + 5dp row1 margin + 4dp row2 margin = 21dp; 6dp card inner vert pad
                    val cardTextH = ((size.heightDp - 21f - estHeaderH) / 2f - 6f).coerceAtLeast(18f)
                    val cardTextW = ((size.widthDp - 20f - 6f) / 2f - 18f).coerceAtLeast(68f)

                    val labelSp = WidgetSyncCoordinator.fitWidgetTextSp(
                        baseSp = 10f,
                        preference = textPref,
                        widgetWidthDp = size.widthDp,
                        widgetHeightDp = size.heightDp,
                        refWidthDp = 280f,
                        refHeightDp = 136f,
                        maxSlotHeightDp = ((cardTextH - 2f) * 0.32f).coerceAtLeast(8.5f),
                        minSp = 8.5f,
                        maxSp = 17f,
                        systemFontScale = systemFontScale
                    )
                    val valMaxH = ((cardTextH - 2f) * 0.64f).coerceAtLeast(11f)
                    val uniformValueSp = listOf(bcvText, usdtText, eurText, btcText).minOf { txt ->
                        WidgetSyncCoordinator.fitWidgetTextSp(
                            baseSp = 15.5f,
                            preference = textPref,
                            widgetWidthDp = size.widthDp,
                            widgetHeightDp = size.heightDp,
                            refWidthDp = 280f,
                            refHeightDp = 136f,
                            text = txt,
                            maxSlotWidthDp = cardTextW,
                            maxSlotHeightDp = valMaxH,
                            minSp = 10f,
                            maxSp = 30f,
                            charWidthEm = 0.61f,
                            systemFontScale = systemFontScale
                        )
                    }
                    val showSpreadPill = spreadText != null && size.widthDp >= 235

                    RemoteViews(context.packageName, R.layout.widget_rates_board_medium).apply {
                        setInt(R.id.widget_board_root_medium, "setBackgroundResource", bgRes)
                        setInt(R.id.widget_board_card_bcv, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_card_usdt, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_card_eur, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_card_btc, "setBackgroundResource", cardRes)
                        setInt(R.id.widget_board_refresh, "setBackgroundResource", secondaryRes)
                        setInt(R.id.widget_board_spread_pill, "setBackgroundResource", spreadBgRes)
                        setImageViewResource(R.id.widget_board_status_dot, dotRes)

                        setTextColor(R.id.widget_board_brand_kam, primaryColor)
                        setTextColor(R.id.widget_board_freshness, freshnessColor)
                        setTextColor(R.id.widget_board_spread_pill, spreadTextColor)
                        setTextColor(R.id.widget_board_bcv_label, mutedColor)
                        setTextColor(R.id.widget_board_bcv_value, primaryColor)
                        setTextColor(R.id.widget_board_usdt_label, usdtAccent)
                        setTextColor(R.id.widget_board_usdt_value, primaryColor)
                        setTextColor(R.id.widget_board_eur_label, mutedColor)
                        setTextColor(R.id.widget_board_eur_value, primaryColor)
                        setTextColor(R.id.widget_board_btc_label, spreadTextColor)
                        setTextColor(R.id.widget_board_btc_value, primaryColor)

                        setTextViewTextSize(R.id.widget_board_brand_kam, TypedValue.COMPLEX_UNIT_SP, brandSp)
                        setTextViewTextSize(R.id.widget_board_brand_bio, TypedValue.COMPLEX_UNIT_SP, brandSp)
                        setTextViewTextSize(R.id.widget_board_freshness, TypedValue.COMPLEX_UNIT_SP, freshnessSp)
                        setTextViewTextSize(R.id.widget_board_spread_pill, TypedValue.COMPLEX_UNIT_SP, spreadSp)
                        setTextViewTextSize(R.id.widget_board_bcv_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
                        setTextViewTextSize(R.id.widget_board_usdt_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
                        setTextViewTextSize(R.id.widget_board_eur_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
                        setTextViewTextSize(R.id.widget_board_btc_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
                        setTextViewTextSize(R.id.widget_board_bcv_value, TypedValue.COMPLEX_UNIT_SP, uniformValueSp)
                        setTextViewTextSize(R.id.widget_board_usdt_value, TypedValue.COMPLEX_UNIT_SP, uniformValueSp)
                        setTextViewTextSize(R.id.widget_board_eur_value, TypedValue.COMPLEX_UNIT_SP, uniformValueSp)
                        setTextViewTextSize(R.id.widget_board_btc_value, TypedValue.COMPLEX_UNIT_SP, uniformValueSp)

                        setViewVisibility(
                            R.id.widget_board_refresh_icon,
                            if (isRefreshing) View.GONE else View.VISIBLE
                        )
                        setViewVisibility(
                            R.id.widget_board_refresh_progress,
                            if (isRefreshing) View.VISIBLE else View.GONE
                        )

                        setTextViewText(R.id.widget_board_freshness, freshnessText)
                        setTextViewText(R.id.widget_board_bcv_value, bcvText)
                        setTextViewText(R.id.widget_board_usdt_value, usdtText)
                        setTextViewText(R.id.widget_board_eur_value, eurText)
                        setTextViewText(R.id.widget_board_btc_value, btcText)

                        if (showSpreadPill) {
                            setViewVisibility(R.id.widget_board_spread_pill, View.VISIBLE)
                            setTextViewText(R.id.widget_board_spread_pill, spreadText)
                        } else {
                            setViewVisibility(R.id.widget_board_spread_pill, View.GONE)
                        }

                        setOnClickPendingIntent(R.id.widget_board_root_medium, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_card_bcv, openBcvPending)
                        setOnClickPendingIntent(R.id.widget_board_card_usdt, openUsdtPending)
                        setOnClickPendingIntent(R.id.widget_board_card_eur, openEurPending)
                        setOnClickPendingIntent(R.id.widget_board_card_btc, openBtcPending)
                        if (refreshPending != null) {
                            setOnClickPendingIntent(R.id.widget_board_refresh, refreshPending)
                        }
                    }
                }
            }
        }

        private fun createMarketPendingIntent(
            context: Context,
            asset: MarketRateAsset,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }.apply {
                putExtra(MainActivity.EXTRA_OPEN_MARKET_ASSET, asset.id)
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
