package com.kelsuita.starroad.domain

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatePeriodsTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun ms(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun monthRangeHonorsCustomMonthStart() {
        val r = DatePeriods.monthRange(ms(2026, 12, 10), monthStart = 15, zoneId = zone)
        assertEquals(ms(2026, 11, 15), r.startMs)
        assertEquals(ms(2026, 12, 15), r.endMs)
        assertTrue(r.contains(ms(2026, 11, 15)))
        assertFalse(r.contains(ms(2026, 12, 15)))
    }

    @Test
    fun monthRangeHandlesLeapYearFebruary() {
        val r = DatePeriods.monthRange(ms(2024, 2, 20), monthStart = 1, zoneId = zone)
        assertEquals(ms(2024, 2, 1), r.startMs)
        assertEquals(ms(2024, 3, 1), r.endMs)
        assertEquals(29, r.dayCount(zone))
    }

    @Test
    fun yearRangeCrossesYearBoundaryWhenMonthStartAfterFirst() {
        val r = DatePeriods.yearRange(ms(2026, 1, 5), monthStart = 10, zoneId = zone)
        assertEquals(ms(2025, 1, 10), r.startMs)
        assertEquals(ms(2026, 1, 10), r.endMs)
    }

    @Test
    fun weekRangeSupportsMondayAndSundayStart() {
        // 2026-12-23 is Wednesday
        val wed = ms(2026, 12, 23)
        val mon = DatePeriods.weekRange(wed, weekStart = 1, zoneId = zone)
        assertEquals(ms(2026, 12, 21), mon.startMs)
        assertEquals(ms(2026, 12, 28), mon.endMs)

        val sun = DatePeriods.weekRange(wed, weekStart = 7, zoneId = zone)
        assertEquals(ms(2026, 12, 20), sun.startMs)
        assertEquals(ms(2026, 12, 27), sun.endMs)
    }
}
