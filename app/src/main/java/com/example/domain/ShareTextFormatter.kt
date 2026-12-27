package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NumberFormatStyle
import java.math.BigDecimal

data class ShoppingShareItem(
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val currency: Currency,
    val isPurchased: Boolean
)

object ShareTextFormatter {

    fun formatConversion(
        amount: BigDecimal,
        from: Currency,
        converted: BigDecimal,
        to: Currency,
        rates: ExchangeRates,
        style: NumberFormatStyle,
        decimals: Int
    ): String {
        val fromText = MoneyFormatter.formatWithCurrency(amount, from, style, decimals)
        val toText = MoneyFormatter.formatWithCurrency(converted, to, style, decimals)
        val unitRate = CurrencyConverter.unitRate(from, to, rates)
        val rateLine = MoneyFormatter.formatRatePair(from, to, unitRate, style, decimals)
        val sourceLine = if (rates.isOfflineFallback) {
            "Fuente: ${rates.sourceName} (Sin conexión)"
        } else {
            "Fuente: ${rates.sourceName}"
        }
        return buildString {
            appendLine("Calculadora Venezuela")
            appendLine()
            appendLine("$fromText → $toText")
            appendLine("Tasa usada: $rateLine")
            append(sourceLine)
        }
    }

    fun formatChangeResult(
        result: ChangeCalculationResult,
        rates: ExchangeRates,
        style: NumberFormatStyle,
        decimals: Int
    ): String {
        val vesUsdRate = MoneyFormatter.formatNumber(rates.usdToVes, style, decimals)
        return when (result) {
            is ChangeCalculationResult.ChangeDue -> buildString {
                appendLine("Calculadora Venezuela")
                appendLine()
                appendLine("Total: ${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)}")
                appendLine("Recibido: ${MoneyFormatter.formatWithCurrency(result.received, result.receivedCurrency, style, decimals)}")
                appendLine("Vuelto: ${MoneyFormatter.formatWithCurrency(result.changeInTotalCurrency, result.totalCurrency, style, decimals)}")
                if (result.totalCurrency != Currency.VES) {
                    appendLine("En bolívares: ${MoneyFormatter.formatWithCurrency(result.changeInVes, Currency.VES, style, decimals)}")
                }
                append("Tasa usada: $vesUsdRate Bs/USD")
            }
            is ChangeCalculationResult.Insufficient -> buildString {
                appendLine("Calculadora Venezuela")
                appendLine()
                appendLine("Total: ${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)}")
                appendLine("Recibido: ${MoneyFormatter.formatWithCurrency(result.received, result.receivedCurrency, style, decimals)}")
                appendLine("Faltan: ${MoneyFormatter.formatWithCurrency(result.missingInTotalCurrency, result.totalCurrency, style, decimals)}")
                if (result.totalCurrency != Currency.VES) {
                    appendLine("En bolívares: ${MoneyFormatter.formatWithCurrency(result.missingInVes, Currency.VES, style, decimals)}")
                }
                append("Tasa usada: $vesUsdRate Bs/USD")
            }
            is ChangeCalculationResult.Exact -> buildString {
                appendLine("Calculadora Venezuela")
                appendLine()
                appendLine("Total: ${MoneyFormatter.formatWithCurrency(result.total, result.totalCurrency, style, decimals)}")
                appendLine("Recibido: ${MoneyFormatter.formatWithCurrency(result.received, result.receivedCurrency, style, decimals)}")
                appendLine("Pago exacto (Sin vuelto)")
                append("Tasa usada: $vesUsdRate Bs/USD")
            }
            else -> "Calculadora Venezuela"
        }
    }

    fun formatShoppingList(
        listName: String,
        items: List<ShoppingShareItem>,
        budget: BigDecimal?,
        budgetCurrency: Currency,
        totalUsd: BigDecimal,
        totalVes: BigDecimal,
        remainingInBudgetCurrency: BigDecimal?,
        rates: ExchangeRates,
        style: NumberFormatStyle,
        decimals: Int
    ): String {
        val vesUsdRate = MoneyFormatter.formatNumber(rates.usdToVes, style, decimals)
        return buildString {
            appendLine("Calculadora Venezuela · $listName")
            appendLine()
            if (items.isEmpty()) {
                appendLine("(Lista vacía)")
            } else {
                items.forEach { item ->
                    val status = if (item.isPurchased) "[x]" else "[ ]"
                    val qtyText = MoneyFormatter.formatNumber(item.quantity, style, 2, stripTrailingZerosIfWhole = true)
                    val subtotal = item.unitPrice.multiply(item.quantity)
                    val subtotalText = MoneyFormatter.formatWithCurrency(subtotal, item.currency, style, decimals)
                    appendLine("$status ${item.name} (x$qtyText) — $subtotalText")
                }
            }
            appendLine()
            if (budget != null && budget > BigDecimal.ZERO) {
                appendLine("Presupuesto: ${MoneyFormatter.formatWithCurrency(budget, budgetCurrency, style, decimals)}")
            }
            appendLine("Total estimado: ${MoneyFormatter.formatWithCurrency(totalUsd, Currency.USD, style, decimals)}")
            appendLine("Equivalente: ${MoneyFormatter.formatWithCurrency(totalVes, Currency.VES, style, decimals)}")
            if (remainingInBudgetCurrency != null) {
                val label = if (remainingInBudgetCurrency >= BigDecimal.ZERO) "Disponible" else "Excedido por"
                appendLine("$label: ${MoneyFormatter.formatWithCurrency(remainingInBudgetCurrency.abs(), budgetCurrency, style, decimals)}")
            }
            append("Tasa usada: $vesUsdRate Bs/USD")
        }
    }
}
