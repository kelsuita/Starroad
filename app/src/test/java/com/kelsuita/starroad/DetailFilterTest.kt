package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailFilterTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun ms(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L

    private fun sampleDetails(): List<DetailEntity> = listOf(
        DetailEntity(id = 1, bookId = 1, timeMs = ms(2026, 12, 20), detailType = 0, amountCents = 5000, refundAmountCents = 1000, accountId = 1, smallTypeName = "午餐", shopName = "麦当劳", remark = "汉堡"),
        DetailEntity(id = 2, bookId = 1, timeMs = ms(2026, 12, 20), detailType = 1, amountCents = 10000, accountId = 2, smallTypeName = "薪资", tagName = "固定"),
        DetailEntity(id = 3, bookId = 1, timeMs = ms(2026, 11, 5), detailType = 2, amountCents = 2000, accountId = 1, account2Id = 2, smallTypeName = "账户互转"),
        DetailEntity(id = 4, bookId = 1, timeMs = ms(2026, 11, 5), detailType = 4, amountCents = 1000, accountId = 1, smallTypeName = "退款"),
        DetailEntity(id = 5, bookId = 1, timeMs = ms(2025, 6, 1), detailType = 0, amountCents = 3000, accountId = 1, isPre = 1, smallTypeName = "预付"),
        DetailEntity(id = 6, bookId = 1, timeMs = ms(2025, 6, 1), detailType = 0, amountCents = 4000, accountId = 1, isDeleted = 1, smallTypeName = "已删"),
    )

    @Test
    fun filtersByKeywordTypeAccountAndFlags() {
        val list = sampleDetails()
        // Default hides deleted, pre, and system records (sorted by timeMs DESC, id DESC)
        assertEquals(listOf(2L, 1L, 3L), DetailFilterEngine.filter(list, DetailFilterCriteria()).map { it.id })
        // Show system records
        assertEquals(listOf(2L, 1L, 4L, 3L), DetailFilterEngine.filter(list, DetailFilterCriteria(hideSystem = false)).map { it.id })
        // Only pre
        assertEquals(listOf(5L), DetailFilterEngine.filter(list, DetailFilterCriteria(onlyPre = true)).map { it.id })
        // Keyword matches shop/tag/remark
        assertEquals(listOf(1L), DetailFilterEngine.filter(list, DetailFilterCriteria(keyword = "麦当劳")).map { it.id })
        assertEquals(listOf(2L), DetailFilterEngine.filter(list, DetailFilterCriteria(keyword = "固定")).map { it.id })
        // Account matches account2Id for transfers
        assertEquals(listOf(2L, 3L), DetailFilterEngine.filter(list, DetailFilterCriteria(accountIds = setOf(2L))).map { it.id })
        // Amount range
        assertEquals(listOf(2L, 1L), DetailFilterEngine.filter(list, DetailFilterCriteria(minAmountCents = 5000L)).map { it.id })
    }

    @Test
    fun groupsByDayMonthAndYearWithRefundSubtracted() {
        val active = DetailFilterEngine.filter(sampleDetails(), DetailFilterCriteria())
        val days = DetailFilterEngine.groupByDay(active, zone)
        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 12, 20), days[0].date)
        assertEquals(4000L, days[0].expenseCents)
        assertEquals(10000L, days[0].incomeCents)
        assertEquals(6000L, days[0].balanceCents)

        val months = DetailFilterEngine.groupByMonth(active, zone)
        assertEquals(2, months.size)
        assertEquals("2026-12", months[0].key)
        assertEquals("2026-11", months[1].key)

        val years = DetailFilterEngine.groupByYear(active, zone)
        assertEquals(1, years.size)
        assertEquals("2026", years[0].key)
    }
}
