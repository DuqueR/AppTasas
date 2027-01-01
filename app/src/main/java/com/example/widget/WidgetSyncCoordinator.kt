package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.KambioApp
import com.example.R
import com.example.domain.MoneyFormatter
import com.example.domain.model.NumberFormatStyle
import com.example.ui.theme.TextSizePreference
import com.example.ui.theme.ThemeMode
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.TimeUnit

enum class KambioWidgetType {
    RATES_BOARD,
    QUICK_CONVERTER
}

enum class WidgetPinResult {
    REQUESTED,
    UNSUPPORTED
}

/**
 * Central coordinator for all Kambio home-screen widgets:
 * - Resolves effective light/dark theme from [ThemeMode] (Auto / Light / Dark)
 * - Pins widgets on Android 8+ launchers with live rendered RemoteViews preview and callback
 * - Schedules or cancels battery-friendly periodic background sync (every 30 min with network)
 *   strictly while at least one widget is active on the home screen
 * - Fans out immediate visual updates to both [RatesBoardWidgetProvider] and [QuickRateWidgetProvider]
 */
object WidgetSyncCoordinator {

    private const val PERIODIC_WIDGET_SYNC_WORK = "kambio_widget_periodic_sync"
    private const val SYNC_INTERVAL_MINUTES = 30L

    fun activeWidgetCounts(context: Context): Pair<Int, Int> {
        val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
            ?: return 0 to 0
        val boardCount = manager.getAppWidgetIds(
            ComponentName(context, RatesBoardWidgetProvider::class.java)
        ).size
        val quickCount = manager.getAppWidgetIds(
            ComponentName(context, QuickRateWidgetProvider::class.java)
        ).size
        return boardCount to quickCount
    }

    fun hasActiveWidgets(context: Context): Boolean {
        val (boardCount, quickCount) = activeWidgetCounts(context)
        return boardCount > 0 || quickCount > 0
    }

