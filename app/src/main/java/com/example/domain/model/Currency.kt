package com.example.domain.model

import java.math.BigDecimal
import java.math.RoundingMode

enum class Currency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val shortLabel: String,
    val defaultDecimals: Int
) {
    USD("USD", "$", "Dólar (BCV)", "USD", 2),
    USDT("USDT", "₮", "Tether USDT", "USDT", 2),
    VES("VES", "Bs", "Bolívar venezolano", "Bs", 2),
    EUR("EUR", "€", "Euro (BCV)", "EUR", 2),
    BTC("BTC", "₿", "Bitcoin", "BTC", 6),
    COP("COP", "COP", "Peso colombiano", "COP", 0);

    companion object {
        val defaultOrder: List<Currency> = listOf(USD, VES, USDT, EUR, BTC, COP)

        fun fromCode(code: String?): Currency =
            entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) ||
                    it.shortLabel.equals(code, ignoreCase = true)
            } ?: USD
    }
}

enum class MarketRateAsset(
    val id: String,
    val shortTitle: String,
    val fullTitle: String,
    val subtitle: String,
    val unitSuffix: String,
    val targetCurrency: Currency,
    val sourceCurrency: Currency
) {
    BCV("BCV", "USD BCV", "Dólar Oficial BCV", "Banco Central de Venezuela", "Bs", Currency.VES, Currency.USD),
    USDT("USDT", "USDT", "Tether USDT / Paralelo", "Referencia de mercado P2P", "Bs", Currency.VES, Currency.USDT),
    EUR("EUR", "Euro", "Euro Oficial BCV", "Referencia europea en Bs", "Bs", Currency.VES, Currency.EUR),
    BTC("BTC", "Bitcoin", "Bitcoin (BTC)", "Cotización spot internacional", "USD", Currency.USD, Currency.BTC)
}

enum class ChartPeriod(val days: Int, val label: String) {
    D7(7, "7D"),
    D15(15, "15D"),
    D30(30, "30D"),
    D90(90, "90D")
}

data class RateHistoryPoint(
    val asset: MarketRateAsset,
    val dateIso: String,
    val dateLabel: String,
    val value: BigDecimal,
    val epochMillis: Long
)

enum class NumberFormatStyle(
    val thousandsSeparator: Char,
    val decimalSeparator: Char,
    val label: String,
    val example: String
) {
    VENEZUELAN('.', ',', "Venezolano", "1.234,56"),
    INTERNATIONAL(',', '.', "Internacional", "1,234.56")
}

enum class RateMode(val label: String) {
    AUTOMATIC("Automático"),
    MANUAL("Manual")
}

enum class RateSourceType {
    AUTOMATIC_CLOUDFLARE,
    AUTOMATIC_PUBLIC,
    MANUAL,
    CACHED_OFFLINE,
    UNAVAILABLE
}

data class ExchangeRates(
    val usdToVes: BigDecimal,
    val usdToEur: BigDecimal,
    val usdToCop: BigDecimal,
    val sourceName: String,
    val sourceType: RateSourceType,
    val updatedAtEpochMillis: Long,
    val isOfflineFallback: Boolean = false,
    val errorMessage: String? = null,
    val usdtToVes: BigDecimal = BigDecimal.ZERO,
    val btcToUsd: BigDecimal = BigDecimal.ZERO
) {
    /** True only when real synced rates or a user-entered manual rate exist (never dummy data). */
    val hasRealRates: Boolean
        get() = sourceType != RateSourceType.UNAVAILABLE && usdToVes > BigDecimal.ZERO

    fun isValid(): Boolean =
        usdToVes > BigDecimal.ZERO &&
            usdToEur > BigDecimal.ZERO &&
            usdToCop > BigDecimal.ZERO

    val eurToVes: BigDecimal
        get() = if (usdToVes > BigDecimal.ZERO && usdToEur > BigDecimal.ZERO) {
            usdToVes.divide(usdToEur, 4, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

    val btcToVes: BigDecimal
        get() = if (btcToUsd > BigDecimal.ZERO && usdToVes > BigDecimal.ZERO) {
            btcToUsd.multiply(usdToVes).setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

    /** Percentage spread between USDT/Paralelo and BCV official rate */
    val bcvUsdtSpreadPercent: BigDecimal
        get() = if (usdToVes > BigDecimal.ZERO && usdtToVes > BigDecimal.ZERO) {
            usdtToVes.subtract(usdToVes)
                .divide(usdToVes, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

    val bcvUsdtDiffVes: BigDecimal
        get() = if (usdToVes > BigDecimal.ZERO && usdtToVes > BigDecimal.ZERO) {
            usdtToVes.subtract(usdToVes).setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

    fun valueForAsset(asset: MarketRateAsset): BigDecimal = when (asset) {
        MarketRateAsset.BCV -> usdToVes
        MarketRateAsset.USDT -> usdtToVes
        MarketRateAsset.EUR -> eurToVes
        MarketRateAsset.BTC -> btcToUsd
    }

    companion object {
        // Cross-currency neutral ratios used ONLY when user enters a manual Bs rate without internet
        val NEUTRAL_USD_TO_EUR: BigDecimal = BigDecimal("0.92")
        val NEUTRAL_USD_TO_COP: BigDecimal = BigDecimal("4000.00")

        fun unavailable(
            isOffline: Boolean = false,
            message: String? = null
        ): ExchangeRates = ExchangeRates(
            usdToVes = BigDecimal.ZERO,
            usdtToVes = BigDecimal.ZERO,
            usdToEur = BigDecimal.ZERO,
            usdToCop = BigDecimal.ZERO,
            btcToUsd = BigDecimal.ZERO,
            sourceName = if (isOffline) "Sin tasa guardada" else "Consultando tasas...",
            sourceType = RateSourceType.UNAVAILABLE,
            updatedAtEpochMillis = 0L,
            isOfflineFallback = isOffline,
            errorMessage = message
        )
    }
}

enum class OperationType(val label: String) {
    CONVERSION("Conversión"),
    OCR_SCAN("Precio escaneado"),
    CHANGE_CALC("Vuelto")
}
