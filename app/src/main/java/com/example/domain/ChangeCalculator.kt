package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import java.math.BigDecimal
import java.math.RoundingMode

sealed interface ChangeCalculationResult {
    data object Idle : ChangeCalculationResult

    data class Exact(
        val total: BigDecimal,
        val totalCurrency: Currency,
        val received: BigDecimal,
        val receivedCurrency: Currency
    ) : ChangeCalculationResult

    data class ChangeDue(
        val total: BigDecimal,
        val totalCurrency: Currency,
        val received: BigDecimal,
        val receivedCurrency: Currency,
        val changeInTotalCurrency: BigDecimal,
        val changeInVes: BigDecimal,
        val changeInUsd: BigDecimal
    ) : ChangeCalculationResult

    data class Insufficient(
        val total: BigDecimal,
        val totalCurrency: Currency,
        val received: BigDecimal,
        val receivedCurrency: Currency,
        val missingInTotalCurrency: BigDecimal,
        val missingInVes: BigDecimal,
        val missingInUsd: BigDecimal
    ) : ChangeCalculationResult

    data class Invalid(val message: String) : ChangeCalculationResult
}

object ChangeCalculator {
    private val FIAT_EPSILON = BigDecimal("0.005")
    private val BTC_EPSILON = BigDecimal("0.0000005")

    fun calculate(
        total: BigDecimal,
        totalCurrency: Currency,
        received: BigDecimal,
        receivedCurrency: Currency,
        rates: ExchangeRates
    ): ChangeCalculationResult {
        if (total <= BigDecimal.ZERO) {
            return ChangeCalculationResult.Invalid("Ingresa un total mayor a cero")
        }
        if (received < BigDecimal.ZERO) {
            return ChangeCalculationResult.Invalid("El monto recibido no puede ser negativo")
        }
        if (receivedCurrency != totalCurrency && !rates.isValid()) {
            return ChangeCalculationResult.Invalid("La tasa de cambio no es válida")
        }

        val receivedInTotalCurrency = if (receivedCurrency == totalCurrency) {
            received
        } else {
            when (val converted = CurrencyConverter.convert(received, receivedCurrency, totalCurrency, rates)) {
                is ConversionResult.Success -> converted.amount
                is ConversionResult.Failure -> return ChangeCalculationResult.Invalid(converted.message)
            }
        }

        val difference = receivedInTotalCurrency.subtract(total)
        val absDiff = difference.abs()
        val epsilon = if (totalCurrency == Currency.BTC) BTC_EPSILON else FIAT_EPSILON

        if (absDiff < epsilon) {
            return ChangeCalculationResult.Exact(
                total = total,
                totalCurrency = totalCurrency,
                received = received,
                receivedCurrency = receivedCurrency
            )
        }

        val displayScale = if (totalCurrency == Currency.BTC) 8 else 2
        val roundedDiff = absDiff.setScale(displayScale, RoundingMode.HALF_UP)
        val diffInVes = CurrencyConverter.convertAmountOrZero(absDiff, totalCurrency, Currency.VES, rates)
            .setScale(2, RoundingMode.HALF_UP)
        val diffInUsd = CurrencyConverter.convertAmountOrZero(absDiff, totalCurrency, Currency.USD, rates)
            .setScale(2, RoundingMode.HALF_UP)

        return if (difference > BigDecimal.ZERO) {
            ChangeCalculationResult.ChangeDue(
                total = total,
                totalCurrency = totalCurrency,
                received = received,
                receivedCurrency = receivedCurrency,
                changeInTotalCurrency = roundedDiff,
                changeInVes = diffInVes,
                changeInUsd = diffInUsd
            )
        } else {
            ChangeCalculationResult.Insufficient(
                total = total,
                totalCurrency = totalCurrency,
                received = received,
                receivedCurrency = receivedCurrency,
                missingInTotalCurrency = roundedDiff,
                missingInVes = diffInVes,
                missingInUsd = diffInUsd
            )
        }
    }
}
