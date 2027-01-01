package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import java.math.BigDecimal
import java.math.RoundingMode

enum class BillSplitMode(val label: String) {
    EQUAL("Partes iguales"),
    MIXED_PAYMENTS("Pagos mixtos")
}

data class BillParticipantInput(
    val id: Int,
    val name: String,
    val amountInput: String = "",
    val currency: Currency = Currency.USD
)

data class BillParticipantBalance(
    val id: Int,
    val name: String,
    val paidAmountOriginal: BigDecimal,
    val paidCurrency: Currency,
    val paidUsdRef: BigDecimal,
    val paidVes: BigDecimal,
    val fairShareUsd: BigDecimal,
    val fairShareVes: BigDecimal,
    /** Positive = overpaid (receives back), Negative = owes (still needs to pay) */
    val netUsd: BigDecimal,
    val netVes: BigDecimal
)

sealed interface BillSplitResult {
    data object Idle : BillSplitResult
    data class Invalid(val message: String) : BillSplitResult
    data class Calculated(
        val subtotalUsd: BigDecimal,
        val subtotalVes: BigDecimal,
        val tipUsd: BigDecimal,
        val tipVes: BigDecimal,
        val grandTotalUsd: BigDecimal,
        val grandTotalVes: BigDecimal,
        val peopleCount: Int,
        val perPersonUsd: BigDecimal,
        val perPersonVes: BigDecimal,
        val collectedUsd: BigDecimal,
        val collectedVes: BigDecimal,
        /** Positive = missing to cover total; Negative = overpaid / excess */
        val remainingToCollectUsd: BigDecimal,
        val remainingToCollectVes: BigDecimal,
        val rateUsedVesPerUsd: BigDecimal,
        val participantBalances: List<BillParticipantBalance>
    ) : BillSplitResult
}

object BillSplitterCalculator {

    private val SETTLEMENT_TOLERANCE_VES = BigDecimal("0.02")

    fun calculate(
        billAmount: BigDecimal,
        billCurrency: Currency,
        tipPercent: Int,
        peopleCount: Int,
        rateOption: MixedRateOption,
        rates: ExchangeRates,
        participants: List<Triple<BillParticipantInput, BigDecimal, Currency>> = emptyList()
    ): BillSplitResult {
        if (billAmount <= BigDecimal.ZERO) return BillSplitResult.Idle
        val safePeople = peopleCount.coerceIn(1, 50)
        val safeTip = tipPercent.coerceIn(0, 100)

        val usdRefRate = when (rateOption) {
            MixedRateOption.BCV -> rates.usdToVes
            MixedRateOption.USDT -> rates.usdtToVes
        }
        if (usdRefRate <= BigDecimal.ZERO) {
            return BillSplitResult.Invalid(
                if (rateOption == MixedRateOption.USDT) {
                    "No hay tasa USDT disponible. Cambia a BCV o actualiza las tasas."
                } else {
                    "No hay tasa BCV disponible. Actualiza o ingresa una tasa manual."
                }
            )
        }

        val subtotalVes = when (billCurrency) {
            Currency.VES -> billAmount
            Currency.USD, Currency.USDT -> billAmount.multiply(usdRefRate)
            else -> {
                val conv = CurrencyConverter.convert(billAmount, billCurrency, Currency.VES, rates)
                when (conv) {
                    is ConversionResult.Success -> conv.amount
                    is ConversionResult.Failure -> return BillSplitResult.Invalid(conv.message)
                }
            }
        }.setScale(2, RoundingMode.HALF_UP)

        val subtotalUsd = subtotalVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
        val tipFactor = BigDecimal(safeTip).divide(BigDecimal(100), 4, RoundingMode.HALF_UP)
        val tipVes = subtotalVes.multiply(tipFactor).setScale(2, RoundingMode.HALF_UP)
        val tipUsd = tipVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)

        val grandTotalVes = subtotalVes.add(tipVes).setScale(2, RoundingMode.HALF_UP)
        val grandTotalUsd = grandTotalVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)

        val divisor = BigDecimal(safePeople)
        val perPersonVes = grandTotalVes.divide(divisor, 2, RoundingMode.HALF_UP)
        val perPersonUsd = grandTotalUsd.divide(divisor, 4, RoundingMode.HALF_UP)

        var collectedVes = BigDecimal.ZERO
        val balances = participants.map { (input, paidOrig, paidCur) ->
            val safePaid = if (paidOrig < BigDecimal.ZERO) BigDecimal.ZERO else paidOrig
            val paidVes = when (paidCur) {
                Currency.VES -> safePaid
                Currency.USD, Currency.USDT -> safePaid.multiply(usdRefRate)
                else -> CurrencyConverter.convertAmountOrZero(safePaid, paidCur, Currency.VES, rates)
            }.setScale(2, RoundingMode.HALF_UP)
            val paidUsd = paidVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
            collectedVes = collectedVes.add(paidVes)

            val netVes = paidVes.subtract(perPersonVes).setScale(2, RoundingMode.HALF_UP)
            val netUsd = paidUsd.subtract(perPersonUsd).setScale(4, RoundingMode.HALF_UP)

            BillParticipantBalance(
                id = input.id,
                name = input.name.ifBlank { "Persona ${input.id}" },
                paidAmountOriginal = safePaid,
                paidCurrency = paidCur,
                paidUsdRef = paidUsd,
                paidVes = paidVes,
                fairShareUsd = perPersonUsd,
                fairShareVes = perPersonVes,
                netUsd = netUsd,
                netVes = netVes
            )
        }

        val collectedUsd = collectedVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
        val rawRemainingVes = grandTotalVes.subtract(collectedVes).setScale(2, RoundingMode.HALF_UP)
        val remainingVes = if (collectedVes > BigDecimal.ZERO && rawRemainingVes.abs() <= SETTLEMENT_TOLERANCE_VES) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else {
            rawRemainingVes
        }
        val remainingUsd = if (remainingVes.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
        } else {
            remainingVes.divide(usdRefRate, 4, RoundingMode.HALF_UP)
        }

        return BillSplitResult.Calculated(
            subtotalUsd = subtotalUsd,
            subtotalVes = subtotalVes,
            tipUsd = tipUsd,
            tipVes = tipVes,
            grandTotalUsd = grandTotalUsd,
            grandTotalVes = grandTotalVes,
            peopleCount = safePeople,
            perPersonUsd = perPersonUsd,
            perPersonVes = perPersonVes,
            collectedUsd = collectedUsd,
            collectedVes = collectedVes,
            remainingToCollectUsd = remainingUsd,
            remainingToCollectVes = remainingVes,
            rateUsedVesPerUsd = usdRefRate,
            participantBalances = balances
        )
    }
}
