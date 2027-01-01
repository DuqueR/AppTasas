package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import java.math.BigDecimal
import java.math.RoundingMode

sealed interface ConversionResult {
    data class Success(
        val amount: BigDecimal,
        val unitRate: BigDecimal
    ) : ConversionResult

    data class Failure(val message: String) : ConversionResult
}

object CurrencyConverter {
    private const val INTERNAL_SCALE = 12

    /**
     * Expresses 1 unit of [currency] in Venezuelan Bolívares (VES) so USD (BCV), USDT (Paralelo),
     * EUR (BCV), BTC, and COP all convert with exact arbitrage-free BigDecimal precision.
     */
    fun vesPerUnit(currency: Currency, rates: ExchangeRates): BigDecimal = when (currency) {
        Currency.VES -> BigDecimal.ONE
        Currency.USD -> rates.usdToVes
        Currency.USDT -> rates.usdtToVes
        Currency.EUR -> if (rates.usdToEur > BigDecimal.ZERO) {
            rates.usdToVes.divide(rates.usdToEur, INTERNAL_SCALE, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        Currency.COP -> if (rates.usdToCop > BigDecimal.ZERO) {
            rates.usdToVes.divide(rates.usdToCop, INTERNAL_SCALE, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        Currency.BTC -> rates.btcToUsd.multiply(rates.usdToVes)
    }

    fun convert(
        amount: BigDecimal,
        from: Currency,
        to: Currency,
        rates: ExchangeRates
    ): ConversionResult {
        if (amount < BigDecimal.ZERO) {
            return ConversionResult.Failure("El monto debe ser mayor o igual a cero")
        }
        if (from == to) {
            return ConversionResult.Success(amount = amount, unitRate = BigDecimal.ONE)
        }
        if (!rates.isValid()) {
            return ConversionResult.Failure("Tasa de cambio inválida")
        }

        val fromInVes = vesPerUnit(from, rates)
        val toInVes = vesPerUnit(to, rates)
        if (fromInVes <= BigDecimal.ZERO || toInVes <= BigDecimal.ZERO) {
            return ConversionResult.Failure("Tasa no disponible para la moneda seleccionada")
        }

        val unitRate = fromInVes.divide(toInVes, INTERNAL_SCALE, RoundingMode.HALF_UP)
        val converted = amount.multiply(fromInVes).divide(toInVes, INTERNAL_SCALE, RoundingMode.HALF_UP)

        return ConversionResult.Success(
            amount = converted,
            unitRate = unitRate
        )
    }

    fun convertAmountOrZero(
        amount: BigDecimal,
        from: Currency,
        to: Currency,
        rates: ExchangeRates
    ): BigDecimal = when (val result = convert(amount, from, to, rates)) {
        is ConversionResult.Success -> result.amount
        is ConversionResult.Failure -> BigDecimal.ZERO
    }

    fun unitRate(from: Currency, to: Currency, rates: ExchangeRates): BigDecimal {
        if (from == to) return BigDecimal.ONE
        if (!rates.isValid()) return BigDecimal.ZERO
        val fromInVes = vesPerUnit(from, rates)
        val toInVes = vesPerUnit(to, rates)
        if (fromInVes <= BigDecimal.ZERO || toInVes <= BigDecimal.ZERO) return BigDecimal.ZERO
        return fromInVes.divide(toInVes, INTERNAL_SCALE, RoundingMode.HALF_UP)
    }

    fun convertToAll(
        amount: BigDecimal,
        from: Currency,
        rates: ExchangeRates,
        order: List<Currency> = Currency.defaultOrder
    ): Map<Currency, BigDecimal> = order.associateWith { target ->
        convertAmountOrZero(amount, from, target, rates)
    }
}
