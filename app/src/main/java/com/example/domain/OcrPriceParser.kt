package com.example.domain

import com.example.domain.model.Currency
import java.math.BigDecimal

enum class OcrConfidence {
    HIGH, MEDIUM, LOW
}

data class OcrPriceCandidate(
    val rawText: String,
    val amount: BigDecimal,
    val currency: Currency?,
    val confidence: OcrConfidence,
    val score: Int
)

data class OcrParseResult(
    val candidates: List<OcrPriceCandidate>,
    val primary: OcrPriceCandidate?,
    val isLowConfidence: Boolean,
    val rawExtractedText: String
) {
    val hasMultipleCandidates: Boolean get() = candidates.size > 1
}

object OcrPriceParser {

    // Matches optional prefix currency + number + optional suffix currency
    private val pricePattern = Regex(
        pattern = """(?i)(USDT|US\s?\$|USD|Bs\.?S?|VES|EUR|COP\$?|BTC|€|₮|₿|\$)?\s*(0[.,]\d{1,8}|\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,6})?)\s*(USDT|USD|US\$|Bs\.?S?|VES|EUR|COP|BTC|€|₮|₿|\$)?"""
    )

    private val dateOrTimePattern = Regex("""\b\d{1,2}[/-]\d{1,2}([/-]\d{2,4})?\b|\b\d{1,2}:\d{2}\b""")
    private val unitSuffixPattern = Regex("""^(?i)\s*(kg|gr|g|mg|ml|l|lt|oz|cm|mm|m|unid|und|uds|pza|%)""")

    fun parse(rawText: String): OcrParseResult {
        if (rawText.isBlank()) {
            return OcrParseResult(
                candidates = emptyList(),
                primary = null,
                isLowConfidence = true,
                rawExtractedText = rawText
            )
        }

        // Remove obvious dates/times before scanning for prices
        val sanitized = dateOrTimePattern.replace(rawText, " ")
        val found = mutableListOf<OcrPriceCandidate>()

        for (match in pricePattern.findAll(sanitized)) {
            val prefix = match.groupValues[1].trim()
            val numberToken = match.groupValues[2].trim()
            val suffix = match.groupValues[3].trim()

            // Skip if immediately followed by a measurement unit like g, ml, kg, %
            val afterMatch = sanitized.substring(match.range.last + 1)
            if (prefix.isEmpty() && suffix.isEmpty() && unitSuffixPattern.containsMatchIn(afterMatch)) {
                continue
            }

            // Skip barcode-like long pure integer numbers (> 7 digits with no currency)
            val digitsOnly = numberToken.filter { it.isDigit() }
            if (digitsOnly.length >= 8 && prefix.isEmpty() && suffix.isEmpty() && !numberToken.contains(',') && !numberToken.contains('.')) {
                continue
            }

            // Skip likely calendar years (e.g. 2024..2030) when bare
            if (prefix.isEmpty() && suffix.isEmpty() && numberToken.length == 4 && numberToken.startsWith("20")) {
                continue
            }

            val detectedCurrency = detectCurrency(prefix.ifEmpty { suffix })
            val parsedAmount = parseOcrNumber(numberToken, detectedCurrency) ?: continue
            if (parsedAmount <= BigDecimal.ZERO) continue

            // Score candidate quality
            var score = 0
            if (detectedCurrency != null) score += 50
            if (numberToken.contains(',') || numberToken.contains('.')) score += 25
            if (prefix.isNotEmpty() || suffix.isNotEmpty()) score += 15
            if (parsedAmount >= BigDecimal("0.10") && parsedAmount <= BigDecimal("99999999")) score += 10
            if (digitsOnly.length == 1 && detectedCurrency == null) score -= 35

            val confidence = when {
                score >= 80 -> OcrConfidence.HIGH
                score >= 45 -> OcrConfidence.MEDIUM
                else -> OcrConfidence.LOW
            }

            val cleanRaw = match.value.trim().replace(Regex("""\s+"""), " ")
            found.add(
                OcrPriceCandidate(
                    rawText = cleanRaw,
                    amount = parsedAmount,
                    currency = detectedCurrency,
                    confidence = confidence,
                    score = score
                )
            )
        }

        // Deduplicate by (normalized amount, currency), keeping highest score
        val deduplicated = found
            .groupBy { Pair(it.amount.stripTrailingZeros().toPlainString(), it.currency) }
            .map { (_, group) -> group.maxBy { it.score } }
            .sortedWith(compareByDescending<OcrPriceCandidate> { it.score }.thenByDescending { it.amount })
            .take(6)

        val primary = deduplicated.firstOrNull()
        val lowConfidence = primary == null || primary.confidence == OcrConfidence.LOW

        return OcrParseResult(
            candidates = deduplicated,
            primary = primary,
            isLowConfidence = lowConfidence,
            rawExtractedText = rawText
        )
    }

    private fun detectCurrency(token: String): Currency? {
        if (token.isBlank()) return null
        val upper = token.uppercase().replace(" ", "")
        return when {
            upper.contains("USDT") || upper.contains("₮") -> Currency.USDT
            upper.contains("BTC") || upper.contains("₿") -> Currency.BTC
            upper.contains("COP") -> Currency.COP
            upper.contains("BS") || upper.contains("VES") -> Currency.VES
            upper.contains("EUR") || upper.contains("€") -> Currency.EUR
            upper.contains("USD") || upper.contains("US$") || upper == "$" -> Currency.USD
            else -> null
        }
    }

    private fun parseOcrNumber(token: String, currency: Currency?): BigDecimal? {
        val dotCount = token.count { it == '.' }
        val commaCount = token.count { it == ',' }

        val normalized = when {
            dotCount > 0 && commaCount > 0 -> {
                if (token.lastIndexOf(',') > token.lastIndexOf('.')) {
                    // 1.250,50 -> 1250.50
                    token.replace(".", "").replace(',', '.')
                } else {
                    // 1,250.50 -> 1250.50
                    token.replace(",", "")
                }
            }
            commaCount == 1 -> {
                val before = token.substringBefore(',')
                val after = token.substringAfter(',')
                if (before == "0" || currency == Currency.BTC) {
                    token.replace(',', '.')
                } else if (after.length == 3 && currency == Currency.COP) {
                    token.replace(",", "")
                } else if (after.length in 1..2) {
                    token.replace(',', '.')
                } else {
                    token.replace(",", "")
                }
            }
            commaCount > 1 -> token.replace(",", "")
            dotCount == 1 -> {
                val before = token.substringBefore('.')
                val after = token.substringAfter('.')
                if (before == "0" || currency == Currency.BTC) {
                    token
                } else if (after.length == 3 && (currency == Currency.VES || currency == Currency.COP)) {
                    token.replace(".", "")
                } else if (after.length in 1..2) {
                    token
                } else {
                    token.replace(".", "")
                }
            }
            dotCount > 1 -> token.replace(".", "")
            else -> token
        }

        return normalized.toBigDecimalOrNull()
    }
}
