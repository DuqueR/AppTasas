package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import java.math.BigDecimal
import java.math.RoundingMode

enum class MixedRateOption(val label: String) {
    BCV("BCV"),
    USDT("USDT")
}

sealed interface MixedPaymentResult {
    data object Idle : MixedPaymentResult
    data class Invalid(val message: String) : MixedPaymentResult

    data class RemainingDue(
        val totalVes: BigDecimal,
        val totalUsdRef: BigDecimal,
        val paidVes: BigDecimal,
        val paidUsdRef: BigDecimal,
        val remainingVes: BigDecimal,
        val remainingUsdRef: BigDecimal,
        val coverageProgress: Float,
        val rateUsedVesPerUsd: BigDecimal
    ) : MixedPaymentResult

    data class Exact(
        val totalVes: BigDecimal,
        val totalUsdRef: BigDecimal,
        val rateUsedVesPerUsd: BigDecimal
    ) : MixedPaymentResult

    data class Overpaid(
        val totalVes: BigDecimal,
        val totalUsdRef: BigDecimal,
        val paidVes: BigDecimal,
        val changeVes: BigDecimal,
        val changeUsdRef: BigDecimal,
        val rateUsedVesPerUsd: BigDecimal
    ) : MixedPaymentResult
}

object MixedPaymentCalculator {

    private val TOLERANCE_VES = BigDecimal("0.01")

    fun calculate(
        totalAmount: BigDecimal,
        totalCurrency: Currency,
        usdCashPaid: BigDecimal,
        vesPaid: BigDecimal,
        rateOption: MixedRateOption,
        rates: ExchangeRates
    ): MixedPaymentResult {
        if (totalAmount <= BigDecimal.ZERO) return MixedPaymentResult.Idle
        if (usdCashPaid < BigDecimal.ZERO || vesPaid < BigDecimal.ZERO) {
            return MixedPaymentResult.Invalid("Los montos abonados no pueden ser negativos")
        }

        val usdRefRate = when (rateOption) {
            MixedRateOption.BCV -> rates.usdToVes
            MixedRateOption.USDT -> rates.usdtToVes
        }
        if (usdRefRate <= BigDecimal.ZERO) {
            return MixedPaymentResult.Invalid(
                if (rateOption == MixedRateOption.USDT) {
                    "No hay tasa USDT disponible. Cambia a BCV o actualiza las tasas."
                } else {
                    "No hay tasa BCV disponible. Actualiza o ingresa una tasa manual."
                }
            )
        }

        val totalVes = when (totalCurrency) {
            Currency.VES -> totalAmount
            Currency.USD, Currency.USDT -> totalAmount.multiply(usdRefRate)
            else -> {
                val conv = CurrencyConverter.convert(totalAmount, totalCurrency, Currency.VES, rates)
                when (conv) {
                    is ConversionResult.Success -> conv.amount
                    is ConversionResult.Failure -> return MixedPaymentResult.Invalid(conv.message)
                }
            }
        }.setScale(2, RoundingMode.HALF_UP)

        val totalUsdRef = totalVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
        val cashPaidVes = usdCashPaid.multiply(usdRefRate)
        val totalPaidVes = cashPaidVes.add(vesPaid).setScale(2, RoundingMode.HALF_UP)
        val totalPaidUsdRef = totalPaidVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)

        val diffVes = totalVes.subtract(totalPaidVes)
        return when {
            diffVes.abs() <= TOLERANCE_VES -> MixedPaymentResult.Exact(
                totalVes = totalVes,
                totalUsdRef = totalUsdRef,
                rateUsedVesPerUsd = usdRefRate
            )
            diffVes > BigDecimal.ZERO -> {
                val remainingUsd = diffVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
                val progress = if (totalVes > BigDecimal.ZERO) {
                    totalPaidVes.divide(totalVes, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                MixedPaymentResult.RemainingDue(
                    totalVes = totalVes,
                    totalUsdRef = totalUsdRef,
                    paidVes = totalPaidVes,
                    paidUsdRef = totalPaidUsdRef,
                    remainingVes = diffVes.setScale(2, RoundingMode.HALF_UP),
                    remainingUsdRef = remainingUsd,
                    coverageProgress = progress,
                    rateUsedVesPerUsd = usdRefRate
                )
            }
            else -> {
                val changeVes = diffVes.abs().setScale(2, RoundingMode.HALF_UP)
                val changeUsd = changeVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
                MixedPaymentResult.Overpaid(
                    totalVes = totalVes,
                    totalUsdRef = totalUsdRef,
                    paidVes = totalPaidVes,
                    changeVes = changeVes,
                    changeUsdRef = changeUsd,
                    rateUsedVesPerUsd = usdRefRate
                )
            }
        }
    }
}
