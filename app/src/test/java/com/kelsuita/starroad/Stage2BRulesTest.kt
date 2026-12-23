package com.kelsuita.starroad

import com.kelsuita.starroad.data.ChartCardIds
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2BRulesTest {
    private val utc = ZoneOffset.UTC

    private fun ms(y: Int, m: Int, d: Int, h: Int = 10): Long =
        LocalDateTime.of(y, m, d, h, 0, 0).toInstant(utc).toEpochMilli()

    private fun sampleDetails(): List<DetailEntity> = listOf(
        // Eligible expense with refund -> net 8000
        DetailEntity(
            id = 1, bookId = 1, timeMs = ms(2026, 3, 5), detailType = 0,
            amountCents = 10000, refundAmountCents = 2000,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 101, smallTypeName = "Lunch",
            tagId = 0, shopId = 201, shopName = "Cafe", accountId = 1,
        ),
        // Eligible expense with isReimbursement = 1 -> MUST be included in charts!
        DetailEntity(
            id = 2, bookId = 1, timeMs = ms(2026, 3, 6), detailType = 0,
            amountCents = 5000, isReimbursement = 1,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 102, smallTypeName = "Dinner",
            tagId = 301, tagName = "Work", shopId = 0, accountId = 2,
            memberAmount = "Alice:50.00",
        ),
        // Excluded: isNotInclude = 1
        DetailEntity(
            id = 3, bookId = 1, timeMs = ms(2026, 3, 7), detailType = 0,
            amountCents = 9999, isNotInclude = 1,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 101, smallTypeName = "Lunch",
            accountId = 1,
        ),
        // Excluded: bx = 1 (pending reimbursement)
        DetailEntity(
            id = 4, bookId = 1, timeMs = ms(2026, 3, 8), detailType = 0,
            amountCents = 7777, bx = 1,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 101, smallTypeName = "Lunch",
            accountId = 1,
        ),
        // Excluded: isPre = 1
        DetailEntity(
            id = 5, bookId = 1, timeMs = ms(2026, 3, 9), detailType = 0,
            amountCents = 6666, isPre = 1,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 101, smallTypeName = "Lunch",
            accountId = 1,
        ),
        // Eligible income
        DetailEntity(
            id = 6, bookId = 1, timeMs = ms(2026, 3, 10), detailType = 1,
            amountCents = 30000,
            bigTypeId = 20, bigTypeName = "Salary", smallTypeId = 201, smallTypeName = "Pay",
            accountId = 1,
        ),
        // Previous month expense for comparison
        DetailEntity(
            id = 7, bookId = 1, timeMs = ms(2026, 2, 10), detailType = 0,
            amountCents = 10000,
            bigTypeId = 10, bigTypeName = "Food", smallTypeId = 101, smallTypeName = "Lunch",
            accountId = 1,
        ),
    )

    @Test
    fun breakdownAcrossAllSixDimensionsAndNoneVisibility() {
        val details = sampleDetails()
        val range = DatePeriods.monthRange(ms(2026, 3, 1), 1, utc)
        val accounts = mapOf(1L to "Cash", 2L to "Card")

        // Small category: Lunch (8000 net) + Dinner (5000 incl. isReimbursement) = 13000
        val small = ChartEngine.computeBreakdown(details, 0, ChartDimension.SMALL_CATEGORY, range, accounts)
        assertEquals(13000L, small.visibleTotalCents)
        assertEquals(13000L, small.grandTotalCents)
        assertEquals(2, small.slices.size)
        assertEquals("Lunch", small.slices[0].label)
        assertEquals(8000L, small.slices[0].amountCents)
        assertEquals("Dinner", small.slices[1].label)
        assertEquals(5000L, small.slices[1].amountCents)

        // Big category: Food = 13000
        val big = ChartEngine.computeBreakdown(details, 0, ChartDimension.BIG_CATEGORY, range, accounts)
        assertEquals(1, big.slices.size)
        assertEquals(13000L, big.slices[0].amountCents)

        // Tag: hide "无标签" keeps grandTotalCents = 13000, visibleTotalCents = 5000
        val tagHidden = ChartEngine.computeBreakdown(
            details, 0, ChartDimension.TAG, range, accounts, showTagNone = false,
        )
        assertEquals(13000L, tagHidden.grandTotalCents)
        assertEquals(5000L, tagHidden.visibleTotalCents)
        assertEquals(1, tagHidden.slices.size)
        assertEquals("Work", tagHidden.slices[0].label)

        // Shop: hide "无商家" keeps grandTotalCents = 13000, visibleTotalCents = 8000
        val shopHidden = ChartEngine.computeBreakdown(
            details, 0, ChartDimension.SHOP, range, accounts, showShopNone = false,
        )
        assertEquals(13000L, shopHidden.grandTotalCents)
        assertEquals(8000L, shopHidden.visibleTotalCents)
        assertEquals("Cafe", shopHidden.slices[0].label)

        // Member
        val member = ChartEngine.computeBreakdown(
            details, 0, ChartDimension.MEMBER, range, accounts, defaultMemberName = "Me",
        )
        assertEquals(2, member.slices.size)
        assertEquals("Me", member.slices[0].label)
        assertEquals("Alice", member.slices[1].label)

        // Account
        val acc = ChartEngine.computeBreakdown(details, 0, ChartDimension.ACCOUNT, range, accounts)
        assertEquals(2, acc.slices.size)
        assertEquals("Cash", acc.slices[0].label)
        assertEquals("Card", acc.slices[1].label)
    }

    @Test
    fun drillDownFilterMatchesChartSliceExactly() {
        val details = sampleDetails()
        val range = DatePeriods.monthRange(ms(2026, 3, 1), 1, utc)
        val noTagFiltered = DetailFilterEngine.filter(
            details,
            DetailFilterCriteria(
                range = range,
                detailTypes = setOf(0),
                onlyNoTag = true,
                excludeNotInclude = true,
                excludeBx = true,
            ),
        )
        assertEquals(1, noTagFiltered.size)
        assertEquals(8000L, ChartEngine.netAmountCents(noTagFiltered.first()))
    }

    @Test
    fun trendAndSummaryHonorCustomWeekAndMonthStarts() {
        val details = sampleDetails()
        val anchor = LocalDate.of(2026, 3, 10)

        val prevWeekMon = ChartEngine.computeTrend(
            details, ChartPeriodMode.WEEK, LocalDate.of(2026, 3, 6), monthStart = 1, weekStart = 1, zoneId = utc,
        )
        assertEquals(7, prevWeekMon.size)
        assertEquals(13000L, prevWeekMon.sumOf { it.expenseCents })
        assertEquals(0L, prevWeekMon.sumOf { it.incomeCents })

        val weekSunStart = ChartEngine.computeTrend(details, ChartPeriodMode.WEEK, anchor, monthStart = 1, weekStart = 7, zoneId = utc)
        assertEquals(7, weekSunStart.size)
        assertEquals(0L, weekSunStart.sumOf { it.expenseCents })
        assertEquals(30000L, weekSunStart.sumOf { it.incomeCents })

        val yearPoints = ChartEngine.computeTrend(details, ChartPeriodMode.YEAR, anchor, monthStart = 1, weekStart = 1, zoneId = utc)
        assertEquals(12, yearPoints.size)
        assertEquals(10000L, yearPoints[1].expenseCents) // Feb
        assertEquals(13000L, yearPoints[2].expenseCents) // Mar
        assertEquals(30000L, yearPoints[2].incomeCents)

        val summary = ChartEngine.computeSummary(
            details, ChartPeriodMode.MONTH, anchor, monthStart = 1, weekStart = 1, nowMs = ms(2026, 3, 10), zoneId = utc,
        )
        assertEquals(13000L, summary.expenseCents)
        assertEquals(30000L, summary.incomeCents)
        assertEquals(17000L, summary.balanceCents)
        assertEquals(1300L, summary.dailyAvgExpenseCents) // 13000 / 10 days
        assertEquals(3000L, summary.dailyAvgIncomeCents)
        assertEquals(10000L, summary.prevExpenseCents)
        assertEquals(1L, summary.topExpense?.id)
        assertEquals(6L, summary.topIncome?.id)
    }

    @Test
    fun displaySettingsBackwardCompatibleWithoutChartField() {
        val oldJson = """{"home":{},"dataDisplay":{},"features":{}}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<DisplaySettings>(oldJson)
        assertTrue(decoded.chart.showSummary)
        assertTrue(decoded.chart.showTagNone)
        assertTrue(decoded.chart.showShopNone)
        assertEquals(ChartCardIds.defaultOrder, decoded.chart.cardOrder)
    }
}
