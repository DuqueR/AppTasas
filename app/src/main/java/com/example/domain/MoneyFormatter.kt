package com.example.domain

import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface ParseAmountResult {
    data class Valid(val value: BigDecimal) : ParseAmountResult
    data object Empty : ParseAmountResult
    data class Invalid(val reason: String) : ParseAmountResult
}

object MoneyFormatter {

    fun formatNumber(
        value: BigDecimal,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
        decimals: Int = 2,
        stripTrailingZerosIfWhole: Boolean = false
    ): String {
        val safeDecimals = decimals.coerceIn(0, 8)
        val rounded = value.setScale(safeDecimals, RoundingMode.HALF_UP)
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = style.thousandsSeparator
            decimalSeparator = style.decimalSeparator
        }
        val pattern = buildString {
            append("#,##0")
            if (safeDecimals > 0) {
                append('.')
                repeat(safeDecimals) {
                    append(if (stripTrailingZerosIfWhole) '#' else '0')
                }
            }
        }
        val formatter = DecimalFormat(pattern, symbols).apply {
            roundingMode = RoundingMode.HALF_UP
            isGroupingUsed = true
        }
        return formatter.format(rounded)
    }

    fun formatWithCurrency(
        value: BigDecimal,
        currency: Currency,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
        decimals: Int = 2
    ): String {
        val effectiveDecimals = when {
            currency == Currency.BTC -> if (value.abs() < BigDecimal("1")) 6 else 4
            currency == Currency.COP && decimals == 2 -> 0
            else -> decimals
        }
        val formatted = formatNumber(value, style, effectiveDecimals, stripTrailingZerosIfWhole = currency == Currency.BTC)
        return "$formatted ${currency.shortLabel}"
    }

    fun formatRatePair(
        from: Currency,
        to: Currency,
        rate: BigDecimal,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
        decimals: Int = 2
    ): String {
        val effectiveDecimals = when {
            rate < BigDecimal("0.001") -> 6
            rate < BigDecimal("0.01") -> 4
            rate < BigDecimal.ONE -> maxOf(decimals, 4)
            else -> decimals
        }
        val formattedRate = formatNumber(rate, style, effectiveDecimals)
        return "1 ${from.shortLabel} = $formattedRate ${to.shortLabel}"
    }

    fun formatEditableInput(
        value: BigDecimal,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
        decimals: Int = 2
    ): String {
        val rounded = value.setScale(decimals.coerceIn(0, 8), RoundingMode.HALF_UP)
        val raw = rounded.stripTrailingZeros().toPlainString()
        return if (style == NumberFormatStyle.VENEZUELAN) raw.replace('.', ',') else raw
    }

    /**
     * Formats an in-progress raw numeric input string with automatic thousands grouping
     * (e.g. "8523698" -> "8.523.698" in VENEZUELAN or "8,523,698" in INTERNATIONAL)
     * while preserving an in-progress trailing decimal separator or trailing decimal zeros.
     */
    fun formatLiveInput(
        rawInput: String,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        val decSep = style.decimalSeparator
        val thouSep = style.thousandsSeparator

        // Identify the active decimal separator if present (supports keypad style separator or keyboard '.')
        val decIndex = when {
            trimmed.contains(decSep) -> trimmed.indexOf(decSep)
            trimmed.count { it == '.' || it == ',' } == 1 -> trimmed.indexOfFirst { it == '.' || it == ',' }
            else -> -1
        }

        val rawInt = if (decIndex >= 0) trimmed.substring(0, decIndex) else trimmed
        val rawFrac = if (decIndex >= 0) trimmed.substring(decIndex + 1).filter { it.isDigit() } else null
        val intDigits = rawInt.filter { it.isDigit() }

        if (intDigits.isEmpty()) {
            return if (rawFrac != null) "0$decSep$rawFrac" else trimmed
        }

        val groupedInt = buildString(intDigits.length + intDigits.length / 3) {
            val len = intDigits.length
            intDigits.forEachIndexed { idx, ch ->
                append(ch)
                val remaining = len - idx - 1
                if (remaining > 0 && remaining % 3 == 0) {
                    append(thouSep)
                }
            }
        }

        return if (rawFrac != null) "$groupedInt$decSep$rawFrac" else groupedInt
    }

    /**
     * Formats an amount cleanly for pasting directly into Pago Móvil / banking fields:
     * no currency suffix and no thousands grouping separators that break numeric inputs.
     */
    fun formatForPagoMovil(
        value: BigDecimal,
        style: NumberFormatStyle = NumberFormatStyle.VENEZUELAN,
        includeDecimals: Boolean = true
    ): String {
        val safe = value.max(BigDecimal.ZERO)
        return if (includeDecimals) {
            val rounded = safe.setScale(2, RoundingMode.HALF_UP).toPlainString()
            if (style == NumberFormatStyle.VENEZUELAN) rounded.replace('.', ',') else rounded
        } else {
            safe.setScale(0, RoundingMode.HALF_UP).toPlainString()
        }
    }

    /**
     * Parses user-entered numeric strings cleanly across both Venezuelan (1.234,56) and
     * International (1,234.56) conventions while rejecting malformed inputs.
     */
    fun parseAmount(
        rawInput: String,
        preferredStyle: NumberFormatStyle = NumberFormatStyle.VENEZUELAN
    ): ParseAmountResult {
        val trimmed = rawInput.trim().replace(" ", "")
        if (trimmed.isEmpty()) return ParseAmountResult.Empty

        if (trimmed.startsWith("-")) {
            return ParseAmountResult.Invalid("El monto no puede ser negativo")
        }

        if (!trimmed.all { it.isDigit() || it == '.' || it == ',' }) {
            return ParseAmountResult.Invalid("Formato numérico inválido")
        }

        val dotCount = trimmed.count { it == '.' }
        val commaCount = trimmed.count { it == ',' }

        val normalized = try {
            when {
                dotCount > 0 && commaCount > 0 -> {
                    val lastDot = trimmed.lastIndexOf('.')
                    val lastComma = trimmed.lastIndexOf(',')
                    if (lastComma > lastDot) {
                        // Venezuelan/European style: 1.234,56
                        if (commaCount > 1) return ParseAmountResult.Invalid("Múltiples separadores decimales")
                        if (!hasValidThousandsGrouping(trimmed.substringBefore(','), '.')) {
                            return ParseAmountResult.Invalid("Agrupación de miles inválida")
                        }
                        trimmed.replace(".", "").replace(',', '.')
                    } else {
                        // International style: 1,234.56
                        if (dotCount > 1) return ParseAmountResult.Invalid("Múltiples separadores decimales")
                        if (!hasValidThousandsGrouping(trimmed.substringBefore('.'), ',')) {
                            return ParseAmountResult.Invalid("Agrupación de miles inválida")
                        }
                        trimmed.replace(",", "")
                    }
                }
                commaCount > 0 -> {
                    if (commaCount > 1) {
                        // Multiple commas -> must be international thousands grouping (e.g. 1,234,567)
                        if (!hasValidThousandsGrouping(trimmed, ',')) {
                            return ParseAmountResult.Invalid("Formato de número inválido")
                        }
                        trimmed.replace(",", "")
                    } else {
                        val afterComma = trimmed.substringAfter(',')
                        if (preferredStyle == NumberFormatStyle.INTERNATIONAL &&
                            afterComma.length == 3 &&
                            trimmed.substringBefore(',').length in 1..3 &&
                            trimmed.substringBefore(',') != "0"
                        ) {
                            trimmed.replace(",", "")
                        } else {
                            trimmed.replace(',', '.')
                        }
                    }
                }
                dotCount > 0 -> {
                    if (dotCount > 1) {
                        // Multiple dots -> must be Venezuelan thousands grouping (e.g. 1.234.567)
                        if (!hasValidThousandsGrouping(trimmed, '.')) {
                            return ParseAmountResult.Invalid("Formato de número inválido")
                        }
                        trimmed.replace(".", "")
                    } else {
                        val beforeDot = trimmed.substringBefore('.')
                        val afterDot = trimmed.substringAfter('.')
                        if (preferredStyle == NumberFormatStyle.VENEZUELAN &&
                            afterDot.length == 3 &&
                            beforeDot.length in 1..3 &&
                            beforeDot != "0"
                        ) {
                            trimmed.replace(".", "")
                        } else {
                            trimmed
                        }
                    }
                }
                else -> trimmed
            }
        } catch (_: Exception) {
            return ParseAmountResult.Invalid("Número mal formateado")
        }

        val cleaned = when {
            normalized == "." -> return ParseAmountResult.Invalid("Ingresa un número válido")
            normalized.startsWith(".") -> "0$normalized"
            normalized.endsWith(".") -> normalized.dropLast(1)
            else -> normalized
        }

        if (cleaned.isEmpty()) return ParseAmountResult.Invalid("Ingresa un número válido")

        return try {
            val value = BigDecimal(cleaned)
            if (value < BigDecimal.ZERO) {
                ParseAmountResult.Invalid("El monto no puede ser negativo")
            } else {
                ParseAmountResult.Valid(value)
            }
        } catch (_: NumberFormatException) {
            ParseAmountResult.Invalid("Formato numérico inválido")
        }
    }

    private fun hasValidThousandsGrouping(integerPart: String, separator: Char): Boolean {
        val parts = integerPart.split(separator)
        if (parts.any { it.isEmpty() }) return false
        if (parts.first().length !in 1..3) return false
        return parts.drop(1).all { it.length == 3 }
    }

    private val relativeDateFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("es-VE"))
    }

    private val fullTimestampFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.forLanguageTag("es-VE"))
    }

    fun formatRelativeUpdate(updatedAtEpochMillis: Long, nowEpochMillis: Long = System.currentTimeMillis()): String {
        if (updatedAtEpochMillis <= 0L) return "Sin actualizar"
        val diffMillis = (nowEpochMillis - updatedAtEpochMillis).coerceAtLeast(0L)
        val minutes = diffMillis / 60_000L
        val hours = minutes / 60L
        return when {
            minutes < 1L -> "Actualizado hace un momento"
            minutes == 1L -> "Actualizado hace 1 min"
            minutes < 60L -> "Actualizado hace $minutes min"
            hours == 1L -> "Actualizado hace 1 h"
            hours < 24L -> "Actualizado hace $hours h"
            else -> {
                val formatted = relativeDateFormat.get()?.format(Date(updatedAtEpochMillis)).orEmpty()
                "Actualizado el $formatted"
            }
        }
    }

    fun formatTimestamp(epochMillis: Long): String {
        return fullTimestampFormat.get()?.format(Date(epochMillis)).orEmpty()
    }
}
