package com.example

import com.example.domain.ChangeCalculationResult
import com.example.domain.ChangeCalculator
import com.example.domain.ConversionResult
import com.example.domain.CurrencyConverter
import com.example.domain.MoneyFormatter
import com.example.domain.OcrPriceParser
import com.example.domain.ParseAmountResult
import com.example.domain.RateAlertBaseline
import com.example.domain.RateChangeDetector
import com.example.domain.ShareTextFormatter
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class DomainCalculationUnitTest {

    private val sampleRates = ExchangeRates(
        usdToVes = BigDecimal("456.20"),
        usdtToVes = BigDecimal("501.82"),
        usdToEur = BigDecimal("0.92"),
        usdToCop = BigDecimal("3865.00"),
        btcToUsd = BigDecimal("96000.00"),
        sourceName = "BCV · Prueba",
        sourceType = RateSourceType.AUTOMATIC_PUBLIC,
        updatedAtEpochMillis = 1798308000000L
    )

    @Test
    fun `convert 25 USD to Bs matches exact BigDecimal value`() {
        val result = CurrencyConverter.convert(
            amount = BigDecimal("25.00"),
            from = Currency.USD,
            to = Currency.VES,
            rates = sampleRates
        )
        assertTrue(result is ConversionResult.Success)
        val success = result as ConversionResult.Success
        assertEquals(BigDecimal("11405.00"), success.amount.setScale(2, RoundingMode.HALF_UP))
        assertEquals(
            "11.405,00 Bs",
            MoneyFormatter.formatWithCurrency(success.amount, Currency.VES, NumberFormatStyle.VENEZUELAN, 2)
        )
    }

    @Test
    fun `convert USDT to VES, BTC to USD and compute BCV-USDT spread accurately`() {
        val usdtToVes = CurrencyConverter.convert(
            amount = BigDecimal("10.00"),
            from = Currency.USDT,
            to = Currency.VES,
            rates = sampleRates
        ) as ConversionResult.Success
        assertEquals(BigDecimal("5018.20"), usdtToVes.amount.setScale(2, RoundingMode.HALF_UP))

        val btcToUsd = CurrencyConverter.convert(
            amount = BigDecimal("0.5"),
            from = Currency.BTC,
            to = Currency.USD,
            rates = sampleRates
        ) as ConversionResult.Success
        assertEquals(BigDecimal("48000.00"), btcToUsd.amount.setScale(2, RoundingMode.HALF_UP))

        // (501.82 - 456.20) / 456.20 * 100 = 10.00%
        assertEquals(BigDecimal("10.00"), sampleRates.bcvUsdtSpreadPercent.setScale(2, RoundingMode.HALF_UP))
        assertEquals(BigDecimal("45.62"), sampleRates.bcvUsdtDiffVes.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `convert cross currency EUR to VES and COP to USD accurately`() {
        val eurToVes = CurrencyConverter.convert(
            amount = BigDecimal("10.00"),
            from = Currency.EUR,
            to = Currency.VES,
            rates = sampleRates
        ) as ConversionResult.Success
        // 10 / 0.92 * 456.20 = 4958.695652... -> 4958.70
        assertEquals(BigDecimal("4958.70"), eurToVes.amount.setScale(2, RoundingMode.HALF_UP))

        val copToUsd = CurrencyConverter.convert(
            amount = BigDecimal("38650"),
            from = Currency.COP,
            to = Currency.USD,
            rates = sampleRates
        ) as ConversionResult.Success
        assertEquals(BigDecimal("10.00"), copToUsd.amount.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `invalid zero rate returns Failure without crashing`() {
        val brokenRates = sampleRates.copy(usdToVes = BigDecimal.ZERO)
        val result = CurrencyConverter.convert(BigDecimal("10"), Currency.USD, Currency.VES, brokenRates)
        assertTrue(result is ConversionResult.Failure)
    }

    @Test
    fun `unavailable offline state contains zero dummy values and never fakes conversion`() {
        val unavailable = ExchangeRates.unavailable()
        assertTrue(!unavailable.hasRealRates)
        assertEquals(BigDecimal.ZERO, unavailable.usdToVes)
        assertEquals(BigDecimal.ZERO, unavailable.usdtToVes)
        val result = CurrencyConverter.convert(BigDecimal("10"), Currency.USD, Currency.VES, unavailable)
        assertTrue(result is ConversionResult.Failure)
    }

    @Test
    fun `format numbers in Venezuelan and International styles with HALF_UP rounding`() {
        val value = BigDecimal("1234.565")
        assertEquals("1.234,57", MoneyFormatter.formatNumber(value, NumberFormatStyle.VENEZUELAN, 2))
        assertEquals("1,234.57", MoneyFormatter.formatNumber(value, NumberFormatStyle.INTERNATIONAL, 2))
        assertEquals("1.235", MoneyFormatter.formatNumber(value, NumberFormatStyle.VENEZUELAN, 0))
    }

    @Test
    fun `parseAmount handles valid and malformed numeric formats safely`() {
        val veValid = MoneyFormatter.parseAmount("1.250,50", NumberFormatStyle.VENEZUELAN)
        assertEquals(ParseAmountResult.Valid(BigDecimal("1250.50")), veValid)

        val intlValid = MoneyFormatter.parseAmount("1,250.50", NumberFormatStyle.INTERNATIONAL)
        assertEquals(ParseAmountResult.Valid(BigDecimal("1250.50")), intlValid)

        assertEquals(ParseAmountResult.Empty, MoneyFormatter.parseAmount("   ", NumberFormatStyle.VENEZUELAN))
        assertTrue(MoneyFormatter.parseAmount("-5,00", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
        assertTrue(MoneyFormatter.parseAmount("12,,34", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
        assertTrue(MoneyFormatter.parseAmount("1.23,45", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
        assertTrue(MoneyFormatter.parseAmount("12abc", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
    }

    @Test
    fun `change calculator computes change due, shortage, exact payment and mixed currency`() {
        // 10.00 - 8.50 = 1.50 USD change
        val due = ChangeCalculator.calculate(
            total = BigDecimal("8.50"),
            totalCurrency = Currency.USD,
            received = BigDecimal("10.00"),
            receivedCurrency = Currency.USD,
            rates = sampleRates
        ) as ChangeCalculationResult.ChangeDue
        assertEquals(BigDecimal("1.50"), due.changeInTotalCurrency)
        assertEquals(BigDecimal("684.30"), due.changeInVes)

        // Insufficient: total 10.00, received 7.50 -> missing 2.50 USD
        val shortage = ChangeCalculator.calculate(
            total = BigDecimal("10.00"),
            totalCurrency = Currency.USD,
            received = BigDecimal("7.50"),
            receivedCurrency = Currency.USD,
            rates = sampleRates
        ) as ChangeCalculationResult.Insufficient
        assertEquals(BigDecimal("2.50"), shortage.missingInTotalCurrency)

        // Exact payment
        val exact = ChangeCalculator.calculate(
            total = BigDecimal("20.00"),
            totalCurrency = Currency.USD,
            received = BigDecimal("20.00"),
            receivedCurrency = Currency.USD,
            rates = sampleRates
        )
        assertTrue(exact is ChangeCalculationResult.Exact)

        // Mixed currency: total 10.00 USD, paid 5018.20 Bs (= 11.00 USD) -> 1.00 USD change
        val mixed = ChangeCalculator.calculate(
            total = BigDecimal("10.00"),
            totalCurrency = Currency.USD,
            received = BigDecimal("5018.20"),
            receivedCurrency = Currency.VES,
            rates = sampleRates
        ) as ChangeCalculationResult.ChangeDue
        assertEquals(BigDecimal("1.00"), mixed.changeInTotalCurrency)
    }

    @Test
    fun `OCR price parser recognizes required Venezuelan supermarket formats including USDT and BTC`() {
        val usdSymbol = OcrPriceParser.parse("Harina Pan $ 12,99")
        assertNotNull(usdSymbol.primary)
        assertEquals(BigDecimal("12.99"), usdSymbol.primary?.amount)
        assertEquals(Currency.USD, usdSymbol.primary?.currency)

        val usdSuffix = OcrPriceParser.parse("PRECIO 12.99 USD")
        assertEquals(BigDecimal("12.99"), usdSuffix.primary?.amount)
        assertEquals(Currency.USD, usdSuffix.primary?.currency)

        val usdtSuffix = OcrPriceParser.parse("P2P 45,00 USDT")
        assertEquals(BigDecimal("45.00"), usdtSuffix.primary?.amount)
        assertEquals(Currency.USDT, usdtSuffix.primary?.currency)

        val btcToken = OcrPriceParser.parse("0.005 BTC")
        assertEquals(BigDecimal("0.005"), btcToken.primary?.amount)
        assertEquals(Currency.BTC, btcToken.primary?.currency)

        val usDollar = OcrPriceParser.parse("Oferta US$ 8.50")
        assertEquals(BigDecimal("8.50"), usDollar.primary?.amount)
        assertEquals(Currency.USD, usDollar.primary?.currency)

        val bsFormat = OcrPriceParser.parse("Bs. 1.250,50")
        assertEquals(BigDecimal("1250.50"), bsFormat.primary?.amount)
        assertEquals(Currency.VES, bsFormat.primary?.currency)

        val barePrice = OcrPriceParser.parse("12,99")
        assertEquals(BigDecimal("12.99"), barePrice.primary?.amount)
        assertNull(barePrice.primary?.currency)
    }

    @Test
    fun `share formatter builds clean WhatsApp change text`() {
        val result = ChangeCalculator.calculate(
            total = BigDecimal("8.50"),
            totalCurrency = Currency.USD,
            received = BigDecimal("10.00"),
            receivedCurrency = Currency.USD,
            rates = sampleRates
        )
        val text = ShareTextFormatter.formatChangeResult(
            result = result,
            rates = sampleRates,
            style = NumberFormatStyle.VENEZUELAN,
            decimals = 2
        )
        assertTrue(text.contains("Kambio"))
        assertTrue(text.contains("Total: 8,50 USD"))
        assertTrue(text.contains("Recibido: 10,00 USD"))
        assertTrue(text.contains("Vuelto: 1,50 USD"))
        assertTrue(text.contains("Tasa usada: 456,20 Bs/USD"))
    }

    @Test
    fun `rate change detector flags real currency movements with accurate variation percent`() {
        val baseline = RateAlertBaseline(
            bcv = BigDecimal("100.00"),
            usdt = BigDecimal("110.00"),
            eur = BigDecimal("108.00"),
            btc = BigDecimal("96000.00")
        )
        val updated = sampleRates.copy(
            usdToVes = BigDecimal("101.50"),   // +1.50% (+1.50 Bs)
            usdtToVes = BigDecimal("108.90"),  // -1.00% (-1.10 Bs)
            usdToEur = BigDecimal("0.9259"),   // EUR ~109.62 Bs
            btcToUsd = BigDecimal("96010.00")  // +0.01% (below 0.5% BTC noise threshold)
        )
        val changes = RateChangeDetector.detectChanges(baseline, updated)
        val bcvChange = changes.firstOrNull { it.asset == com.example.domain.model.MarketRateAsset.BCV }
        val usdtChange = changes.firstOrNull { it.asset == com.example.domain.model.MarketRateAsset.USDT }
        val btcChange = changes.firstOrNull { it.asset == com.example.domain.model.MarketRateAsset.BTC }

        assertNotNull(bcvChange)
        assertTrue(bcvChange!!.isUp)
        assertEquals(BigDecimal("1.50"), bcvChange.deltaPercent)
        assertEquals(BigDecimal("1.50"), bcvChange.deltaValue)

        assertNotNull(usdtChange)
        assertTrue(!usdtChange!!.isUp)
        assertEquals(BigDecimal("-1.00"), usdtChange.deltaPercent)
        assertEquals(BigDecimal("-1.10"), usdtChange.deltaValue)

        assertNull(btcChange)
    }

    @Test
    fun `rate change detector filters strictly by enabled currencies BCV USDT and Euro`() {
        val baseline = RateAlertBaseline(
            bcv = BigDecimal("100.00"),
            usdt = BigDecimal("110.00"),
            eur = BigDecimal("108.00"),
            btc = BigDecimal("90000.00")
        )
        val updated = sampleRates.copy(
            usdToVes = BigDecimal("102.00"),   // +2.00%
            usdtToVes = BigDecimal("113.30"),  // +3.00%
            usdToEur = BigDecimal("0.90"),     // EUR = 113.33 Bs (+4.94%)
            btcToUsd = BigDecimal("95000.00")  // +5.56%
        )
        val onlyBcvAndEur = RateChangeDetector.detectChanges(
            baseline = baseline,
            current = updated,
            enabledAssets = setOf(
                com.example.domain.model.MarketRateAsset.BCV,
                com.example.domain.model.MarketRateAsset.EUR
            )
        )
        val detectedAssets = onlyBcvAndEur.map { it.asset }.toSet()
        assertEquals(
            setOf(
                com.example.domain.model.MarketRateAsset.BCV,
                com.example.domain.model.MarketRateAsset.EUR
            ),
            detectedAssets
        )
    }

    @Test
    fun `push payload parser handles single asset and multi-currency FCM messages cleanly`() {
        val baseline = RateAlertBaseline(
            bcv = BigDecimal("58.00"),
            usdt = BigDecimal("64.00"),
            eur = BigDecimal("62.50")
        )
        val singleEuro = RateChangeDetector.parsePushPayload(
            data = mapOf(
                "asset" to "EUR",
                "rate" to "63.75",
                "previous" to "62.50"
            ),
            baseline = baseline
        )
        assertEquals(1, singleEuro.size)
        assertEquals(com.example.domain.model.MarketRateAsset.EUR, singleEuro.first().asset)
        assertEquals(BigDecimal("1.25"), singleEuro.first().deltaValue)
        assertEquals(BigDecimal("2.00"), singleEuro.first().deltaPercent)

        val multiSnapshot = RateChangeDetector.parsePushPayload(
            data = mapOf(
                "bcv" to "58.58",
                "usdt" to "63.36",
                "eur" to "62.50" // unchanged
            ),
            baseline = baseline,
            enabledAssets = setOf(
                com.example.domain.model.MarketRateAsset.BCV,
                com.example.domain.model.MarketRateAsset.USDT,
                com.example.domain.model.MarketRateAsset.EUR
            )
        )
        assertEquals(2, multiSnapshot.size)
        assertTrue(multiSnapshot.any { it.asset == com.example.domain.model.MarketRateAsset.BCV && it.isUp })
        assertTrue(multiSnapshot.any { it.asset == com.example.domain.model.MarketRateAsset.USDT && !it.isUp })
    }

    @Test
    fun `rate change detector never emits 0_0 percent noise alerts on high VES rates`() {
        val baseline = RateAlertBaseline(
            bcv = BigDecimal("950.65"),
            usdt = BigDecimal("1109.95"),
            eur = BigDecimal("1008.00"),
            btc = BigDecimal("95200")
        )
        // Tiny 0.01–0.40 Bs wobbles (< 0.05% -> rounds to 0,0%) MUST be completely ignored
        val tinyNoise = sampleRates.copy(
            usdToVes = BigDecimal("950.66"),     // +0.01 Bs = +0.001% -> 0,0%
            usdtToVes = BigDecimal("1110.20"),   // +0.25 Bs = +0.02% -> 0,0%
            usdToEur = BigDecimal("0.9431"),     // EUR ~1008.01 Bs -> 0,0%
            btcToUsd = BigDecimal("95250.00")    // +0.05% (< 0.50% BTC threshold)
        )
        assertTrue(RateChangeDetector.detectChanges(baseline, tinyNoise).isEmpty())

        // Push payload with 0.0% variation must also be suppressed
        val zeroPush = RateChangeDetector.parsePushPayload(
            data = mapOf("asset" to "BCV", "rate" to "950.66", "previous" to "950.65"),
            baseline = baseline
        )
        assertTrue(zeroPush.isEmpty())

        // Real visible non-zero variation (+0.06% -> displays as +0,1%) MUST notify
        val realMove = sampleRates.copy(
            usdToVes = BigDecimal("951.25"),     // +0.60 Bs = +0.06% -> +0,1%
            usdtToVes = BigDecimal("1108.50"),   // -1.45 Bs = -0.13% -> -0,1%
            usdToEur = BigDecimal("0.9437"),
            btcToUsd = BigDecimal("95200.00")
        )
        val detected = RateChangeDetector.detectChanges(
            baseline = baseline,
            current = realMove,
            enabledAssets = setOf(
                com.example.domain.model.MarketRateAsset.BCV,
                com.example.domain.model.MarketRateAsset.USDT
            )
        )
        assertEquals(2, detected.size)
        assertTrue(detected.all { it.deltaPercent.abs().setScale(1, java.math.RoundingMode.HALF_UP) > BigDecimal.ZERO })
    }
}
