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

    fun valueFor(asset: MarketRateAsset): BigDecimal = when (asset) {
        MarketRateAsset.BCV -> bcv
        MarketRateAsset.USDT -> usdt
        MarketRateAsset.EUR -> eur
        MarketRateAsset.BTC -> btc
    }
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
 * Supports per-currency filtering and structured FCM push data payload parsing.
 */
object RateChangeDetector {

    private val FIAT_MIN_PERCENT = BigDecimal("0.05")
    private val BTC_MIN_PERCENT = BigDecimal("0.50")

    fun detectChanges(
        baseline: RateAlertBaseline,
        current: ExchangeRates,
        enabledAssets: Set<MarketRateAsset> = MarketRateAsset.entries.toSet()
    ): List<CurrencyPriceChange> {
        if (!current.hasRealRates || enabledAssets.isEmpty()) return emptyList()

        val changes = mutableListOf<CurrencyPriceChange>()
        if (MarketRateAsset.BCV in enabledAssets) {
            checkAsset(MarketRateAsset.BCV, baseline.bcv, current.usdToVes, FIAT_MIN_PERCENT)?.let(changes::add)
        }
        if (MarketRateAsset.USDT in enabledAssets) {
            checkAsset(MarketRateAsset.USDT, baseline.usdt, current.usdtToVes, FIAT_MIN_PERCENT)?.let(changes::add)
        }
        if (MarketRateAsset.EUR in enabledAssets) {
            checkAsset(MarketRateAsset.EUR, baseline.eur, current.eurToVes, FIAT_MIN_PERCENT)?.let(changes::add)
        }
        if (MarketRateAsset.BTC in enabledAssets) {
            checkAsset(MarketRateAsset.BTC, baseline.btc, current.btcToUsd, BTC_MIN_PERCENT)?.let(changes::add)
        }
        return changes
    }

    /**
     * Parses structured FCM push data payloads into validated [CurrencyPriceChange] items.
     * Supports:
     * 1) Single-asset payload: { "asset": "BCV"|"USDT"|"EUR"|"BTC", "rate": "58.90", "previous": "58.40" (optional), "delta_percent": "0.86" (optional) }
     * 2) Multi-asset snapshot payload: { "bcv": "58.90", "usdt": "64.80", "eur": "63.20" } compared against [baseline].
     */
    fun parsePushPayload(
        data: Map<String, String>,
        baseline: RateAlertBaseline,
        enabledAssets: Set<MarketRateAsset> = setOf(MarketRateAsset.BCV, MarketRateAsset.USDT, MarketRateAsset.EUR)
    ): List<CurrencyPriceChange> {
        if (data.isEmpty() || enabledAssets.isEmpty()) return emptyList()

        // 1. Single-asset push format
        val assetCode = data["asset"] ?: data["currency"] ?: data["divisa"]
        if (!assetCode.isNullOrBlank()) {
            val asset = parseAsset(assetCode) ?: return emptyList()
            if (asset !in enabledAssets) return emptyList()

            val currentVal = parsePositiveDecimal(data["rate"] ?: data["value"] ?: data["current"]) ?: return emptyList()
            val explicitPrevious = parsePositiveDecimal(data["previous"] ?: data["prev"] ?: data["old_rate"])
            val previousVal = explicitPrevious ?: baseline.valueFor(asset).takeIf { it > BigDecimal.ZERO }

            val scale = displayScale(asset)
            val roundedCurrent = currentVal.setScale(scale, RoundingMode.HALF_UP)
            if (previousVal != null && previousVal > BigDecimal.ZERO) {
                val roundedPrevious = previousVal.setScale(scale, RoundingMode.HALF_UP)
                if (roundedPrevious <= BigDecimal.ZERO) return emptyList()
                val diff = roundedCurrent.subtract(roundedPrevious)
                val pct = parseSignedDecimal(data["delta_percent"] ?: data["variation"])
                    ?: diff.multiply(BigDecimal("100")).divide(roundedPrevious, 2, RoundingMode.HALF_UP)
                if (diff.compareTo(BigDecimal.ZERO) == 0 || !hasVisiblePercentChange(pct)) {
                    return emptyList()
                }
                return listOf(
                    CurrencyPriceChange(
                        asset = asset,
                        previousValue = roundedPrevious,
                        currentValue = roundedCurrent,
                        deltaValue = diff.setScale(scale, RoundingMode.HALF_UP),
                        deltaPercent = pct.setScale(2, RoundingMode.HALF_UP)
                    )
                )
            }

            // First-time push without baseline: only notify if explicit non-zero variation was sent
            val explicitPct = parseSignedDecimal(data["delta_percent"] ?: data["variation"]) ?: return emptyList()
            if (!hasVisiblePercentChange(explicitPct)) return emptyList()
            val approxDiff = roundedCurrent.multiply(explicitPct).divide(BigDecimal("100"), scale, RoundingMode.HALF_UP)
            if (approxDiff.compareTo(BigDecimal.ZERO) == 0) return emptyList()
            return listOf(
                CurrencyPriceChange(
                    asset = asset,
                    previousValue = roundedCurrent.subtract(approxDiff),
                    currentValue = roundedCurrent,
                    deltaValue = approxDiff.setScale(scale, RoundingMode.HALF_UP),
                    deltaPercent = explicitPct.setScale(2, RoundingMode.HALF_UP)
                )
            )
        }

        // 2. Multi-asset snapshot push format (bcv, usdt, eur, btc)
        val changes = mutableListOf<CurrencyPriceChange>()
        val keyMap = mapOf(
            MarketRateAsset.BCV to (data["bcv"] ?: data["usd_bcv"]),
            MarketRateAsset.USDT to (data["usdt"] ?: data["paralelo"]),
            MarketRateAsset.EUR to (data["eur"] ?: data["euro"]),
            MarketRateAsset.BTC to data["btc"]
        )
        keyMap.forEach { (asset, rawVal) ->
            if (asset !in enabledAssets) return@forEach
            val parsed = parsePositiveDecimal(rawVal) ?: return@forEach
            val prev = baseline.valueFor(asset)
            if (prev > BigDecimal.ZERO) {
                val minPct = if (asset == MarketRateAsset.BTC) BTC_MIN_PERCENT else FIAT_MIN_PERCENT
                checkAsset(asset, prev, parsed, minPct)?.let(changes::add)
            }
        }
        return changes
    }

