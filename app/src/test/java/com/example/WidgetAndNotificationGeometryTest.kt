package com.example

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.UserPreferences
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import com.example.service.RateNotificationManager
import com.example.ui.theme.TextSizePreference
import com.example.widget.QuickRateWidgetProvider
import com.example.widget.RatesBoardWidgetProvider
import com.example.widget.WidgetSyncCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetAndNotificationGeometryTest {

    private val sampleRates = ExchangeRates(
        usdToVes = BigDecimal("950.65"),
        usdtToVes = BigDecimal("1109.95"),
        usdToEur = BigDecimal("0.9431"),
        usdToCop = BigDecimal("4100"),
        btcToUsd = BigDecimal("95200"),
        sourceName = "BCV Oficial",
        sourceType = RateSourceType.AUTOMATIC_CLOUDFLARE,
        updatedAtEpochMillis = System.currentTimeMillis()
    )

    private val widgetSizeMatrix = listOf(
        WidgetSyncCoordinator.WidgetSizeSpec(110, 56),
        WidgetSyncCoordinator.WidgetSizeSpec(120, 70),
        WidgetSyncCoordinator.WidgetSizeSpec(140, 110),
        WidgetSyncCoordinator.WidgetSizeSpec(250, 56),
        WidgetSyncCoordinator.WidgetSizeSpec(250, 64),
        WidgetSyncCoordinator.WidgetSizeSpec(320, 74),
        WidgetSyncCoordinator.WidgetSizeSpec(420, 80),
        WidgetSyncCoordinator.WidgetSizeSpec(260, 115),
        WidgetSyncCoordinator.WidgetSizeSpec(320, 132),
        WidgetSyncCoordinator.WidgetSizeSpec(420, 140),
        WidgetSyncCoordinator.WidgetSizeSpec(480, 240),
        WidgetSyncCoordinator.WidgetSizeSpec(540, 300)
    )

    @Test
    fun quickRateWidget_hasZeroVerticalClippingAcrossFullSizeAndFontMatrix() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val amounts = listOf(BigDecimal.ONE, BigDecimal("50"))

        for (fontScale in listOf(1.0f, 1.3f)) {
            val ctx = contextWithFontScale(baseContext, fontScale)
            for (textPref in TextSizePreference.entries) {
                for (amount in amounts) {
                    val prefs = UserPreferences(
                        numberFormatStyle = NumberFormatStyle.VENEZUELAN,
                        decimalPlaces = 2,
                        widgetCurrency = Currency.USD,
                        widgetAmount = amount,
                        textSizePreference = textPref
                    )
                    for (size in widgetSizeMatrix) {
                        val rv = QuickRateWidgetProvider.buildRemoteViewsForSize(
                            context = ctx,
                            prefs = prefs,
                            rates = sampleRates,
                            size = size,
                            appWidgetId = 10
                        )
                        val root = inflateAndMeasure(ctx, rv, size.widthDp, size.heightDp)
                        assertNoVerticalClipping(
                            root = root,
                            label = "QuickRate ${size.widthDp}x${size.heightDp} pref=$textPref fontScale=$fontScale amt=$amount"
                        )
                    }
                }
            }
        }
    }

    @Test
    fun ratesBoardWidget_hasZeroVerticalClippingAcrossFullSizeAndFontMatrix() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        for (fontScale in listOf(1.0f, 1.3f)) {
            val ctx = contextWithFontScale(baseContext, fontScale)
            for (textPref in TextSizePreference.entries) {
                val prefs = UserPreferences(
                    numberFormatStyle = NumberFormatStyle.VENEZUELAN,
                    decimalPlaces = 2,
                    textSizePreference = textPref
                )
                for (size in widgetSizeMatrix) {
                    val rv = RatesBoardWidgetProvider.buildRemoteViewsForSize(
                        context = ctx,
                        prefs = prefs,
                        rates = sampleRates,
                        size = size,
                        appWidgetId = 20
                    )
                    val root = inflateAndMeasure(ctx, rv, size.widthDp, size.heightDp)
                    assertNoVerticalClipping(
                        root = root,
                        label = "RatesBoard ${size.widthDp}x${size.heightDp} pref=$textPref fontScale=$fontScale"
                    )
                }
            }
        }
    }

    @Test
    fun bothWidgets_scaleTypographyProportionallyWhenResizedWiderAndTaller() {
        val ctx = contextWithFontScale(ApplicationProvider.getApplicationContext(), 1.0f)
        val prefs = UserPreferences(
            numberFormatStyle = NumberFormatStyle.VENEZUELAN,
            decimalPlaces = 2,
            widgetCurrency = Currency.USD,
            widgetAmount = BigDecimal.ONE,
            textSizePreference = TextSizePreference.NORMAL
        )

        val compactStandard = WidgetSyncCoordinator.WidgetSizeSpec(260, 136)
        val wideSameHeight = WidgetSyncCoordinator.WidgetSizeSpec(460, 136)
        val largeExpanded = WidgetSyncCoordinator.WidgetSizeSpec(500, 250)

        // QuickRate proportional growth (widening at SAME height AND enlarging both)
        val quickCompact = inflateAndMeasure(
            ctx,
            QuickRateWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, compactStandard, 1),
            compactStandard.widthDp,
            compactStandard.heightDp
        )
        val quickWide = inflateAndMeasure(
            ctx,
            QuickRateWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, wideSameHeight, 1),
            wideSameHeight.widthDp,
            wideSameHeight.heightDp
        )
        val quickLarge = inflateAndMeasure(
            ctx,
            QuickRateWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, largeExpanded, 1),
            largeExpanded.widthDp,
            largeExpanded.heightDp
        )

        val quickCompactConv = quickCompact.findViewById<TextView>(R.id.widget_medium_conversion)
        val quickWideConv = quickWide.findViewById<TextView>(R.id.widget_medium_conversion)
        val quickLargeConv = quickLarge.findViewById<TextView>(R.id.widget_medium_conversion)
        assertNotNull(quickCompactConv)
        assertNotNull(quickWideConv)
        assertNotNull(quickLargeConv)
        assertTrue(
            "Expected QuickRate conversion text to grow when widened at same height: ${quickWideConv.textSize} > ${quickCompactConv.textSize}",
            quickWideConv.textSize > quickCompactConv.textSize
        )
        assertTrue(
            "Expected QuickRate conversion text to grow when enlarged: ${quickLargeConv.textSize} > ${quickWideConv.textSize}",
            quickLargeConv.textSize > quickWideConv.textSize
        )
        assertNoHorizontalEllipsis(quickCompactConv, "QuickRate 260x136 conversion")
        assertNoHorizontalEllipsis(quickWideConv, "QuickRate 460x136 conversion")
        assertNoHorizontalEllipsis(quickLargeConv, "QuickRate 500x250 conversion")

        // RatesBoard proportional growth (widening at SAME height AND enlarging both) + 2x2 symmetry
        val boardCompact = inflateAndMeasure(
            ctx,
            RatesBoardWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, compactStandard, 2),
            compactStandard.widthDp,
            compactStandard.heightDp
        )
        val boardWide = inflateAndMeasure(
            ctx,
            RatesBoardWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, wideSameHeight, 2),
            wideSameHeight.widthDp,
            wideSameHeight.heightDp
        )
        val boardLarge = inflateAndMeasure(
            ctx,
            RatesBoardWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, largeExpanded, 2),
            largeExpanded.widthDp,
            largeExpanded.heightDp
        )

        val bcvCompact = boardCompact.findViewById<TextView>(R.id.widget_board_bcv_value)
        val bcvWide = boardWide.findViewById<TextView>(R.id.widget_board_bcv_value)
        val bcvLarge = boardLarge.findViewById<TextView>(R.id.widget_board_bcv_value)
        val usdtLarge = boardLarge.findViewById<TextView>(R.id.widget_board_usdt_value)
        val eurLarge = boardLarge.findViewById<TextView>(R.id.widget_board_eur_value)
        val btcLarge = boardLarge.findViewById<TextView>(R.id.widget_board_btc_value)

        assertTrue(
            "Expected RatesBoard value text to grow when widened at same height: ${bcvWide.textSize} > ${bcvCompact.textSize}",
            bcvWide.textSize > bcvCompact.textSize
        )
        assertTrue(
            "Expected RatesBoard value text to grow when enlarged: ${bcvLarge.textSize} > ${bcvWide.textSize}",
            bcvLarge.textSize > bcvWide.textSize
        )
        assertEquals(bcvLarge.textSize, usdtLarge.textSize, 0.01f)
        assertEquals(bcvLarge.textSize, eurLarge.textSize, 0.01f)
        assertEquals(bcvLarge.textSize, btcLarge.textSize, 0.01f)
        assertNoHorizontalEllipsis(bcvCompact, "RatesBoard 260x136 BCV")
        assertNoHorizontalEllipsis(bcvWide, "RatesBoard 460x136 BCV")
        assertNoHorizontalEllipsis(bcvLarge, "RatesBoard 500x250 BCV")
        assertNoHorizontalEllipsis(usdtLarge, "RatesBoard 500x250 USDT")
        assertNoHorizontalEllipsis(eurLarge, "RatesBoard 500x250 EUR")
        assertNoHorizontalEllipsis(btcLarge, "RatesBoard 500x250 BTC")
    }

    @Test
    fun wideShortWidgets_selectDedicatedOneRowHorizontalStripLayouts() {
        val ctx = contextWithFontScale(ApplicationProvider.getApplicationContext(), 1.0f)
        val prefs = UserPreferences()
        val stripSize = WidgetSyncCoordinator.WidgetSizeSpec(340, 74)
        val ultraWideStrip = WidgetSyncCoordinator.WidgetSizeSpec(480, 74)

        val quickStrip = inflateAndMeasure(
            ctx,
            QuickRateWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, stripSize, 3),
            stripSize.widthDp,
            stripSize.heightDp
        )
        assertNotNull(
            "Expected 4x1 QuickRate to inflate horizontal strip layout",
            quickStrip.findViewById<View>(R.id.widget_root_strip)
        )
        val quickUltraWide = inflateAndMeasure(
            ctx,
            QuickRateWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, ultraWideStrip, 3),
            ultraWideStrip.widthDp,
            ultraWideStrip.heightDp
        )
        val quickStripConv = quickStrip.findViewById<TextView>(R.id.widget_strip_conversion)
        val quickUltraConv = quickUltraWide.findViewById<TextView>(R.id.widget_strip_conversion)
        assertTrue(
            "Expected 1-row QuickRate strip to scale up when widened: ${quickUltraConv.textSize} > ${quickStripConv.textSize}",
            quickUltraConv.textSize > quickStripConv.textSize
        )
        assertNoHorizontalEllipsis(quickUltraConv, "QuickRate 480x74 strip")

        val boardStrip = inflateAndMeasure(
            ctx,
            RatesBoardWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, stripSize, 4),
            stripSize.widthDp,
            stripSize.heightDp
        )
        assertNotNull(
            "Expected 4x1 RatesBoard to inflate 1x4 horizontal strip layout",
            boardStrip.findViewById<View>(R.id.widget_board_root_strip)
        )
        val boardUltraWide = inflateAndMeasure(
            ctx,
            RatesBoardWidgetProvider.buildRemoteViewsForSize(ctx, prefs, sampleRates, ultraWideStrip, 4),
            ultraWideStrip.widthDp,
            ultraWideStrip.heightDp
        )
        val boardStripVal = boardStrip.findViewById<TextView>(R.id.widget_board_strip_bcv_value)
        val boardUltraVal = boardUltraWide.findViewById<TextView>(R.id.widget_board_strip_bcv_value)
        assertTrue(
            "Expected 1-row RatesBoard strip to scale up when widened: ${boardUltraVal.textSize} > ${boardStripVal.textSize}",
            boardUltraVal.textSize > boardStripVal.textSize
        )
        assertNoHorizontalEllipsis(boardUltraVal, "RatesBoard 480x74 strip")
    }

    @Test
    fun notifications_haveZeroVerticalClippingAcrossAllTextSizesAndFontScales() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        for (fontScale in listOf(1.0f, 1.3f)) {
            val ctx = contextWithFontScale(baseContext, fontScale)
            for (textPref in TextSizePreference.entries) {
                val notification = RateNotificationManager.buildTestCardNotification(
                    context = ctx,
                    rates = sampleRates,
                    style = NumberFormatStyle.VENEZUELAN,
                    textSizePreference = textPref
                )
                @Suppress("DEPRECATION")
                val collapsed = notification.contentView
                @Suppress("DEPRECATION")
                val expanded = notification.bigContentView
                assertNotNull(collapsed)
                assertNotNull(expanded)

                val collapsedView = inflateAndMeasure(ctx, collapsed!!, 320, 48)
                assertNoVerticalClipping(
                    root = collapsedView,
                    label = "NotifCollapsed pref=$textPref fontScale=$fontScale"
                )

                val expandedView = inflateAndMeasure(ctx, expanded!!, 320, 120)
                assertNoVerticalClipping(
                    root = expandedView,
                    label = "NotifExpanded pref=$textPref fontScale=$fontScale"
                )
            }
        }
    }

    private fun contextWithFontScale(base: Context, fontScale: Float): Context {
        val config = Configuration(base.resources.configuration).apply {
            this.fontScale = fontScale
        }
        return base.createConfigurationContext(config)
    }

    private fun inflateAndMeasure(
        context: Context,
        remoteViews: RemoteViews,
        widthDp: Int,
        heightDp: Int
    ): View {
        val density = context.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt().coerceAtLeast(1)
        val heightPx = (heightDp * density).toInt().coerceAtLeast(1)
        val host = FrameLayout(context)
        val inflated = remoteViews.apply(context, host)
        host.addView(inflated, FrameLayout.LayoutParams(widthPx, heightPx))
        host.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        host.layout(0, 0, widthPx, heightPx)
        return inflated
    }

    private fun assertNoVerticalClipping(root: View, label: String) {
        val textViews = mutableListOf<TextView>()
        collectVisibleTextViews(root, textViews)
        assertTrue("Expected visible TextViews in $label", textViews.isNotEmpty())

        for (tv in textViews) {
            val parent = tv.parent as? ViewGroup
            assertTrue(
                "[$label] TextView '${tv.text}' collapsed to zero height (h=${tv.height})",
                tv.height > 0
            )
            if (parent != null) {
                assertTrue(
                    "[$label] TextView '${tv.text}' overflows parent top: top=${tv.top}, parentPadTop=${parent.paddingTop}",
                    tv.top >= parent.paddingTop - 2
                )
                assertTrue(
                    "[$label] TextView '${tv.text}' overflows parent bottom: bottom=${tv.bottom}, parentAvailable=${parent.height - parent.paddingBottom}",
                    tv.bottom <= parent.height - parent.paddingBottom + 2
                )
            }
            val availableTextH = tv.height - tv.paddingTop - tv.paddingBottom
            val minTextPx = ceil(tv.textSize * 1.05f).toInt()
            assertTrue(
                "[$label] TextView '${tv.text}' height too small for font: availableH=$availableTextH < minRequired=$minTextPx (textSizePx=${tv.textSize})",
                availableTextH >= minTextPx
            )
            val textLayout = tv.layout
            if (textLayout != null) {
                assertTrue(
                    "[$label] TextView '${tv.text}' vertically clipped: layoutH=${textLayout.height} > availableH=$availableTextH (textSizePx=${tv.textSize})",
                    textLayout.height <= availableTextH + 2
                )
            }
        }
    }

    private fun assertNoHorizontalEllipsis(tv: TextView, label: String) {
        val textLayout = tv.layout
        assertNotNull("Expected measured layout for $label", textLayout)
        assertEquals(
            "[$label] TextView '${tv.text}' was horizontally truncated/ellipsized (width=${tv.width}, textSizePx=${tv.textSize})",
            0,
            textLayout.getEllipsisCount(0)
        )
    }

    private fun collectVisibleTextViews(view: View, out: MutableList<TextView>) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView) {
            out.add(view)
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectVisibleTextViews(view.getChildAt(i), out)
            }
        }
    }
}
