package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.AccountExtrasStore
import com.kelsuita.starroad.data.db.DetailEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch3DomainTest {
    @Test
    fun chinaLegalWorkdayRespectsHolidaysAndMakeupWorkdays() {
        // 2026-01-01 New Year holiday (Thursday -> NOT workday)
        assertFalse(CycleEngine.isChinaLegalWorkday(LocalDate.of(2026, 1, 1)))
        // 2026-01-04 Sunday make-up workday -> IS workday
        assertTrue(CycleEngine.isChinaLegalWorkday(LocalDate.of(2026, 1, 4)))
        // 2026-10-01 National Day -> NOT workday
        assertFalse(CycleEngine.isChinaLegalWorkday(LocalDate.of(2026, 10, 1)))
        // 2026-10-10 Saturday make-up workday -> IS workday
        assertTrue(CycleEngine.isChinaLegalWorkday(LocalDate.of(2026, 10, 10)))
    }

    @Test
    fun accountMonthlyTrendWalksBackwardFromCurrentBalance() {
        val zone = ZoneId.of("Asia/Shanghai")
        val nowMs = LocalDate.of(2026, 12, 25).atStartOfDay(zone).toInstant().toEpochMilli()
        val decExpense = DetailEntity(
            id = 1L,
            bookId = 1L,
            detailType = 0,
            timeMs = LocalDate.of(2026, 12, 10).atStartOfDay(zone).toInstant().toEpochMilli(),
            amountCents = 20_000L,
            accountAmountCents = 20_000L,
            baseCurrencyAmountCents = 20_000L,
            accountId = 10L,
        )
        val points = AccountExtrasStore.computeAccountMonthlyTrend(
            accountId = 10L,
            currentBalanceCents = 80_000L,
            allDetails = listOf(decExpense),
            months = 3,
            nowMs = nowMs,
            zoneId = zone,
        )
        assertEquals(3, points.size)
        // Dec snapshot = 80,000; Nov snapshot = 100,000 (before Dec's -20,000 expense)
        assertEquals("12月" to 80_000L, points[2])
        assertEquals("11月" to 100_000L, points[1])
        assertEquals("10月" to 100_000L, points[0])
    }
}
