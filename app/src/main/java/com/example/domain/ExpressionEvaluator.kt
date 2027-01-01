package com.example.domain

import com.example.domain.model.NumberFormatStyle
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Pure, deterministic BigDecimal inline arithmetic evaluator for the Home keypad.
 * Supports '+', '-', '×' (or '*'), and '÷' (or '/') with standard operator precedence
 * and graceful handling of trailing operators while the user is mid-expression.
 */
object ExpressionEvaluator {

    private val OPERATORS = setOf('+', '-', '×', '*', '÷', '/')
    private val MATH_CTX = MathContext(12, RoundingMode.HALF_UP)

    fun isOperatorChar(c: Char): Boolean = c in OPERATORS

    fun hasOperator(rawInput: String): Boolean {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return false
        return cleaned.drop(1).any { it in OPERATORS }
    }

    fun endsWithOperator(rawInput: String): Boolean {
        val cleaned = rawInput.trimEnd()
        return cleaned.isNotEmpty() && cleaned.last() in OPERATORS
    }

    /**
     * Returns the active operand token after the last operator (used for decimal & digit validation).
     */
    fun currentOperand(rawInput: String): String {
        val lastOpIdx = rawInput.indexOfLast { it in OPERATORS }
        return if (lastOpIdx < 0) rawInput else rawInput.substring(lastOpIdx + 1)
    }

    /**
     * Evaluates either a plain number or a multi-term expression like "12 + 4,50 × 2".
     * Trailing incomplete operators (e.g. "12 + ") are safely ignored during live typing
     * so converted results stay smooth and flicker-free.
     */
    fun evaluate(
        rawInput: String,
        preferredStyle: NumberFormatStyle = NumberFormatStyle.VENEZUELAN
    ): ParseAmountResult {
        val compact = rawInput.replace(" ", "").trim()
        if (compact.isEmpty()) return ParseAmountResult.Empty

        if (!hasOperator(compact)) {
            return MoneyFormatter.parseAmount(compact, preferredStyle)
        }

        // Strip trailing incomplete operator so live conversion remains valid while typing
        val effective = compact.trimEnd { it in OPERATORS }
        if (effective.isEmpty()) return ParseAmountResult.Empty

        if (!hasOperator(effective)) {
            return MoneyFormatter.parseAmount(effective, preferredStyle)
        }

        val numbers = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        val token = StringBuilder()

        for (i in effective.indices) {
            val c = effective[i]
            if (c in OPERATORS && i > 0) {
                val parsed = MoneyFormatter.parseAmount(token.toString(), preferredStyle)
                when (parsed) {
                    is ParseAmountResult.Valid -> numbers.add(parsed.value)
                    ParseAmountResult.Empty -> return ParseAmountResult.Invalid("Expresión incompleta")
                    is ParseAmountResult.Invalid -> return parsed
                }
                token.clear()
                ops.add(normalizeOperator(c))
            } else {
                token.append(c)
            }
        }

        if (token.isNotEmpty()) {
            val parsed = MoneyFormatter.parseAmount(token.toString(), preferredStyle)
            when (parsed) {
                is ParseAmountResult.Valid -> numbers.add(parsed.value)
                ParseAmountResult.Empty -> return ParseAmountResult.Invalid("Expresión incompleta")
                is ParseAmountResult.Invalid -> return parsed
            }
        }

        if (numbers.isEmpty()) return ParseAmountResult.Empty
        if (numbers.size != ops.size + 1) {
            return ParseAmountResult.Invalid("Revisa la operación")
        }

        // Pass 1: resolve high-precedence multiplication and division
        val reducedNumbers = mutableListOf(numbers.first())
        val reducedOps = mutableListOf<Char>()

        for (i in ops.indices) {
            val op = ops[i]
            val rhs = numbers[i + 1]
            when (op) {
                '×' -> {
                    val lhs = reducedNumbers.removeAt(reducedNumbers.lastIndex)
                    reducedNumbers.add(lhs.multiply(rhs, MATH_CTX))
                }
                '÷' -> {
                    if (rhs.compareTo(BigDecimal.ZERO) == 0) {
                        return ParseAmountResult.Invalid("No se puede dividir entre cero")
                    }
                    val lhs = reducedNumbers.removeAt(reducedNumbers.lastIndex)
                    reducedNumbers.add(lhs.divide(rhs, 8, RoundingMode.HALF_UP))
                }
                else -> {
                    reducedOps.add(op)
                    reducedNumbers.add(rhs)
                }
            }
        }

        // Pass 2: resolve addition and subtraction left-to-right
        var result = reducedNumbers.first()
        for (i in reducedOps.indices) {
            val rhs = reducedNumbers[i + 1]
            result = when (reducedOps[i]) {
                '+' -> result.add(rhs, MATH_CTX)
                '-' -> result.subtract(rhs, MATH_CTX)
                else -> result
            }
        }

        return if (result < BigDecimal.ZERO) {
            ParseAmountResult.Invalid("El resultado no puede ser negativo")
        } else {
            ParseAmountResult.Valid(result.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().let {
                if (it.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else it
            })
        }
    }

    /**
     * Formats a compact expression like "12+4,5×2" with clean visual spacing "12 + 4,5 × 2".
     */
    fun formatExpressionForDisplay(rawInput: String): String {
        if (rawInput.isEmpty()) return "0"
        val sb = StringBuilder(rawInput.length + 8)
        rawInput.forEachIndexed { idx, ch ->
            if (ch in OPERATORS && idx > 0) {
                sb.append(' ').append(normalizeOperator(ch)).append(' ')
            } else if (ch != ' ') {
                sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    private fun normalizeOperator(c: Char): Char = when (c) {
        '*' -> '×'
        '/' -> '÷'
        else -> c
    }
}
