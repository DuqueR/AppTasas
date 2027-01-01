package com.example

import com.example.domain.ExpressionEvaluator
import com.example.domain.MoneyFormatter
import com.example.domain.ParseAmountResult
import com.example.domain.model.NumberFormatStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExpressionEvaluatorTest {

    @Test
    fun evaluatesSimpleAdditionAndSubtractionWithVenezuelanDecimals() {
        val addResult = ExpressionEvaluator.evaluate("12,50+4,25", NumberFormatStyle.VENEZUELAN)
        assertTrue(addResult is ParseAmountResult.Valid)
        assertEquals(0, (addResult as ParseAmountResult.Valid).value.compareTo(BigDecimal("16.75")))

        val subResult = ExpressionEvaluator.evaluate("50-12,50", NumberFormatStyle.VENEZUELAN)
        assertTrue(subResult is ParseAmountResult.Valid)
        assertEquals(0, (subResult as ParseAmountResult.Valid).value.compareTo(BigDecimal("37.50")))
    }

    @Test
    fun respectsMultiplicationAndDivisionPrecedence() {
        val result = ExpressionEvaluator.evaluate("10+2×5", NumberFormatStyle.VENEZUELAN)
        assertTrue(result is ParseAmountResult.Valid)
        assertEquals(0, (result as ParseAmountResult.Valid).value.compareTo(BigDecimal("20")))

        val mixed = ExpressionEvaluator.evaluate("100-20÷4+3×2", NumberFormatStyle.INTERNATIONAL)
        assertTrue(mixed is ParseAmountResult.Valid)
        assertEquals(0, (mixed as ParseAmountResult.Valid).value.compareTo(BigDecimal("101")))
    }

    @Test
    fun ignoresTrailingOperatorForLiveTypingConversion() {
        val result = ExpressionEvaluator.evaluate("12+4,50+", NumberFormatStyle.VENEZUELAN)
        assertTrue(result is ParseAmountResult.Valid)
        assertEquals(0, (result as ParseAmountResult.Valid).value.compareTo(BigDecimal("16.50")))
        assertTrue(ExpressionEvaluator.hasOperator("12+4,50+"))
        assertTrue(ExpressionEvaluator.endsWithOperator("12+4,50+"))
        assertEquals("", ExpressionEvaluator.currentOperand("12+4,50+"))
    }

    @Test
    fun rejectsNegativeResultsAndDivisionByZero() {
        assertTrue(ExpressionEvaluator.evaluate("5-10", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
        assertTrue(ExpressionEvaluator.evaluate("10÷0", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Invalid)
        assertTrue(ExpressionEvaluator.evaluate("", NumberFormatStyle.VENEZUELAN) is ParseAmountResult.Empty)
    }

    @Test
    fun formatsExpressionForReadableDisplay() {
        assertEquals("12 + 4,50 × 2", ExpressionEvaluator.formatExpressionForDisplay("12+4,50×2"))
        assertEquals("0", ExpressionEvaluator.formatExpressionForDisplay(""))
        assertFalse(ExpressionEvaluator.hasOperator("124,50"))
        assertEquals("4,50", ExpressionEvaluator.currentOperand("12+4,50"))
    }

    @Test
    fun formatsCleanPagoMovilAmountsWithAndWithoutDecimals() {
        val amount = BigDecimal("12584.20")
        assertEquals(
            "12584,20",
            MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.VENEZUELAN, includeDecimals = true)
        )
        assertEquals(
            "12584",
            MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.VENEZUELAN, includeDecimals = false)
        )
        assertEquals(
            "12584.20",
            MoneyFormatter.formatForPagoMovil(amount, NumberFormatStyle.INTERNATIONAL, includeDecimals = true)
        )
        assertEquals(
            "12585",
            MoneyFormatter.formatForPagoMovil(BigDecimal("12584.60"), NumberFormatStyle.VENEZUELAN, includeDecimals = false)
        )
    }
}
