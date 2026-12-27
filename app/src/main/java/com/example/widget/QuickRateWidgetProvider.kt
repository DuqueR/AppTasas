package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import com.example.CalculadoraVenezuelaApp
import com.example.MainActivity
import com.example.R
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QuickRateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { widgetId ->
                    updateSingleWidget(context, appWidgetManager, widgetId)
                }
            } finally {
                pendingResult.finish()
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
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateSingleWidget(context, appWidgetManager, appWidgetId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_RATE) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? CalculadoraVenezuelaApp
                    app?.container?.ratesRepository?.refreshRates()
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, QuickRateWidgetProvider::class.java)
                    )
                    ids.forEach { id -> updateSingleWidget(context, manager, id) }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_RATE = "com.example.widget.ACTION_REFRESH_RATE"

        fun requestWidgetUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, QuickRateWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val intent = Intent(context, QuickRateWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        suspend fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val app = context.applicationContext as? CalculadoraVenezuelaApp ?: return
            val container = app.container
            val prefs = container.preferencesRepository.getSnapshot()
            val rates = container.ratesRepository.getActiveRatesOnce()

            val options = manager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
            val isSmall = minWidthDp < 200

            val fromCurrency = prefs.widgetCurrency
            val toCurrency = if (fromCurrency == Currency.VES) Currency.USD else Currency.VES
            val amount = prefs.widgetAmount
            val converted = CurrencyConverter.convertAmountOrZero(amount, fromCurrency, toCurrency, rates)
            val unitRate = CurrencyConverter.unitRate(fromCurrency, toCurrency, rates)

            val style = prefs.numberFormatStyle
            val decimals = prefs.decimalPlaces
            val rateLine = if (rates.hasRealRates) {
                MoneyFormatter.formatRatePair(fromCurrency, toCurrency, unitRate, style, decimals)
            } else {
                "Sin tasa guardada"
            }
            val conversionLine = if (rates.hasRealRates) {
                "${MoneyFormatter.formatNumber(amount, style, 2, stripTrailingZerosIfWhole = true)} ${fromCurrency.shortLabel} → ${
                    MoneyFormatter.formatNumber(converted, style, if (toCurrency == Currency.COP) 0 else decimals, stripTrailingZerosIfWhole = true)
                } ${toCurrency.shortLabel}"
            } else {
                "Toca para sincronizar"
            }
            val metaText = if (rates.isOfflineFallback) {
                "Sin conexión · ${rates.sourceName}"
            } else {
                rates.sourceName
            }

            val dark = prefs.widgetDarkTheme
            val bgRes = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            val secondaryBtnRes = if (dark) R.drawable.widget_btn_secondary_dark else R.drawable.widget_btn_secondary_light
            val primaryColor = if (dark) Color.parseColor("#F4F6F8") else Color.parseColor("#0B1F33")
            val mutedColor = if (dark) Color.parseColor("#A7B8C8") else Color.parseColor("#54667A")

            val refreshIntent = Intent(context, QuickRateWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_RATE
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 100,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val openAppPending = createAppPendingIntent(context, null, appWidgetId + 200)
            val openScanPending = createAppPendingIntent(context, MainActivity.SHORTCUT_SCAN, appWidgetId + 300)
            val openChangePending = createAppPendingIntent(context, MainActivity.SHORTCUT_CHANGE, appWidgetId + 400)

            val views = if (isSmall) {
                RemoteViews(context.packageName, R.layout.widget_quick_rate_small).apply {
                    setInt(R.id.widget_root_small, "setBackgroundResource", bgRes)
                    setTextColor(R.id.widget_small_title, mutedColor)
                    setTextColor(R.id.widget_small_rate, primaryColor)
                    setTextColor(R.id.widget_small_meta, mutedColor)
                    setTextViewText(R.id.widget_small_rate, rateLine)
                    setTextViewText(R.id.widget_small_meta, metaText)
                    setOnClickPendingIntent(R.id.widget_root_small, openAppPending)
                    setOnClickPendingIntent(R.id.widget_small_refresh, refreshPending)
                }
            } else {
                RemoteViews(context.packageName, R.layout.widget_quick_rate_medium).apply {
                    setInt(R.id.widget_root_medium, "setBackgroundResource", bgRes)
                    setInt(R.id.widget_medium_refresh, "setBackgroundResource", secondaryBtnRes)
                    setInt(R.id.widget_btn_change, "setBackgroundResource", secondaryBtnRes)
                    setInt(R.id.widget_btn_open, "setBackgroundResource", secondaryBtnRes)

                    setTextColor(R.id.widget_medium_title, mutedColor)
                    setTextColor(R.id.widget_medium_conversion, primaryColor)
                    setTextColor(R.id.widget_medium_rate_meta, mutedColor)
                    setTextColor(R.id.widget_medium_refresh, primaryColor)
                    setTextColor(R.id.widget_btn_change, primaryColor)
                    setTextColor(R.id.widget_btn_open, primaryColor)

                    setTextViewText(R.id.widget_medium_conversion, conversionLine)
                    setTextViewText(R.id.widget_medium_rate_meta, "$rateLine · $metaText")

                    setOnClickPendingIntent(R.id.widget_medium_refresh, refreshPending)
                    setOnClickPendingIntent(R.id.widget_btn_scan, openScanPending)
                    setOnClickPendingIntent(R.id.widget_btn_change, openChangePending)
                    setOnClickPendingIntent(R.id.widget_btn_open, openAppPending)
                }
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun createAppPendingIntent(
            context: Context,
            shortcutAction: String?,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (shortcutAction != null) {
                    putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, shortcutAction)
                }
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
