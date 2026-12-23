package com.kelsuita.starroad.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Half-open epoch-millisecond interval `[startMs, endMs)`. */
data class PeriodRange(val startMs: Long, val endMs: Long) {
    fun contains(timeMs: Long): Boolean = timeMs in startMs until endMs

    fun dayCount(zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val start = Instant.ofEpochMilli(startMs).atZone(zoneId).toLocalDate()
        val end = Instant.ofEpochMilli(endMs).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(1)
    }
}

/**
 * Date range helpers honoring custom `month_start` (1..28) and `week_start` (1=Mon .. 7=Sun).
 */
object DatePeriods {
    fun clampMonthStart(monthStart: Int): Int = monthStart.coerceIn(1, 28)

    fun clampWeekStart(weekStart: Int): Int = weekStart.coerceIn(1, 7)

    fun localDateOf(timeMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timeMs).atZone(zoneId).toLocalDate()

    fun startOfDayMs(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun dayRange(anchorMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): PeriodRange {
        val day = localDateOf(anchorMs, zoneId)
        return PeriodRange(startOfDayMs(day, zoneId), startOfDayMs(day.plusDays(1), zoneId))
    }

    fun weekRange(
        anchorMs: Long,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange {
        val day = localDateOf(anchorMs, zoneId)
        val firstDay = DayOfWeek.of(clampWeekStart(weekStart))
        val delta = (day.dayOfWeek.value - firstDay.value + 7) % 7
        val start = day.minusDays(delta.toLong())
        return PeriodRange(startOfDayMs(start, zoneId), startOfDayMs(start.plusDays(7), zoneId))
    }

    fun monthRange(
        anchorMs: Long,
        monthStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange {
        val startDay = clampMonthStart(monthStart)
        val day = localDateOf(anchorMs, zoneId)
        val start = if (day.dayOfMonth >= startDay) {
            day.withDayOfMonth(startDay)
        } else {
            day.minusMonths(1).withDayOfMonth(startDay)
        }
        val end = start.plusMonths(1).withDayOfMonth(startDay)
        return PeriodRange(startOfDayMs(start, zoneId), startOfDayMs(end, zoneId))
    }

    fun yearRange(
        anchorMs: Long,
        monthStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange {
        val startDay = clampMonthStart(monthStart)
        val day = localDateOf(anchorMs, zoneId)
        val start = if (day.monthValue > 1 || day.dayOfMonth >= startDay) {
            LocalDate.of(day.year, 1, startDay)
        } else {
            LocalDate.of(day.year - 1, 1, startDay)
        }
        val end = start.plusYears(1)
        return PeriodRange(startOfDayMs(start, zoneId), startOfDayMs(end, zoneId))
    }

    fun elapsedDaysInPeriod(
        range: PeriodRange,
        anchorMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Int {
        val start = Instant.ofEpochMilli(range.startMs).atZone(zoneId).toLocalDate()
        val end = Instant.ofEpochMilli(range.endMs).atZone(zoneId).toLocalDate()
        val today = localDateOf(anchorMs, zoneId)
        return when {
            today.isBefore(start) -> 1
            !today.isBefore(end) -> ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(1)
            else -> ChronoUnit.DAYS.between(start, today).toInt() + 1
        }
    }
}
