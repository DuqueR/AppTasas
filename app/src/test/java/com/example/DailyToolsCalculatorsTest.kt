package com.example

import com.example.domain.BillParticipantInput
import com.example.domain.BillSplitResult
import com.example.domain.BillSplitterCalculator
import com.example.domain.MixedPaymentCalculator
import com.example.domain.MixedPaymentResult
import com.example.domain.MixedRateOption
import com.example.domain.TargetAlertDirection
import com.example.domain.TargetPriceAlert
import com.example.domain.TargetPriceAlertEvaluator
import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.RateSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class DailyToolsCalculatorsTest {

    private val sampleRates = ExchangeRates(
        usdToVes = BigDecimal("50.00"),
        usdtToVes = BigDecimal("60.00"),
        usdToEur = BigDecimal("0.92"),
        usdToCop = BigDecimal("4000.00"),
        btcToUsd = BigDecimal("95000.00"),
        sourceName = "BCV · Test",
        sourceType = RateSourceType.AUTOMATIC_PUBLIC,
        updatedAtEpochMillis = 1798308000000L
    )

    private fun alert(
        id: Long = 1L,
        asset: MarketRateAsset = MarketRateAsset.USDT,
        direction: TargetAlertDirection = TargetAlertDirection.ABOVE_OR_EQUAL,
        target: String = "60.00",
        isActive: Boolean = true,
        wasInside: Boolean = false,
        lastTriggeredPrice: BigDecimal? = null
    ) = TargetPriceAlert(
        id = id,
        asset = asset,
        direction = direction,
        targetPrice = BigDecimal(target),
        note = "Test",
        isActive = isActive,
        wasInsideTargetZone = wasInside,
        lastTriggeredPrice = lastTriggeredPrice,
        lastTriggeredAtMillis = if (lastTriggeredPrice != null) 1000L else null,
        createdAtMillis = 500L
    )

    @Test
    fun `target alert triggers when crossing above threshold and suppresses duplicate at same price`() {
        val initial = alert(direction = TargetAlertDirection.ABOVE_OR_EQUAL, target = "60.00")

        val firstEval = TargetPriceAlertEvaluator.evaluate(listOf(initial), sampleRates, nowMillis = 2000L)
        assertEquals(1, firstEval.triggered.size)
        assertEquals(BigDecimal("60.00"), firstEval.triggered.first().currentPrice)
        assertTrue(firstEval.updatedAlerts.first().wasInsideTargetZone)

        // Same rate again -> should NOT spam duplicate notification
        val secondEval = TargetPriceAlertEvaluator.evaluate(firstEval.updatedAlerts, sampleRates, nowMillis = 3000L)
        assertTrue(secondEval.triggered.isEmpty())
        assertTrue(secondEval.updatedAlerts.isEmpty())
    }

    @Test
    fun `target alert re-arms automatically when price leaves zone and triggers again on re-entry`() {
        val triggeredAlready = alert(
            direction = TargetAlertDirection.ABOVE_OR_EQUAL,
            target = "60.00",
            wasInside = true,
            lastTriggeredPrice = BigDecimal("60.00")
        )

        // Price drops below target -> leaves zone, re-arms without notifying
        val lowerRates = sampleRates.copy(usdtToVes = BigDecimal("58.50"))
        val leaveEval = TargetPriceAlertEvaluator.evaluate(listOf(triggeredAlready), lowerRates, nowMillis = 4000L)
        assertTrue(leaveEval.triggered.isEmpty())
        assertEquals(1, leaveEval.updatedAlerts.size)
        assertFalse(leaveEval.updatedAlerts.first().wasInsideTargetZone)

        // Price crosses back to 60.00 -> notifies again because alert stayed active
        val reEnterEval = TargetPriceAlertEvaluator.evaluate(leaveEval.updatedAlerts, sampleRates, nowMillis = 5000L)
        assertEquals(1, reEnterEval.triggered.size)
        assertTrue(reEnterEval.updatedAlerts.first().wasInsideTargetZone)
    }

    @Test
    fun `target alert supports BELOW_OR_EQUAL and ignores paused alerts`() {
        val activeBelow = alert(
            id = 10L,
            asset = MarketRateAsset.BCV,
            direction = TargetAlertDirection.BELOW_OR_EQUAL,
            target = "51.00",
            isActive = true
        )
        val pausedBelow = alert(
            id = 11L,
            asset = MarketRateAsset.BCV,
            direction = TargetAlertDirection.BELOW_OR_EQUAL,
            target = "55.00",
            isActive = false
        )

        val eval = TargetPriceAlertEvaluator.evaluate(listOf(activeBelow, pausedBelow), sampleRates, nowMillis = 6000L)
        assertEquals(1, eval.triggered.size)
        assertEquals(10L, eval.triggered.first().alert.id)
    }

    @Test
    fun `mixed payment calculates exact remaining Bs using BCV and USDT rates`() {
        // Total = $35, paid $20 cash, 0 Bs -> remaining $15 = 750 Bs at BCV (50 Bs/$)
        val bcvRes = MixedPaymentCalculator.calculate(
            totalAmount = BigDecimal("35.00"),
            totalCurrency = Currency.USD,
            usdCashPaid = BigDecimal("20.00"),
            vesPaid = BigDecimal.ZERO,
            rateOption = MixedRateOption.BCV,
            rates = sampleRates
        )
        assertTrue(bcvRes is MixedPaymentResult.RemainingDue)
        bcvRes as MixedPaymentResult.RemainingDue
        assertEquals(BigDecimal("750.00"), bcvRes.remainingVes)
        assertEquals(BigDecimal("15.00"), bcvRes.remainingUsdRef.setScale(2, RoundingMode.HALF_UP))

        // Same purchase using USDT rate (60 Bs/$) with 300 Bs already paid via Pago Móvil -> remaining 600 Bs ($10)
        val usdtRes = MixedPaymentCalculator.calculate(
            totalAmount = BigDecimal("35.00"),
            totalCurrency = Currency.USD,
            usdCashPaid = BigDecimal("20.00"),
            vesPaid = BigDecimal("300.00"),
            rateOption = MixedRateOption.USDT,
            rates = sampleRates
        )
        assertTrue(usdtRes is MixedPaymentResult.RemainingDue)
        usdtRes as MixedPaymentResult.RemainingDue
        assertEquals(BigDecimal("600.00"), usdtRes.remainingVes)
        assertEquals(BigDecimal("10.00"), usdtRes.remainingUsdRef.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `mixed payment detects exact payment and overpaid change`() {
        // Total = $35 at 50 Bs/$ = 1750 Bs. Paid $20 (1000 Bs) + 750 Bs = Exact
        val exact = MixedPaymentCalculator.calculate(
            totalAmount = BigDecimal("35.00"),
            totalCurrency = Currency.USD,
            usdCashPaid = BigDecimal("20.00"),
            vesPaid = BigDecimal("750.00"),
            rateOption = MixedRateOption.BCV,
            rates = sampleRates
        )
        assertTrue(exact is MixedPaymentResult.Exact)

        // Paid $20 (1000 Bs) + 1000 Bs = 2000 Bs -> 250 Bs ($5) change
        val overpaid = MixedPaymentCalculator.calculate(
            totalAmount = BigDecimal("35.00"),
            totalCurrency = Currency.USD,
            usdCashPaid = BigDecimal("20.00"),
            vesPaid = BigDecimal("1000.00"),
            rateOption = MixedRateOption.BCV,
            rates = sampleRates
        )
        assertTrue(overpaid is MixedPaymentResult.Overpaid)
        overpaid as MixedPaymentResult.Overpaid
        assertEquals(BigDecimal("250.00"), overpaid.changeVes)
        assertEquals(BigDecimal("5.00"), overpaid.changeUsdRef.setScale(2, RoundingMode.HALF_UP))
    }

    @Test
    fun `bill splitter computes equal split with tip and mixed currency participant balances`() {
        // Bill $100 + 10% tip = $110 (5500 Bs at 50 Bs/$) split among 4 people = $27.50 (1375 Bs) each
        val p1 = BillParticipantInput(1, "Ana")
        val p2 = BillParticipantInput(2, "Luis")
        val p3 = BillParticipantInput(3, "Carlos")
        val p4 = BillParticipantInput(4, "Sofía")

        val result = BillSplitterCalculator.calculate(
            billAmount = BigDecimal("100.00"),
            billCurrency = Currency.USD,
            tipPercent = 10,
            peopleCount = 4,
            rateOption = MixedRateOption.BCV,
            rates = sampleRates,
            participants = listOf(
                Triple(p1, BigDecimal("40.00"), Currency.USD),     // 2000 Bs -> +625 Bs (+$12.50)
                Triple(p2, BigDecimal("1375.00"), Currency.VES),   // 1375 Bs -> 0 Bs (Exact)
                Triple(p3, BigDecimal("10.00"), Currency.USD),     // 500 Bs -> -875 Bs (-$17.50)
                Triple(p4, BigDecimal("0.00"), Currency.VES)       // 0 Bs -> -1375 Bs (-$27.50)
            )
        )

        assertTrue(result is BillSplitResult.Calculated)
        result as BillSplitResult.Calculated
        assertEquals(BigDecimal("110.00"), result.grandTotalUsd.setScale(2, RoundingMode.HALF_UP))
        assertEquals(BigDecimal("5500.00"), result.grandTotalVes)
        assertEquals(BigDecimal("27.50"), result.perPersonUsd.setScale(2, RoundingMode.HALF_UP))
        assertEquals(BigDecimal("1375.00"), result.perPersonVes)

        // Collected = 2000 + 1375 + 500 + 0 = 3875 Bs -> Remaining = 1625 Bs ($32.50)
        assertEquals(BigDecimal("3875.00"), result.collectedVes)
        assertEquals(BigDecimal("1625.00"), result.remainingToCollectVes)

        val ana = result.participantBalances[0]
        val luis = result.participantBalances[1]
        val carlos = result.participantBalances[2]
        assertEquals(BigDecimal("625.00"), ana.netVes)
        assertEquals(BigDecimal("0.00"), luis.netVes)
        assertEquals(BigDecimal("-875.00"), carlos.netVes)
    }
}
