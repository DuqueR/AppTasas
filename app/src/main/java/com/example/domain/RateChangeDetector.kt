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
    private val FIAT_MIN_ABS_VES = BigDecimal("0.01")
    private val BTC_MIN_PERCENT = BigDecimal("0.50")

    fun detectChanges(
        baseline: RateAlertBaseline,
        current: ExchangeRates,
        enabledAssets: Set<MarketRateAsset> = MarketRateAsset.entries.toSet()
    ): List<CurrencyPriceChange> {
        if (!current.hasRealRates || enabledAssets.isEmpty()) return emptyList()

        val changes = mutableListOf<CurrencyPriceChange>()
        if (MarketRateAsset.BCV in enabledAssets) {
            checkAsset(MarketRateAsset.BCV, baseline.bcv, current.usdToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        }
        if (MarketRateAsset.USDT in enabledAssets) {
            checkAsset(MarketRateAsset.USDT, baseline.usdt, current.usdtToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        }
        if (MarketRateAsset.EUR in enabledAssets) {
            checkAsset(MarketRateAsset.EUR, baseline.eur, current.eurToVes, FIAT_MIN_PERCENT, FIAT_MIN_ABS_VES)?.let(changes::add)
        }
        if (MarketRateAsset.BTC in enabledAssets) {
            checkAsset(MarketRateAsset.BTC, baseline.btc, current.btcToUsd, BTC_MIN_PERCENT, BigDecimal("50"))?.let(changes::add)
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

            val scale = if (asset == MarketRateAsset.BTC) 0 else 2
            if (previousVal != null && previousVal > BigDecimal.ZERO) {
                val diff = currentVal.subtract(previousVal)
                val pct = parseSignedDecimal(data["delta_percent"] ?: data["variation"])
                    ?: diff.multiply(BigDecimal("100")).divide(previousVal, 2, RoundingMode.HALF_UP)
                return listOf(
                    CurrencyPriceChange(
                        asset = asset,
                        previousValue = previousVal,
                        currentValue = currentVal,
                        deltaValue = diff.setScale(scale, RoundingMode.HALF_UP),
                        deltaPercent = pct.setScale(2, RoundingMode.HALF_UP)
                    )
                )
            }

            // First-time push without baseline: derive delta from delta_percent if provided
            val explicitPct = parseSignedDecimal(data["delta_percent"] ?: data["variation"]) ?: BigDecimal.ZERO
            val approxDiff = if (explicitPct.compareTo(BigDecimal.ZERO) != 0) {
                currentVal.multiply(explicitPct).divide(BigDecimal("100"), scale, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            return listOf(
                CurrencyPriceChange(
                    asset = asset,
                    previousValue = currentVal.subtract(approxDiff),
                    currentValue = currentVal,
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
                val minAbs = if (asset == MarketRateAsset.BTC) BigDecimal("50") else FIAT_MIN_ABS_VES
                checkAsset(asset, prev, parsed, minPct, minAbs)?.let(changes::add)
            } else {
                changes.add(
                    CurrencyPriceChange(
                        asset = asset,
                        previousValue = parsed,
                        currentValue = parsed,
                        deltaValue = BigDecimal.ZERO,
                        deltaPercent = BigDecimal.ZERO
                    )
                )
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
