package com.example

import com.example.domain.BillParticipantInput
import com.example.domain.BillSplitResult
import com.example.domain.BillSplitterCalculator
import com.example.domain.ChangeCalculationResult
import com.example.domain.ChangeCalculator
import com.example.domain.ConversionResult
import com.example.domain.CurrencyConverter
import com.example.domain.MixedPaymentCalculator
import com.example.domain.MixedPaymentResult
import com.example.domain.MixedRateOption
import com.example.domain.MoneyFormatter
import com.example.domain.ShareTextFormatter
import com.example.domain.ShoppingShareItem
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class LaunchAuditUnitTest {

    private val baseRates = ExchangeRates(
        usdToVes = BigDecimal("456.20"),
        usdtToVes = BigDecimal("501.82"),
        usdToEur = BigDecimal("0.92"),
        usdToCop = BigDecimal("3865.00"),
        btcToUsd = BigDecimal("96000.00"),
        sourceName = "BCV · Oficial",
        sourceType = RateSourceType.AUTOMATIC_PUBLIC,
        updatedAtEpochMillis = 1798308000000L
    )

    @Test
    fun `currency converter handles offline identity conversion without rates`() {
        val unavailable = ExchangeRates.unavailable()
        val result = CurrencyConverter.convert(
            amount = BigDecimal("10.00"),
            from = Currency.USD,
            to = Currency.USD,
            rates = unavailable
        )
        assertTrue(result is ConversionResult.Success)
        assertEquals(BigDecimal("10.00"), (result as ConversionResult.Success).amount)
        assertEquals(BigDecimal.ONE, CurrencyConverter.unitRate(Currency.USD, Currency.USD, unavailable))
    }

    @Test
    fun `currency converter guards zero EUR and COP rates without division by zero`() {
        val zeroEur = baseRates.copy(usdToEur = BigDecimal.ZERO)
        val eurResult = CurrencyConverter.convert(BigDecimal("25"), Currency.EUR, Currency.VES, zeroEur)
        assertTrue(eurResult is ConversionResult.Failure)

        val zeroCop = baseRates.copy(usdToCop = BigDecimal.ZERO)
        val copResult = CurrencyConverter.convert(BigDecimal("50000"), Currency.COP, Currency.USD, zeroCop)
        assertTrue(copResult is ConversionResult.Failure)
    }

    @Test
    fun `change calculator uses BTC precision epsilon so 0_004 BTC is ChangeDue not Exact`() {
        val btcChange = ChangeCalculator.calculate(
            total = BigDecimal("0.01000000"),
            totalCurrency = Currency.BTC,
            received = BigDecimal("0.01400000"),
            receivedCurrency = Currency.BTC,
            rates = baseRates
        )
        assertTrue("0.004 BTC must be ChangeDue, not Exact", btcChange is ChangeCalculationResult.ChangeDue)
        btcChange as ChangeCalculationResult.ChangeDue
        assertEquals(BigDecimal("0.00400000"), btcChange.changeInTotalCurrency)

        val btcTinyExact = ChangeCalculator.calculate(
            total = BigDecimal("0.01000000"),
            totalCurrency = Currency.BTC,
            received = BigDecimal("0.01000010"),
            receivedCurrency = Currency.BTC,
            rates = baseRates
        )
        assertTrue(btcTinyExact is ChangeCalculationResult.Exact)
    }

    @Test
    fun `change calculator computes same currency change offline when no rates are cached`() {
        val offline = ExchangeRates.unavailable()
        val res = ChangeCalculator.calculate(
            total = BigDecimal("12.50"),
            totalCurrency = Currency.USD,
            received = BigDecimal("20.00"),
            receivedCurrency = Currency.USD,
            rates = offline
        )
        assertTrue(res is ChangeCalculationResult.ChangeDue)
        res as ChangeCalculationResult.ChangeDue
        assertEquals(BigDecimal("7.50"), res.changeInTotalCurrency)
    }

    @Test
    fun `mixed payment returns Invalid instead of silently falling back when USDT rate is missing`() {
        val missingUsdt = baseRates.copy(usdtToVes = BigDecimal.ZERO)
        val res = MixedPaymentCalculator.calculate(
            totalAmount = BigDecimal("50.00"),
            totalCurrency = Currency.USD,
            usdCashPaid = BigDecimal("20.00"),
            vesPaid = BigDecimal.ZERO,
            rateOption = MixedRateOption.USDT,
            rates = missingUsdt
        )
        assertTrue("Expected Invalid when USDT rate is 0", res is MixedPaymentResult.Invalid)
        assertTrue((res as MixedPaymentResult.Invalid).message.contains("USDT"))
    }

    @Test
    fun `bill splitter settles 3-way 100 Bs split cleanly within 0_02 Bs tolerance and rejects missing USDT`() {
        val p1 = BillParticipantInput(1, "Ana")
        val p2 = BillParticipantInput(2, "Luis")
        val p3 = BillParticipantInput(3, "Sofía")

        val split = BillSplitterCalculator.calculate(
            billAmount = BigDecimal("100.00"),
            billCurrency = Currency.VES,
            tipPercent = 0,
            peopleCount = 3,
            rateOption = MixedRateOption.BCV,
            rates = baseRates,
            participants = listOf(
                Triple(p1, BigDecimal("33.33"), Currency.VES),
                Triple(p2, BigDecimal("33.33"), Currency.VES),
                Triple(p3, BigDecimal("33.33"), Currency.VES)
            )
        )
        assertTrue(split is BillSplitResult.Calculated)
        split as BillSplitResult.Calculated
        assertEquals(BigDecimal("0.00"), split.remainingToCollectVes.setScale(2, RoundingMode.HALF_UP))

        val missingUsdt = baseRates.copy(usdtToVes = BigDecimal.ZERO)
        val invalidUsdt = BillSplitterCalculator.calculate(
            billAmount = BigDecimal("60.00"),
            billCurrency = Currency.USD,
            tipPercent = 0,
            peopleCount = 2,
            rateOption = MixedRateOption.USDT,
            rates = missingUsdt
        )
        assertTrue(invalidUsdt is BillSplitResult.Invalid)
    }

    @Test
    fun `pago movil formatter strips thousands separators across styles`() {
        val amount = BigDecimal("12450.75")
        assertEquals("12450,75", MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.VENEZUELAN, true))
        assertEquals("12451", MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.VENEZUELAN, false))
        assertEquals("12450.75", MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.INTERNATIONAL, true))
    }

    @Test
    fun `share formatter outputs Kambio branding with zero legacy references`() {
        val convText = ShareTextFormatter.formatConversion(
            amount = BigDecimal("10"),
            from = Currency.USD,
            converted = BigDecimal("4562.00"),
            to = Currency.VES,
            rates = baseRates,
            style = NumberFormatStyle.VENEZUELAN,
            decimals = 2
        )
        assertTrue(convText.contains("Kambio"))
        assertFalse(convText.contains("Venezuela", ignoreCase = true))

        val shoppingText = ShareTextFormatter.formatShoppingList(
            listName = "Mercado",
            items = listOf(
                ShoppingShareItem("Café", BigDecimal.ONE, BigDecimal("5.50"), Currency.USD, false)
            ),
            budget = BigDecimal("50.00"),
            budgetCurrency = Currency.USD,
            totalUsd = BigDecimal("5.50"),
            totalVes = BigDecimal("2509.10"),
            remainingInBudgetCurrency = BigDecimal("44.50"),
            rates = baseRates,
            style = NumberFormatStyle.VENEZUELAN,
            decimals = 2
        )
        assertTrue(shoppingText.contains("Kambio"))
        assertFalse(shoppingText.contains("Venezuela", ignoreCase = true))
    }
}
