package com.kelsuita.starroad

import com.kelsuita.starroad.data.BackupData
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.domain.BudgetEngine
import com.kelsuita.starroad.domain.BudgetFilterSpec
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.HomeSummaryCalculator
import com.kelsuita.starroad.domain.NetAssetsSummary
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2CRulesTest {
    private val utc = ZoneOffset.UTC

    private fun ms(y: Int, m: Int, d: Int, h: Int = 10): Long =
        LocalDateTime.of(y, m, d, h, 0, 0).toInstant(utc).toEpochMilli()

    @Test
    fun budgetIncludesNotIncludeAndExcludesReimbursementAndBx() {
        val budget = BudgetItemEntity(
            id = 1, bookId = 1, name = "Monthly", amountCents = 100000L,
            detailType = BudgetEngine.DETAIL_EXPENSE, type = BudgetEngine.TYPE_MONTH, isRepeat = 1,
        )
        val details = listOf(
            // Normal expense: 20000 - 2000 refund = 18000
            DetailEntity(id = 1, bookId = 1, timeMs = ms(2026, 3, 5), detailType = 0, amountCents = 20000, refundAmountCents = 2000, smallTypeId = 10, accountId = 1, tagId = 0),
            // isNotInclude = 1 -> MUST be included in budget spent!
            DetailEntity(id = 2, bookId = 1, timeMs = ms(2026, 3, 6), detailType = 0, amountCents = 5000, isNotInclude = 1, smallTypeId = 10, accountId = 1, tagId = 7),
            // isReimbursement = 1 -> EXCLUDED from budget
            DetailEntity(id = 3, bookId = 1, timeMs = ms(2026, 3, 7), detailType = 0, amountCents = 9000, isReimbursement = 1, smallTypeId = 10, accountId = 1),
            // bx = 1 -> EXCLUDED
            DetailEntity(id = 4, bookId = 1, timeMs = ms(2026, 3, 8), detailType = 0, amountCents = 8000, bx = 1, smallTypeId = 10, accountId = 1),
            // Income for balance goal test
            DetailEntity(id = 5, bookId = 1, timeMs = ms(2026, 3, 10), detailType = 1, amountCents = 50000, accountId = 1),
        )
        val progress = BudgetEngine.evaluate(
            budget, BudgetFilterSpec(), details, nowMs = ms(2026, 3, 10), monthStart = 1, weekStart = 1, zoneId = utc,
        )
        assertEquals(23000L, progress.usedCents)
        assertEquals(77000L, progress.remainingCents)

        // Tag sentinel 0L matches untagged only
        val noTagProgress = BudgetEngine.evaluate(
            budget, BudgetFilterSpec(tagIds = setOf(0L)), details, nowMs = ms(2026, 3, 10), monthStart = 1, weekStart = 1, zoneId = utc,
        )
        assertEquals(18000L, noTagProgress.usedCents)

        // Balance goal: income (50000) - expense (23000) = 27000
        val balanceGoal = budget.copy(detailType = BudgetEngine.DETAIL_BALANCE, amountCents = 30000L)
        val balProgress = BudgetEngine.evaluate(
            balanceGoal, BudgetFilterSpec(), details, nowMs = ms(2026, 3, 10), monthStart = 1, weekStart = 1, zoneId = utc,
        )
        assertEquals(27000L, balProgress.usedCents)

        // HomeSummaryCalculator budget metrics wire directly to defaultBudget
        assertEquals(progress.remainingCents, HomeSummaryCalculator.metricValue(
            HomeMetric.REMAINING_BUDGET, details, NetAssetsSummary(0, 0, 0), ms(2026, 3, 10), zoneId = utc, defaultBudget = progress,
        ))
        assertEquals(progress.dailyAvailableCents, HomeSummaryCalculator.metricValue(
            HomeMetric.REMAINING_DAILY_BUDGET, details, NetAssetsSummary(0, 0, 0), ms(2026, 3, 10), zoneId = utc, defaultBudget = progress,
        ))
    }

    @Test
    fun budgetCarryOverAndTransferSemantics() {
        val janStart = ms(2026, 1, 1, 0)
        val febStart = ms(2026, 2, 1, 0)
        val marStart = ms(2026, 3, 1, 0)
        val budget = BudgetItemEntity(
            id = 1, bookId = 1, name = "Food", amountCents = 10000L,
            detailType = BudgetEngine.DETAIL_EXPENSE, type = BudgetEngine.TYPE_MONTH,
            isRepeat = 1, isCarryOver = 1, nextCarryOverTimeMs = febStart,
        )
        val details = listOf(
            // Jan spent 6000 -> +4000 surplus
            DetailEntity(id = 1, bookId = 1, timeMs = ms(2026, 1, 10), detailType = 0, amountCents = 6000),
            // Feb spent 15000 -> 4000 + 10000 - 15000 = -1000 negative carry-over
            DetailEntity(id = 2, bookId = 1, timeMs = ms(2026, 2, 10), detailType = 0, amountCents = 15000),
        )
        val settled = BudgetEngine.settleCarryOver(
            budget, BudgetFilterSpec(), details, nowMs = marStart + 1000L, monthStart = 1, weekStart = 1, zoneId = utc,
        )
        assertEquals(-1000L, settled.carryOverAmountCents)
        assertTrue(settled.nextCarryOverTimeMs > marStart)

        // Transfer clears expired transfer amounts before moving funds
        val from = budget.copy(id = 1, transferAmountCents = 999L, transferValidTimeMs = janStart)
        val to = budget.copy(id = 2, transferAmountCents = 500L, transferValidTimeMs = janStart)
        val pair = BudgetEngine.planTransfer(from, to, 2000L, nowMs = marStart, monthStart = 1, weekStart = 1, zoneId = utc)
        assertNotNull(pair)
        assertEquals(-2000L, pair!!.first.transferAmountCents)
        assertEquals(2000L, pair.second.transferAmountCents)
        assertEquals(2000L + 10000L, BudgetEngine.availableCents(pair.second, marStart + 1000L))
    }

    @Test
    fun backupDataSupportsV1V2AndV3Templates() {
        val v2 = BackupData.fromJson("""{"format":"starroad-backup","version":2,"exportedAtMs":123}""")
        assertEquals(2, v2.version)
        assertTrue(v2.templates.isEmpty())

        val v3 = BackupData(
            version = BackupData.VERSION,
            exportedAtMs = 789,
            templates = listOf(TemplateEntity(id = 5, bookId = 1, name = "Coffee", amountCents = 2500L)),
        )
        val decoded = BackupData.fromJson(BackupData.toJson(v3))
        assertEquals(3, decoded.version)
        assertEquals(1, decoded.templates.size)
        assertEquals("Coffee", decoded.templates.first().name)
    }
}
