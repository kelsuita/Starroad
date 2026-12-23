package com.kelsuita.starroad

import com.kelsuita.starroad.data.BackupData
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.DetailValidationError
import com.kelsuita.starroad.domain.DetailValidator
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2ARulesTest {
    private val utc = ZoneOffset.UTC

    private fun ms(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min, 0).toInstant(utc).toEpochMilli()

    private fun dateTuple(epochMs: Long): Triple<Int, Int, Int> {
        val dt = Instant.ofEpochMilli(epochMs).atZone(utc)
        return Triple(dt.year, dt.monthValue, dt.dayOfMonth)
    }

    @Test
    fun cycleAdvanceAllFrequenciesAndMonthEndAnchoring() {
        val anchorJan31 = ms(2026, 1, 31, 8, 30)
        val monthly = CyclePlanEntity(
            bookId = 1,
            name = "Rent",
            frequencyType = CycleEngine.FREQ_MONTHLY,
            startTimeMs = anchorJan31,
            nextRunTimeMs = anchorJan31,
        )
        val feb = CycleEngine.advanceNextRun(monthly, anchorJan31, utc)
        assertEquals(Triple(2026, 2, 28), dateTuple(feb))
        val mar = CycleEngine.advanceNextRun(monthly, feb, utc)
        assertEquals(Triple(2026, 3, 31), dateTuple(mar))

        val daily = monthly.copy(frequencyType = CycleEngine.FREQ_DAILY)
        assertEquals(Triple(2026, 2, 1), dateTuple(CycleEngine.advanceNextRun(daily, anchorJan31, utc)))

        val weekly = monthly.copy(frequencyType = CycleEngine.FREQ_WEEKLY)
        assertEquals(Triple(2026, 2, 7), dateTuple(CycleEngine.advanceNextRun(weekly, anchorJan31, utc)))

        val quarterly = monthly.copy(frequencyType = CycleEngine.FREQ_QUARTERLY)
        assertEquals(Triple(2026, 4, 30), dateTuple(CycleEngine.advanceNextRun(quarterly, anchorJan31, utc)))

        val yearly = monthly.copy(frequencyType = CycleEngine.FREQ_YEARLY)
        assertEquals(Triple(2027, 1, 31), dateTuple(CycleEngine.advanceNextRun(yearly, anchorJan31, utc)))

        val custom = monthly.copy(frequencyType = CycleEngine.FREQ_CUSTOM_DAYS, customIntervalDays = 10)
        assertEquals(Triple(2026, 2, 10), dateTuple(CycleEngine.advanceNextRun(custom, anchorJan31, utc)))

        // 2026-01-30 is Friday -> next weekday must be Monday 2026-02-02
        val friday = ms(2026, 1, 30, 8, 30)
        val weekdays = monthly.copy(frequencyType = CycleEngine.FREQ_WEEKDAYS, startTimeMs = friday)
        assertEquals(Triple(2026, 2, 2), dateTuple(CycleEngine.advanceNextRun(weekdays, friday, utc)))
    }

    @Test
    fun cycleEndModesAndPausedSkipCatchUp() {
        val start = ms(2026, 1, 1)
        val planCount = CyclePlanEntity(
            bookId = 1,
            name = "Sub",
            amountCents = 1000L,
            frequencyType = CycleEngine.FREQ_MONTHLY,
            startTimeMs = start,
            nextRunTimeMs = start,
            endMode = CycleEngine.END_BY_COUNT,
            totalCount = 3,
        )
        val (execs, after) = CycleEngine.collectDueExecutions(planCount, ms(2026, 6, 1), zoneId = utc)
        assertEquals(3, execs.size)
        assertEquals(3, after.executedCount)
        assertTrue(CycleEngine.isFinished(after))

        val planDate = planCount.copy(endMode = CycleEngine.END_BY_DATE, endTimeMs = ms(2026, 2, 15))
        val (dateExecs, dateAfter) = CycleEngine.collectDueExecutions(planDate, ms(2026, 6, 1), zoneId = utc)
        assertEquals(2, dateExecs.size)
        assertTrue(CycleEngine.isFinished(dateAfter))

        val paused = planCount.copy(endMode = CycleEngine.END_NEVER, isPaused = 1)
        val (pausedExecs, pausedAfter) = CycleEngine.collectDueExecutions(paused, ms(2026, 3, 15), zoneId = utc)
        assertTrue(pausedExecs.isEmpty())
        assertEquals(0, pausedAfter.executedCount)
        assertEquals(Triple(2026, 4, 1), dateTuple(pausedAfter.nextRunTimeMs))
    }

    @Test
    fun installmentScheduleAndCreditCommitment() {
        val start = ms(2026, 1, 15)
        val planFirstRem = CyclePlanEntity(
            bookId = 1,
            cycleType = CycleEngine.CYCLE_CONSUME_INSTALLMENT,
            name = "Phone",
            amountCents = 10000L,
            handlingFeeCents = 100L,
            handlingFeeMode = 0,
            remainderMode = 0,
            feeInCreditLimit = 1,
            includeRemainingInAccount = 1,
            totalCount = 3,
            executedCount = 1,
            startTimeMs = start,
            nextRunTimeMs = ms(2026, 2, 15),
            endMode = CycleEngine.END_BY_COUNT,
        )
        val schedule = CycleEngine.installmentSchedule(planFirstRem, utc)
        assertEquals(3, schedule.size)
        assertEquals(3334L, schedule[0].principalCents)
        assertEquals(3333L, schedule[1].principalCents)
        assertEquals(3333L, schedule[2].principalCents)
        assertEquals(34L, schedule[0].feeCents)
        assertEquals(33L, schedule[1].feeCents)
        assertEquals(33L, schedule[2].feeCents)

        // Remaining (periods 1 and 2): 6666 principal + 66 fee = 6732
        assertEquals(6732L, CycleEngine.remainingCreditCommitmentCents(planFirstRem, utc))
        assertEquals(6666L, CycleEngine.remainingCreditCommitmentCents(planFirstRem.copy(feeInCreditLimit = 0), utc))
        assertEquals(0L, CycleEngine.remainingCreditCommitmentCents(planFirstRem.copy(includeRemainingInAccount = 0), utc))

        val firstFeeOnly = CycleEngine.installmentSchedule(planFirstRem.copy(handlingFeeMode = 1, remainderMode = 1), utc)
        assertEquals(3334L, firstFeeOnly[2].principalCents)
        assertEquals(100L, firstFeeOnly[0].feeCents)
        assertEquals(0L, firstFeeOnly[1].feeCents)

        val creditAcc = AccountEntity(id = 10, name = "Card", type = 2, isRecordNetAssets = 1)
        val balances = BalanceCalculator.computeBalances(listOf(creditAcc), emptyList(), listOf(planFirstRem.copy(accountId = 10)))
        assertEquals(-6732L, balances[10])
    }

    @Test
    fun reimbursementSettlementAndNetAssetsBonus() {
        val acc = AccountEntity(id = 1, name = "Debit", type = 1, isRecordNetAssets = 1)
        val d1 = DetailEntity(
            id = 1,
            bookId = 1,
            timeMs = ms(2026, 2, 1),
            detailType = 0,
            amountCents = 10000L,
            accountId = 1,
            smallTypeName = "Train",
            bx = 1,
        )
        assertEquals(10000L, ReimbursementEngine.pendingNetAssetsBonusCents(listOf(d1), listOf(acc)))
        val net = NetAssetsCalculator.compute(
            accounts = listOf(acc),
            balances = mapOf(1L to -10000L),
            pendingReimburseAssetsCents = 10000L,
        )
        assertEquals(10000L, net.totalAssetsCents)
        assertEquals(0L, net.totalLiabilitiesCents)
        assertEquals(10000L, net.netAssetsCents)

        // Exact full settlement
        val exact = ReimbursementEngine.planSettlement(listOf(d1), 10000L, complete = true, nowMs = ms(2026, 2, 5))
        assertNotNull(exact)
        assertEquals(2, exact!!.updatedExpenses.first().bx)
        assertEquals(10000L, exact.receiptAmountCents)
        assertNull(exact.diffDetailType)

        // Under-reimbursed full settlement: +10000 receipt - 2000 expense diff = +8000 net
        val under = ReimbursementEngine.planSettlement(listOf(d1), 8000L, complete = true, nowMs = ms(2026, 2, 5))!!
        assertEquals(10000L, under.receiptAmountCents)
        assertEquals(0, under.diffDetailType)
        assertEquals(2000L, under.diffAmountCents)

        // Over-reimbursed full settlement: +10000 receipt + 500 income diff = +10500 net
        val over = ReimbursementEngine.planSettlement(listOf(d1), 10500L, complete = true, nowMs = ms(2026, 2, 5))!!
        assertEquals(10000L, over.receiptAmountCents)
        assertEquals(1, over.diffDetailType)
        assertEquals(500L, over.diffAmountCents)

        // Single partial settlement keeps bx = 1
        val partial = ReimbursementEngine.planSettlement(listOf(d1), 4000L, complete = false, nowMs = ms(2026, 2, 5))!!
        assertEquals(1, partial.updatedExpenses.first().bx)
        assertEquals(4000L, partial.updatedExpenses.first().bxAmountCents)
        assertEquals(4000L, partial.receiptAmountCents)
        assertNull(partial.diffDetailType)
    }

    @Test
    fun receivablePayableConfirmRules() {
        val r1 = DetailEntity(id = 1, bookId = 1, timeMs = ms(2026, 1, 1), detailType = 1, amountCents = 10000L, isPre = 1, remark = "A")
        val r2 = DetailEntity(id = 2, bookId = 1, timeMs = ms(2026, 1, 2), detailType = 1, amountCents = 5000L, isPre = 1, remark = "B")
        val now = ms(2026, 2, 1)

        // Single partial split
        val split = ReceivablePayableEngine.planConfirmation(listOf(r1), 9, now, 3000L, merge = false, noteSuffix = "[ok]")!!
        assertEquals(1, split.toUpdate.size)
        assertEquals(0, split.toUpdate[0].isPre)
        assertEquals(3000L, split.toUpdate[0].amountCents)
        assertEquals(1, split.toInsert.size)
        assertEquals(1, split.toInsert[0].isPre)
        assertEquals(7000L, split.toInsert[0].amountCents)
        assertTrue(split.toHardDeleteIds.isEmpty())

        // Multi merge hard-deletes source pre rows
        val merged = ReceivablePayableEngine.planConfirmation(listOf(r1, r2), 9, now, null, merge = true, noteSuffix = "[ok]")!!
        assertTrue(merged.toUpdate.isEmpty())
        assertEquals(1, merged.toInsert.size)
        assertEquals(15000L, merged.toInsert[0].amountCents)
        assertEquals(listOf(1L, 2L), merged.toHardDeleteIds)

        // Multi separate staggers timestamps by +1ms
        val sep = ReceivablePayableEngine.planConfirmation(listOf(r1, r2), 9, now, null, merge = false, noteSuffix = "")!!
        assertEquals(2, sep.toUpdate.size)
        assertEquals(now, sep.toUpdate[0].timeMs)
        assertEquals(now + 1L, sep.toUpdate[1].timeMs)
        assertFalse(sep.toUpdate.any { it.isPre != 0 })
    }

    @Test
    fun detailValidatorRejectsInvalidReimburseCombinations() {
        val base = DetailForm(
            bookId = 1,
            detailType = 0,
            amountCents = 100L,
            timeMs = 1L,
            bigTypeId = 1,
            smallTypeId = 1,
            accountId = 1,
        )
        assertNull(DetailValidator.validate(base.copy(bx = 1)))
        assertEquals(DetailValidationError.REIMBURSE_EXPENSE_ONLY, DetailValidator.validate(base.copy(detailType = 1, bx = 1)))
        assertEquals(DetailValidationError.PRE_WITH_REIMBURSE, DetailValidator.validate(base.copy(isPre = true, bx = 1)))
    }

    @Test
    fun backupDataSupportsV1AndV2RoundTrip() {
        val v1Json = """{"format":"starroad-backup","version":1,"exportedAtMs":123}"""
        val v1 = BackupData.fromJson(v1Json)
        assertEquals(1, v1.version)
        assertTrue(v1.cyclePlans.isEmpty())

        val v2 = BackupData(
            version = BackupData.VERSION,
            exportedAtMs = 456,
            cyclePlans = listOf(CyclePlanEntity(id = 7, bookId = 1, name = "Cloud")),
        )
        val decoded = BackupData.fromJson(BackupData.toJson(v2))
        assertEquals(BackupData.VERSION, decoded.version)
        assertEquals(1, decoded.cyclePlans.size)
        assertEquals("Cloud", decoded.cyclePlans[0].name)
    }
}