    suspend fun buildPinPreviewRemoteViews(
        context: Context,
        type: KambioWidgetType
    ): RemoteViews? {
        val app = context.applicationContext as? KambioApp ?: return null
        val container = app.container
        val prefs = container.preferencesRepository.getSnapshot()
        val rates = container.ratesRepository.getActiveRatesOnce()
        return when (type) {
            KambioWidgetType.RATES_BOARD -> RatesBoardWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = false,
                appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            )
            KambioWidgetType.QUICK_CONVERTER -> QuickRateWidgetProvider.buildRemoteViews(
                context = context,
                prefs = prefs,
                rates = rates,
                isSmall = false,
                appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            )
        }
    }

    fun requestPinWidget(
        context: Context,
        type: KambioWidgetType,
        previewViews: RemoteViews? = null
    ): WidgetPinResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return WidgetPinResult.UNSUPPORTED
        val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
            ?: return WidgetPinResult.UNSUPPORTED
        if (!runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)) {
            return WidgetPinResult.UNSUPPORTED
        }
        val provider = when (type) {
            KambioWidgetType.RATES_BOARD -> ComponentName(context, RatesBoardWidgetProvider::class.java)
            KambioWidgetType.QUICK_CONVERTER -> ComponentName(context, QuickRateWidgetProvider::class.java)
        }
        val resolvedPreview = previewViews ?: runCatching {
            val layoutRes = when (type) {
                KambioWidgetType.RATES_BOARD -> R.layout.widget_rates_board_medium
                KambioWidgetType.QUICK_CONVERTER -> R.layout.widget_quick_rate_medium
            }
            RemoteViews(context.packageName, layoutRes)
        }.getOrNull()

        val extras = Bundle().apply {
            if (resolvedPreview != null) {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, resolvedPreview)
            }
        }
        val callbackIntent = when (type) {
            KambioWidgetType.RATES_BOARD -> Intent(context, RatesBoardWidgetProvider::class.java).apply {
                action = RatesBoardWidgetProvider.ACTION_WIDGET_PINNED
            }
            KambioWidgetType.QUICK_CONVERTER -> Intent(context, QuickRateWidgetProvider::class.java).apply {
                action = QuickRateWidgetProvider.ACTION_WIDGET_PINNED
            }
        }
        val successCallback = PendingIntent.getBroadcast(
            context,
            if (type == KambioWidgetType.RATES_BOARD) 7101 else 7102,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accepted = runCatching {
            manager.requestPinAppWidget(provider, extras, successCallback)
        }.getOrDefault(false)
        return if (accepted) WidgetPinResult.REQUESTED else WidgetPinResult.UNSUPPORTED
    }

    fun nightModeFlag(configuration: Configuration): Int {
        return configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    }

    fun resolveDarkTheme(context: Context, mode: ThemeMode): Boolean = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> nightModeFlag(context.resources.configuration) == Configuration.UI_MODE_NIGHT_YES
    }

    data class WidgetSizeSpec(
        val widthDp: Int,
        val heightDp: Int
    )

    enum class WidgetLayoutMode {
        COMPACT,
        WIDE_STRIP,
        STANDARD
    }

    /**
     * Resolves the real widget dimensions in dp from [AppWidgetManager] options, accounting for
     * orientation (portrait uses MIN_WIDTH x MAX_HEIGHT; landscape uses MAX_WIDTH x MIN_HEIGHT)
     * with safe fallbacks when a launcher omits MAX dimensions.
     */
    fun resolveWidgetSize(
        context: Context,
        options: Bundle?,
        defaultWidthDp: Int = 270,
        defaultHeightDp: Int = 130
    ): WidgetSizeSpec {
        if (options == null) return WidgetSizeSpec(defaultWidthDp, defaultHeightDp)
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val widthDp = if (isLandscape) {
            when {
                maxW > 0 -> maxW
                minW > 0 -> minW
                else -> defaultWidthDp
            }
        } else {
            when {
                minW > 0 -> minW
                maxW > 0 -> maxW
                else -> defaultWidthDp
            }
        }
        val heightDp = if (isLandscape) {
            when {
                minH > 0 -> minH
                maxH > 0 -> maxH
                else -> defaultHeightDp
            }
        } else {
            when {
                maxH > 0 -> maxH
                minH > 0 -> minH
                else -> defaultHeightDp
            }
        }
        return WidgetSizeSpec(
            widthDp = widthDp.coerceAtLeast(96),
            heightDp = heightDp.coerceAtLeast(52)
        )
    }

    /**
     * Builds an Android 12+ (API 31+) exact multi-size [RemoteViews] map whenever the launcher
     * provides [AppWidgetManager.OPTION_APPWIDGET_SIZES], falling back seamlessly to a single
     * [RemoteViews] computed from [resolveWidgetSize] on Android 8–11 or custom launchers.
     */
    fun buildResponsiveRemoteViews(
        context: Context,
        options: Bundle?,
        defaultWidthDp: Int,
        defaultHeightDp: Int,
        builder: (WidgetSizeSpec) -> RemoteViews
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && options != null) {
            @Suppress("DEPRECATION")
            val rawSizes: ArrayList<android.util.SizeF>? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    options.getParcelableArrayList(
                        AppWidgetManager.OPTION_APPWIDGET_SIZES,
                        android.util.SizeF::class.java
                    )
                } else {
                    options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                }
            if (!rawSizes.isNullOrEmpty()) {
                val map = LinkedHashMap<android.util.SizeF, RemoteViews>(rawSizes.size)
                rawSizes.forEach { sizeF ->
                    val spec = WidgetSizeSpec(
                        widthDp = sizeF.width.toInt().coerceAtLeast(96),
                        heightDp = sizeF.height.toInt().coerceAtLeast(52)
                    )
                    map[sizeF] = builder(spec)
                }
                return RemoteViews(map)
            }
        }
        return builder(resolveWidgetSize(context, options, defaultWidthDp, defaultHeightDp))
    }

    fun classifyQuickRateMode(size: WidgetSizeSpec): WidgetLayoutMode = when {
        size.widthDp < 205 -> WidgetLayoutMode.COMPACT
        size.heightDp < 108 -> WidgetLayoutMode.WIDE_STRIP
        else -> WidgetLayoutMode.STANDARD
    }

    fun classifyRatesBoardMode(size: WidgetSizeSpec): WidgetLayoutMode = when {
        size.widthDp < 205 -> WidgetLayoutMode.COMPACT
        size.heightDp < 110 -> WidgetLayoutMode.WIDE_STRIP
        else -> WidgetLayoutMode.STANDARD
    }

    /**
     * Maps the user's [TextSizePreference] to a bounded widget scale factor so
     * Compact / Normal / Large visibly scales home-screen widgets without breaking
     * symmetrical card geometry.
     */
    fun widgetTextScale(preference: TextSizePreference): Float = when (preference) {
        TextSizePreference.COMPACT -> 0.92f
        TextSizePreference.NORMAL -> 1.00f
        TextSizePreference.LARGE -> 1.08f
    }

    /**
     * 2D container-aware widget text sizer. Scales proportionally with BOTH widget width and
     * height plus the user's [TextSizePreference], then enforces hard vertical and horizontal
     * slot ceilings (accounting for the system [systemFontScale]) so text NEVER clips vertically
     * or overflows horizontally at any launcher resize dimension.
     */
    fun fitWidgetTextSp(
        baseSp: Float,
        preference: TextSizePreference,
        widgetWidthDp: Int,
        widgetHeightDp: Int,
        refWidthDp: Float,
        refHeightDp: Float,
        text: String = "",
        maxSlotWidthDp: Float = 0f,
        maxSlotHeightDp: Float = 0f,
        minSp: Float = 8.5f,
        maxSp: Float = 36f,
        charWidthEm: Float = 0.60f,
        systemFontScale: Float = 1.0f
    ): Float {
        val safeFontScale = systemFontScale.coerceIn(0.85f, 1.65f)
        val widthRatio = (widgetWidthDp / refWidthDp.coerceAtLeast(1f)).coerceIn(0.74f, 2.0f)
        val heightRatio = (widgetHeightDp / refHeightDp.coerceAtLeast(1f)).coerceIn(0.70f, 2.0f)
        val containerScale = (widthRatio * 0.56f + heightRatio * 0.44f)
            .coerceAtMost(minOf(widthRatio * 1.22f, heightRatio * 1.32f))
            .coerceIn(0.76f, 1.80f)

        var sp = (baseSp * containerScale * widgetTextScale(preference))
            .coerceIn(minSp, maxSp)

        var verticalCeiling = Float.MAX_VALUE
        if (maxSlotHeightDp > 0f) {
            // Single-line sans-serif-medium with includeFontPadding=false takes ~1.22x sp*fontScale
            // in dp (including ascenders, descenders, commas, and accents). Use 1.28x safety margin.
            verticalCeiling = maxSlotHeightDp / (1.28f * safeFontScale)
            sp = minOf(sp, verticalCeiling)
        }
        if (maxSlotWidthDp > 0f && text.isNotEmpty()) {
            val horizontalCeiling = maxSlotWidthDp / (text.length.coerceAtLeast(1) * charWidthEm * safeFontScale)
            sp = minOf(sp, horizontalCeiling)
        }
        val effectiveFloor = minOf(minSp, verticalCeiling.coerceAtLeast(5.5f))
        return sp.coerceAtLeast(effectiveFloor)
    }

    /**
     * Computes scaled SP text size for notification RemoteViews with gentle
     * shrink-to-fit protection whenever a formatted figure exceeds [shrinkThresholdChars],
     * also capping safely against high system font scales.
     */
    fun scaledWidgetSp(
        baseSp: Float,
        preference: TextSizePreference,
        text: String = "",
        shrinkThresholdChars: Int = Int.MAX_VALUE,
        minSp: Float = 9.5f,
        maxSlotHeightDp: Float = 0f,
        systemFontScale: Float = 1.0f
    ): Float {
        val safeFontScale = systemFontScale.coerceIn(0.85f, 1.65f)
        val scaled = baseSp * widgetTextScale(preference)
        val overflowPenalty = if (text.length > shrinkThresholdChars) {
            ((text.length - shrinkThresholdChars) * 0.75f).coerceAtMost(3.5f)
        } else {
            0f
        }
        var sp = (scaled - overflowPenalty)
        if (maxSlotHeightDp > 0f) {
            val verticalCeiling = maxSlotHeightDp / (1.28f * safeFontScale)
            sp = minOf(sp, verticalCeiling)
            return sp.coerceAtLeast(minOf(minSp, verticalCeiling.coerceAtLeast(5.5f)))
        }
        return sp.coerceAtLeast(minSp)
    }

    fun formatWidgetFreshness(
        updatedAtEpochMillis: Long,
        isOfflineFallback: Boolean,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): String {
        if (updatedAtEpochMillis <= 0L) return "Sin sincronizar"
        val diffMs = (nowEpochMillis - updatedAtEpochMillis).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val ageLabel = when {
            minutes < 1L -> "Ahora"
            minutes < 60L -> "Hace ${minutes}m"
            hours < 24L -> "Hace ${hours}h"
            else -> "Hace ${hours / 24L}d"
        }
        return if (isOfflineFallback) "Offline · $ageLabel" else ageLabel
    }

    fun formatSpreadBadge(
        bcv: BigDecimal,
        usdt: BigDecimal,
        style: NumberFormatStyle
    ): String? {
        if (bcv <= BigDecimal.ZERO || usdt <= BigDecimal.ZERO) return null
        val pct = usdt.subtract(bcv)
            .divide(bcv, 6, RoundingMode.HALF_UP)
            .multiply(BigDecimal("100"))
            .setScale(2, RoundingMode.HALF_UP)
        val sign = if (pct >= BigDecimal.ZERO) "+" else ""
        return "Brecha $sign${MoneyFormatter.formatNumber(pct, style, 2)}%"
    }

    fun requestAllWidgetsUpdate(context: Context) {
        val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return

        val quickComponent = ComponentName(context, QuickRateWidgetProvider::class.java)
        val quickIds = manager.getAppWidgetIds(quickComponent)
        if (quickIds.isNotEmpty()) {
            context.sendBroadcast(
                Intent(context, QuickRateWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, quickIds)
                }
            )
        }

        val boardComponent = ComponentName(context, RatesBoardWidgetProvider::class.java)
        val boardIds = manager.getAppWidgetIds(boardComponent)
        if (boardIds.isNotEmpty()) {
            context.sendBroadcast(
                Intent(context, RatesBoardWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, boardIds)
                }
            )
        }
    }

    fun syncPeriodicSchedule(context: Context) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (hasActiveWidgets(context)) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(
                SYNC_INTERVAL_MINUTES,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WIDGET_SYNC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WIDGET_SYNC_WORK)
        }
    }

    suspend fun updateAllWidgetsDirectly(context: Context) {
        val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
        val quickIds = manager.getAppWidgetIds(
            ComponentName(context, QuickRateWidgetProvider::class.java)
        )
        quickIds.forEach { id ->
            runCatching { QuickRateWidgetProvider.updateSingleWidget(context, manager, id) }
        }
        val boardIds = manager.getAppWidgetIds(
            ComponentName(context, RatesBoardWidgetProvider::class.java)
        )
        boardIds.forEach { id ->
            runCatching { RatesBoardWidgetProvider.updateSingleWidget(context, manager, id) }
        }
    }
}
