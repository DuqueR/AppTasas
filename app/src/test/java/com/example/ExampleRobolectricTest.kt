package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.NumberFormatStyle
import androidx.appcompat.content.res.AppCompatResources
import com.example.ui.components.ShareCardPayload
import com.example.ui.components.ShareCardRenderer
import com.example.ui.components.BcvUsdtComparatorDialog
import com.example.ui.components.IntegratedNumericKeypad
import com.example.ui.theme.KambioTheme
import com.example.ui.viewmodel.BcvUsdtComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `application uses Kambio branding and KambioApp instance`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val widgetTitle = context.getString(R.string.widget_title)

        assertEquals("Kambio", appName)
        assertTrue("Expected Kambio in widget title", widgetTitle.contains("Kambio"))
        assertFalse("Widget title should not contain legacy brand", widgetTitle.contains("Venezuela", ignoreCase = true))
        assertTrue("Application class should be KambioApp", context.applicationContext is KambioApp)
    }

    @Test
    fun `monochrome notification vector icon loads cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawable = AppCompatResources.getDrawable(context, R.drawable.ic_notification_kambio)
        assertNotNull("Expected ic_notification_kambio vector drawable to resolve", drawable)
        assertTrue("Expected positive intrinsic width", drawable!!.intrinsicWidth > 0)
        assertTrue("Expected positive intrinsic height", drawable.intrinsicHeight > 0)
    }

    @Test
    fun `integrated keypad is numeric only without arithmetic operators`() {
        val digits = mutableListOf<String>()

        composeTestRule.setContent {
            KambioTheme {
                IntegratedNumericKeypad(
                    formatStyle = NumberFormatStyle.VENEZUELAN,
                    onDigit = { digits.add(it) },
                    onDecimal = {},
                    onBackspace = {},
                    onClear = {},
                    onOperator = null,
                    onEquals = null,
                    isExpressionActive = false
                )
            }
        }

        composeTestRule.onNodeWithTag("keypad_key_1").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("keypad_key_0").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("keypad_op_add").assertDoesNotExist()
        composeTestRule.onNodeWithTag("keypad_op_sub").assertDoesNotExist()
        composeTestRule.onNodeWithTag("keypad_op_mul").assertDoesNotExist()
        composeTestRule.onNodeWithTag("keypad_op_div").assertDoesNotExist()
        composeTestRule.waitForIdle()

        assertEquals(listOf("1", "0"), digits)
    }

    @Test
    fun `share card renderer builds app-faithful conversion bitmap in light and dark modes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val payload = ShareCardPayload.Conversion(
            fromCode = "USD",
            fromName = "Dólar",
            fromAmount = "10",
            toCode = "Bs",
            toName = "Bolívares",
            toAmount = "9.489,66 Bs",
            rateLine = "1 USD = 948,97 Bs",
            sourceBadge = "BCV Oficial",
            timestampText = "Hace 2 min",
            isUsdtActive = false
        )

        val lightBmp = ShareCardRenderer.renderBitmap(context, payload, darkTheme = false)
        val darkBmp = ShareCardRenderer.renderBitmap(context, payload, darkTheme = true)

        assertEquals(1080, lightBmp.width)
        assertEquals(900, lightBmp.height)
        assertEquals(1080, darkBmp.width)
        assertEquals(900, darkBmp.height)
        lightBmp.recycle()
        darkBmp.recycle()
    }

    @Test
    fun `live numeric input automatically formats thousands separators while typing`() {
        assertEquals("8.523.698", com.example.domain.MoneyFormatter.formatLiveInput("8523698", NumberFormatStyle.VENEZUELAN))
        assertEquals("8.523.698,", com.example.domain.MoneyFormatter.formatLiveInput("8523698,", NumberFormatStyle.VENEZUELAN))
        assertEquals("8.523.698,50", com.example.domain.MoneyFormatter.formatLiveInput("8523698,50", NumberFormatStyle.VENEZUELAN))
        assertEquals("8,523,698.5", com.example.domain.MoneyFormatter.formatLiveInput("8523698.5", NumberFormatStyle.INTERNATIONAL))
        assertEquals("10", com.example.domain.MoneyFormatter.formatLiveInput("10", NumberFormatStyle.VENEZUELAN))
    }

    @Test
    fun `option 3 kambio notification builds custom collapsed and expanded views with quick actions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleRates = com.example.domain.model.ExchangeRates(
            usdToVes = BigDecimal("948.97"),
            usdToEur = BigDecimal("0.9266"),
            usdToCop = BigDecimal("4100.00"),
            sourceName = "BCV Oficial",
            sourceType = com.example.domain.model.RateSourceType.AUTOMATIC_PUBLIC,
            updatedAtEpochMillis = System.currentTimeMillis(),
            usdtToVes = BigDecimal("1102.45"),
            btcToUsd = BigDecimal("96000")
        )

        val notification = com.example.service.RateNotificationManager.buildTestCardNotification(
            context = context,
            rates = sampleRates,
            style = NumberFormatStyle.VENEZUELAN
        )

        assertNotNull("Expected collapsed RemoteViews", notification.contentView)
        assertNotNull("Expected expanded bigContentView RemoteViews", notification.bigContentView)
        assertEquals(2, notification.actions?.size)
        assertEquals("Calcular", notification.actions?.get(0)?.title.toString())
        assertEquals("Gráfico", notification.actions?.get(1)?.title.toString())
    }

    @Test
    fun `comparator dialog updates presets and toggles Pago Movil decimals cleanly`() {
        var includeDecimals by mutableStateOf(true)
        val sampleComparison = BcvUsdtComparison(
            baseUsdAmount = BigDecimal("10.00"),
            bcvUnitRate = BigDecimal("456.20"),
            usdtUnitRate = BigDecimal("501.82"),
            bcvTotalVes = BigDecimal("4562.00"),
            usdtTotalVes = BigDecimal("5018.20"),
            differenceVes = BigDecimal("456.20"),
            spreadPercent = BigDecimal("10.00"),
            differenceUsdAtBcv = BigDecimal("1.00")
        )

        composeTestRule.setContent {
            KambioTheme {
                BcvUsdtComparatorDialog(
                    initialComparison = sampleComparison,
                    style = NumberFormatStyle.VENEZUELAN,
                    decimals = 2,
                    pagoMovilIncludeDecimals = includeDecimals,
                    onTogglePagoMovilDecimals = { includeDecimals = it },
                    onCopyPagoMovilAmount = { _, _ -> },
                    onSelectRateCurrency = {},
                    onDismiss = {}
                )
            }
        }

        // Tap $100 preset -> subtitle updates to 100,00 USD
        composeTestRule.onNodeWithTag("comparator_preset_100").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Brecha en vivo para 100,00 USD").assertIsDisplayed()

        // Toggle Pago Móvil decimals off -> preview switches from 45620,00 to 45620
        composeTestRule.onNodeWithTag("comparator_pagomovil_decimals_toggle")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse(includeDecimals)
        composeTestRule.onNodeWithText("Al copiar se pegará: 45620").assertIsDisplayed()
    }
}
