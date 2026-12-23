package com.kelsuita.starroad.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun yuanToCentsUsesHalfUpAndAvoidsFloatLoss() {
        assertEquals(6L, Money.yuanToCents(0.06))
        assertEquals(190L, Money.yuanToCents(1.90))
        assertEquals(1234L, Money.yuanToCents(12.34))
        assertEquals(1562768L, Money.yuanToCents(15627.68))
        assertEquals(124L, Money.yuanToCents(1.235))
        assertEquals(-8589L, Money.yuanToCents(-85.89))
        assertEquals(0L, Money.yuanToCents(null))
        assertEquals(0L, Money.yuanToCents(Double.NaN))
    }

    @Test
    fun yuanStringToCentsParsesValidAndRejectsInvalid() {
        assertEquals(10050L, Money.yuanStringToCents("100.5"))
        assertEquals(-636L, Money.yuanStringToCents("-6.36"))
        assertNull(Money.yuanStringToCents(""))
        assertNull(Money.yuanStringToCents("abc"))
    }

    @Test
    fun currencyConversionMatchesRate() {
        assertEquals(674L, Money.convertToBaseCents(100L, 6.7391))
        assertEquals(1280L, Money.convertToBaseCents(190L, 6.7391))
        assertEquals(100L, Money.convert(100L, 1.0, 1.0))
    }

    @Test
    fun formatRespectsMaskGroupingAndSign() {
        assertEquals("¥15,627.68", Money.format(1562768L))
        assertEquals("¥15627.68", Money.format(1562768L, grouping = false))
        assertEquals("+¥10.00", Money.format(1000L, showPlus = true))
        assertEquals("-¥6.36", Money.format(-636L))
        assertEquals("$1.90", Money.format(190L, currencyCode = "USD"))
        assertEquals("****", Money.format(1562768L, hidden = true))
    }
}
