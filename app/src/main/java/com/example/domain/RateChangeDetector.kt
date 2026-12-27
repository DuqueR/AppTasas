package com.example.domain

import com.example.domain.model.ExchangeRates
import com.example.domain.model.MarketRateAsset
import java.math.BigDecimal
import java.math.RoundingMode

data class RateAlertBaseline(
    val bcv: BigDecimal = BigDecimal.ZERO,
    val usdt: BigDecimal = BigDecimal.ZERO,
    val eur: BigDecimal = BigDecimal.ZERO,
    val btc: BigDecimal = BigDecimal.ZERO
) {
    val hasAnyBaseline: Boolean
        get() = bcv > BigDecimal.ZERO || usdt > BigDecimal.ZERO || eur > BigDecimal.ZERO || btc > BigDecimal.ZERO
}

data class CurrencyPriceChange(
    val asset: MarketRateAsset,
    val previousValue: BigDecimal,
    val currentValue: BigDecimal,
    val deltaValue: BigDecimal,
    val deltaPercent: BigDecimal
) {
    val isUp: Boolean get() = deltaValue >= BigDecimal.ZERO
}

/**
 * Pure domain detector for meaningful real-world price movements across BCV, USDT, EUR, and BTC.
 * Ignores sub-cent floating noise while catching every genuine market update and computing exact variation.
 */
object RateChangeDetector {

    private val FIAT_MIN_PERCENT = BigDecimal("0.05")
    private val FIAT_MIN_ABS_VES = BigDecimal("0.01")
    private val BTC_MIN_PERCENT = BigDecimal("0.50")

    fun detectChanges(
        baseline: RateAlertBaseline,
        current: ExchangeRates
    ): List<CurrencyPriceChange> {
        if (!current.hasRealRates) return emptyList()

        val changes = mutableListOf<CurrencyPriceChange>()
        checkAsset(MarketRateAsset.BCV, baseline.bcv, current.usdToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        checkAsset(MarketRateAsset.USDT, baseline.usdt, current.usdtToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        checkAsset(MarketRateAsset.EUR, baseline.eur, current.eurToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        checkAsset(MarketRateAsset.BTC, baseline.btc, current.btcToUsd, BTC_MIN_PERCENT, BigDecimal("50"))?.let(changes::add)
        return changes
    }

    private fun checkAsset(
        asset: MarketRateAsset,
        previous: BigDecimal,
        current: BigDecimal,
        minPercent: BigDecimal,
        minAbsDelta: BigDecimal
    ): CurrencyPriceChange? {
        if (previous <= BigDecimal.ZERO || current <= BigDecimal.ZERO) return null
        val diff = current.subtract(previous)
        val absDiff = diff.abs()
        val pct = diff
            .multiply(BigDecimal("100"))
            .divide(previous, 2, RoundingMode.HALF_UP)

        val absPct = pct.abs()
        if (absPct < minPercent && absDiff < minAbsDelta) return null
        if (absPct < minPercent && asset == MarketRateAsset.BTC) return null

        return CurrencyPriceChange(
            asset = asset,
            previousValue = previous,
            currentValue = current,
            deltaValue = diff.setScale(if (asset == MarketRateAsset.BTC) 0 else 2, RoundingMode.HALF_UP),
            deltaPercent = pct
        )
    }
}
