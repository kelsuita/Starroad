package com.kelsuita.starroad

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.IdListCodec
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.domain.TagCodec
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditFixesTest {
    @Test
    fun tagAndIdListCodecsHandleMixedSeparators() {
        assertEquals(listOf("出差", "报销"), TagCodec.splitTagNames("出差、报销"))
        assertEquals(listOf(1L, 2L, 3L), TagCodec.parseTagIds("[1]#[2]，3"))
        assertEquals("1,2", TagCodec.encodeTagIds(listOf(1L, 2L, 1L)))
        assertEquals("[1]#[2]", IdListCodec.encode(listOf(1L, 2L)))
        assertEquals(listOf(1L, 2L), IdListCodec.parse("[1]#[2]"))
    }

    @Test
    fun detailFilterMatchesMultiTagsAndNoTag() {
        val multi = DetailEntity(
            id = 1,
            bookId = 1,
            timeMs = 1000,
            detailType = 0,
            amountCents = 100,
            tagId = 5,
            tagIds = "5,6",
            tagName = "a,b",
        )
        val noTag = DetailEntity(
            id = 2,
            bookId = 1,
            timeMs = 2000,
            detailType = 0,
            amountCents = 100,
            tagId = 0,
            tagName = null,
        )
        assertEquals(
            listOf(1L),
            DetailFilterEngine.filter(listOf(multi, noTag), DetailFilterCriteria(tagIds = setOf(6L))).map { it.id },
        )
        assertEquals(
            listOf(2L),
            DetailFilterEngine.filter(listOf(multi, noTag), DetailFilterCriteria(tagIds = setOf(0L))).map { it.id },
        )
        assertEquals(
            listOf(2L),
            DetailFilterEngine.filter(listOf(multi, noTag), DetailFilterCriteria(onlyNoTag = true)).map { it.id },
        )
    }

    @Test
    fun chartTagDimensionSplitsMultiTags() {
        val d = DetailEntity(
            id = 1,
            bookId = 1,
            timeMs = 1000,
            detailType = 0,
            amountCents = 1000,
            tagId = 5,
            tagIds = "5,6",
            tagName = "出差,报销",
        )
        val b = ChartEngine.computeBreakdown(listOf(d), 0, ChartDimension.TAG, null)
        assertEquals(mapOf("出差" to 1000L, "报销" to 1000L), b.slices.associate { it.label to it.amountCents })
    }

    @Test
    fun cycleInstallmentCustomScheduleOverridesPeriod() {
        val plan = CyclePlanEntity(
            bookId = 1,
            name = "p",
            cycleType = CycleEngine.CYCLE_CONSUME_INSTALLMENT,
            amountCents = 12000,
            totalCount = 3,
            startTimeMs = 0,
            customScheduleJson = "[{\"index\":0,\"principalCents\":5000,\"feeCents\":100}]",
        )
        val schedule = CycleEngine.installmentSchedule(plan, ZoneId.of("UTC"))
        assertEquals(5000L, schedule[0].principalCents)
        assertEquals(100L, schedule[0].feeCents)
        assertEquals(4000L, schedule[1].principalCents)
    }

    @Test
    fun negativeNonCreditBalanceReducesAssets() {
        val accounts = listOf(
            AccountEntity(id = 1, name = "A", type = 0, isRecordNetAssets = 1),
            AccountEntity(id = 2, name = "B", type = 1, isRecordNetAssets = 1),
        )
        val balances = mapOf(1L to 10000L, 2L to -3000L)
        val net = NetAssetsCalculator.compute(accounts, balances)
        assertEquals(7000L, net.totalAssetsCents)
        assertEquals(0L, net.totalLiabilitiesCents)
        assertEquals(7000L, net.netAssetsCents)
    }

    @Test
    fun monthlyTrendHonorsCustomMonthStart() {
        val zone = ZoneId.of("UTC")
        val anchor = LocalDate.of(2026, 3, 10)
        val msFeb20 = LocalDate.of(2026, 2, 20).atStartOfDay(zone).toInstant().toEpochMilli()
        val msMar10 = LocalDate.of(2026, 3, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        val d1 = DetailEntity(id = 1, bookId = 1, timeMs = msFeb20, detailType = 0, amountCents = 1000)
        val d2 = DetailEntity(id = 2, bookId = 1, timeMs = msMar10, detailType = 0, amountCents = 2000)
        val points = ChartEngine.computeMonthlyTrend(
            details = listOf(d1, d2),
            anchorDate = anchor,
            mode = ChartPeriodMode.MONTH,
            monthStart = 15,
            zoneId = zone,
        )
        assertEquals(3000L, points.last().expenseCents)
    }

    @Test
    fun balanceCalculatorHandlesAccount2AndCreditCommitments() {
        val accounts = listOf(
            AccountEntity(id = 1, name = "Wallet", type = 0, isRecordNetAssets = 1),
            AccountEntity(id = 2, name = "Credit", type = 2, isRecordNetAssets = 1),
        )
        val details = listOf(
            DetailEntity(
                id = 1,
                bookId = 1,
                timeMs = 1,
                detailType = 2,
                amountCents = 5000,
                accountId = 1,
                accountAmountCents = 5000,
                account2Id = 2,
                accountAmount2Cents = 5000,
            ),
        )
        val balances = BalanceCalculator.computeBalances(accounts, details)
        assertEquals(-5000L, balances[1L])
        assertEquals(5000L, balances[2L])
        assertTrue(balances.isNotEmpty())
    }
}