    fun parseAsset(raw: String?): MarketRateAsset? {
        val normalized = raw?.trim()?.uppercase() ?: return null
        return when (normalized) {
            "BCV", "USD", "USD_BCV", "OFICIAL" -> MarketRateAsset.BCV
            "USDT", "PARALELO", "P2P" -> MarketRateAsset.USDT
            "EUR", "EURO", "EUR_BCV" -> MarketRateAsset.EUR
            "BTC", "BITCOIN" -> MarketRateAsset.BTC
            else -> null
        }
    }

    private fun displayScale(asset: MarketRateAsset): Int =
        if (asset == MarketRateAsset.BTC) 0 else 2

    /**
     * Notifications display percentage rounded to 1 decimal place (e.g., +0,1%).
     * Requiring the 1-decimal absolute percentage to be > 0 guarantees we never
     * spam users with "+0,0%" or "-0,0%" alerts.
     */
    private fun hasVisiblePercentChange(percent: BigDecimal): Boolean {
        return percent.abs().setScale(1, RoundingMode.HALF_UP) > BigDecimal.ZERO
    }

    private fun parsePositiveDecimal(raw: String?): BigDecimal? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim().replace(",", ".")
        return normalized.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    }

    private fun parseSignedDecimal(raw: String?): BigDecimal? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim().replace("%", "").replace(",", ".")
        return normalized.toBigDecimalOrNull()
    }

    private fun checkAsset(
        asset: MarketRateAsset,
        previous: BigDecimal,
        current: BigDecimal,
        minPercent: BigDecimal
    ): CurrencyPriceChange? {
        if (previous <= BigDecimal.ZERO || current <= BigDecimal.ZERO) return null
        val scale = displayScale(asset)
        val roundedPrevious = previous.setScale(scale, RoundingMode.HALF_UP)
        val roundedCurrent = current.setScale(scale, RoundingMode.HALF_UP)
        if (roundedPrevious <= BigDecimal.ZERO || roundedCurrent <= BigDecimal.ZERO) return null

        val diff = roundedCurrent.subtract(roundedPrevious)
        if (diff.compareTo(BigDecimal.ZERO) == 0) return null

        val pct = diff
            .multiply(BigDecimal("100"))
            .divide(roundedPrevious, 2, RoundingMode.HALF_UP)

        val absPct = pct.abs()
        if (!hasVisiblePercentChange(pct) || absPct < minPercent) return null

        return CurrencyPriceChange(
            asset = asset,
            previousValue = roundedPrevious,
            currentValue = roundedCurrent,
            deltaValue = diff,
            deltaPercent = pct
        )
    }
}
