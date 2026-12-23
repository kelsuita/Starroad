package com.kelsuita.starroad.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {
    @Test
    fun enforcesTwoDecimalsAndLeadingZero() {
        var s = CalculatorState()
        s = CalculatorEngine.inputDigit(s, '1')
        s = CalculatorEngine.inputDigit(s, '2')
        s = CalculatorEngine.inputDecimal(s)
        s = CalculatorEngine.inputDecimal(s) // ignored
        s = CalculatorEngine.inputDigit(s, '3')
        s = CalculatorEngine.inputDigit(s, '4')
        s = CalculatorEngine.inputDigit(s, '5') // ignored beyond 2 decimals
        assertEquals("12.34", s.expression)
        assertEquals(1234L, s.amountCentsOrNull())
    }

    @Test
    fun evaluatesChainedArithmeticAndPrecedence() {
        var s = CalculatorState("10+5")
        assertTrue(s.hasPendingOperator)
        s = CalculatorEngine.equals(s)
        assertEquals("15", s.expression)
        assertFalse(s.hasPendingOperator)
        assertEquals(1500L, s.amountCentsOrNull())

        val prec = CalculatorEngine.equals(CalculatorState("10+2×3"))
        assertEquals("16", prec.expression)

        val chain = CalculatorEngine.inputOperator(CalculatorState("12+8"), '÷')
        assertEquals("20÷", chain.expression)
        val res = CalculatorEngine.equals(CalculatorEngine.inputDigit(chain, '4'))
        assertEquals("5", res.expression)
    }

    @Test
    fun handlesDivideByZeroAndBackspaceClear() {
        val err = CalculatorEngine.equals(CalculatorState("10÷0"))
        assertTrue(err.error)
        assertNull(err.amountCentsOrNull())

        val recovered = CalculatorEngine.inputDigit(err, '5')
        assertFalse(recovered.error)
        assertEquals("5", recovered.expression)

        assertEquals("0", CalculatorEngine.backspace(CalculatorState("5")).expression)
        assertEquals("12", CalculatorEngine.backspace(CalculatorState("123")).expression)
        assertEquals("0", CalculatorEngine.clear().expression)
    }
}
