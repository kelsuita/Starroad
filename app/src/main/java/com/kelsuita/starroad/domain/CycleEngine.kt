package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.CyclePlanEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

data class InstallmentPeriod(
    val index: Int, // 0-based
    val principalCents: Long,
    val feeCents: Long,
    val dueTimeMs: Long,
)

data class PlannedCycleExecution(
    val runTimeMs: Long,
    val installmentIndex: Int, // 1-based for installments, 0 for normal/family
    val principalCents: Long,
    val feeCents: Long,
)

data class InstallmentOverride(
    val principalCents: Long,
    val feeCents: Long,
)

/**
 * Pure scheduling, catch-up, and installment amortization engine.
 * Matches original Xiaoxing semantics:
 * - No background timer: due items are caught up when the app returns to foreground.
 * - Paused cycles skip missed occurrences instead of backfilling them.
 * - Monthly/quarterly/yearly runs stay anchored to `startTimeMs`'s day-of-month
 *   (e.g. Jan 31 -> Feb 28 -> Mar 31).
 */
object CycleEngine {
    const val CYCLE_NORMAL = 0
    const val CYCLE_CONSUME_INSTALLMENT = 1
    const val CYCLE_BILL_INSTALLMENT = 2
    const val CYCLE_FAMILY_RESET = 3

    const val FREQ_DAILY = 0
    const val FREQ_WEEKLY = 1
    const val FREQ_MONTHLY = 2
    const val FREQ_QUARTERLY = 3
    const val FREQ_YEARLY = 4
    const val FREQ_CUSTOM_DAYS = 5
    const val FREQ_WEEKDAYS = 6
    const val FREQ_LEGAL_WORKDAY = 7

    // China official statutory holidays & make-up workdays (2025-2026)
    private val chinaLegalHolidays: Set<LocalDate> = setOf(
        // 2025
        LocalDate.of(2025, 1, 1),
        LocalDate.of(2025, 1, 28), LocalDate.of(2025, 1, 29), LocalDate.of(2025, 1, 30),
        LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 2),
        LocalDate.of(2025, 2, 3), LocalDate.of(2025, 2, 4),
        LocalDate.of(2025, 4, 4), LocalDate.of(2025, 4, 5), LocalDate.of(2025, 4, 6),
        LocalDate.of(2025, 5, 1), LocalDate.of(2025, 5, 2), LocalDate.of(2025, 5, 3),
        LocalDate.of(2025, 5, 4), LocalDate.of(2025, 5, 5),
        LocalDate.of(2025, 5, 31), LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 2),
        LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 2), LocalDate.of(2025, 10, 3),
        LocalDate.of(2025, 10, 4), LocalDate.of(2025, 10, 5), LocalDate.of(2025, 10, 6),
        LocalDate.of(2025, 10, 7), LocalDate.of(2025, 10, 8),
        // 2026
        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3),
        LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 16), LocalDate.of(2026, 2, 17),
        LocalDate.of(2026, 2, 18), LocalDate.of(2026, 2, 19), LocalDate.of(2026, 2, 20),
        LocalDate.of(2026, 2, 21), LocalDate.of(2026, 2, 22), LocalDate.of(2026, 2, 23),
        LocalDate.of(2026, 4, 4), LocalDate.of(2026, 4, 5), LocalDate.of(2026, 4, 6),
        LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 3),
        LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 5),
        LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 20), LocalDate.of(2026, 6, 21),
        LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 26), LocalDate.of(2026, 9, 27),
        LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 3),
        LocalDate.of(2026, 10, 4), LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 6),
        LocalDate.of(2026, 10, 7),
    )

    private val chinaMakeupWorkdays: Set<LocalDate> = setOf(
        // 2025
        LocalDate.of(2025, 1, 26), LocalDate.of(2025, 2, 8),
        LocalDate.of(2025, 4, 27), LocalDate.of(2025, 9, 28), LocalDate.of(2025, 10, 11),
        // 2026
        LocalDate.of(2026, 1, 4), LocalDate.of(2026, 2, 14), LocalDate.of(2026, 2, 28),
        LocalDate.of(2026, 5, 9), LocalDate.of(2026, 9, 20), LocalDate.of(2026, 10, 10),
    )

    @Volatile
    private var dynamicHolidays: Set<LocalDate> = emptySet()

    @Volatile
    private var dynamicMakeupWorkdays: Set<LocalDate> = emptySet()

    fun updateDynamicHolidayCalendar(
        holidays: Set<LocalDate>,
        makeupWorkdays: Set<LocalDate>,
    ) {
        dynamicHolidays = holidays.toSet()
        dynamicMakeupWorkdays = makeupWorkdays.toSet()
    }

    fun isChinaLegalWorkday(date: LocalDate): Boolean {
        if (date in dynamicMakeupWorkdays || date in chinaMakeupWorkdays) return true
        if (date in dynamicHolidays || date in chinaLegalHolidays) return false
        return date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    const val END_NEVER = 0
    const val END_BY_DATE = 1
    const val END_BY_COUNT = 2

    fun isInstallment(cycleType: Int): Boolean = cycleType == CYCLE_CONSUME_INSTALLMENT || cycleType == CYCLE_BILL_INSTALLMENT

    fun isFinished(plan: CyclePlanEntity): Boolean = when (plan.endMode) {
        END_BY_DATE -> plan.endTimeMs > 0L && plan.nextRunTimeMs > plan.endTimeMs
        END_BY_COUNT -> plan.totalCount > 0 && plan.executedCount >= plan.totalCount
        else -> false
    }

    fun isDue(plan: CyclePlanEntity, nowMs: Long): Boolean =
        plan.isDeleted == 0 &&
            !isFinished(plan) &&
            plan.startTimeMs > 0L &&
            plan.nextRunTimeMs >= plan.startTimeMs &&
            plan.nextRunTimeMs <= nowMs

    fun advanceNextRun(
        plan: CyclePlanEntity,
        currentRunMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val anchor = Instant.ofEpochMilli(plan.startTimeMs).atZone(zoneId)
        val cur = Instant.ofEpochMilli(currentRunMs).atZone(zoneId)
        val raw = when (plan.frequencyType) {
            FREQ_DAILY -> cur.plusDays(1)
            FREQ_WEEKLY -> cur.plusWeeks(1)
            FREQ_MONTHLY -> {
                val next = cur.plusMonths(1)
                next.withDayOfMonth(minOf(anchor.dayOfMonth, next.toLocalDate().lengthOfMonth()))
            }
            FREQ_QUARTERLY -> {
                val next = cur.plusMonths(3)
                next.withDayOfMonth(minOf(anchor.dayOfMonth, next.toLocalDate().lengthOfMonth()))
            }
            FREQ_YEARLY -> {
                val next = cur.plusYears(1)
                next.withDayOfMonth(minOf(anchor.dayOfMonth, next.toLocalDate().lengthOfMonth()))
            }
            FREQ_CUSTOM_DAYS -> cur.plusDays(plan.customIntervalDays.coerceAtLeast(1).toLong())
            FREQ_WEEKDAYS -> {
                var next = cur.plusDays(1)
                while (next.dayOfWeek == DayOfWeek.SATURDAY || next.dayOfWeek == DayOfWeek.SUNDAY) {
                    next = next.plusDays(1)
                }
                next
            }
            FREQ_LEGAL_WORKDAY -> {
                var next = cur.plusDays(1)
                while (!isChinaLegalWorkday(next.toLocalDate())) {
                    next = next.plusDays(1)
                }
                next
            }
            else -> {
                val next = cur.plusMonths(1)
                next.withDayOfMonth(minOf(anchor.dayOfMonth, next.toLocalDate().lengthOfMonth()))
            }
        }
        val adjusted = if (!isInstallment(plan.cycleType)) {
            raw.withHour(anchor.hour).withMinute(anchor.minute).withSecond(anchor.second).withNano(0)
        } else {
            raw.withNano(0)
        }
        return adjusted.toInstant().toEpochMilli()
    }

    fun parseCustomSchedule(raw: String?): Map<Int, InstallmentOverride> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyMap()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() ?: return emptyMap()
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root["data"] as? JsonArray
            else -> null
        } ?: return emptyMap()
        val out = LinkedHashMap<Int, InstallmentOverride>()
        for (el in arr) {
            val obj = el as? JsonObject ?: continue
            val index = (obj["index"] as? JsonPrimitive)?.longOrNull?.toInt() ?: continue
            if (index < 0) continue
            val principal = (obj["principalCents"] as? JsonPrimitive)?.longOrNull
            val fee = (obj["feeCents"] as? JsonPrimitive)?.longOrNull
            if (principal == null && fee == null) continue
            out[index] = InstallmentOverride(
                principalCents = (principal ?: 0L).coerceAtLeast(0L),
                feeCents = (fee ?: 0L).coerceAtLeast(0L),
            )
        }
        return out
    }

    fun installmentSchedule(
        plan: CyclePlanEntity,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<InstallmentPeriod> {
        val n = plan.totalCount.coerceAtLeast(1)
        val totalPrincipal = plan.amountCents.coerceAtLeast(0L)
        val basePrincipal = totalPrincipal / n
        val principalRem = totalPrincipal - basePrincipal * n

        val totalFee = plan.handlingFeeCents.coerceAtLeast(0L)
        val baseFee = totalFee / n
        val feeRem = totalFee - baseFee * n
        val overrides = parseCustomSchedule(plan.customScheduleJson)

        val result = ArrayList<InstallmentPeriod>(n)
        var dueMs = plan.startTimeMs
        for (i in 0 until n) {
            val isRemTarget = if (plan.remainderMode == 0) i == 0 else i == n - 1
            val computedPrincipal = basePrincipal + if (isRemTarget) principalRem else 0L
            val computedFee = if (plan.handlingFeeMode == 1) {
                if (i == 0) totalFee else 0L
            } else {
                baseFee + if (isRemTarget) feeRem else 0L
            }
            val override = overrides[i]
            result += InstallmentPeriod(
                index = i,
                principalCents = override?.principalCents ?: computedPrincipal,
                feeCents = override?.feeCents ?: computedFee,
                dueTimeMs = dueMs,
            )
            if (i < n - 1) {
                dueMs = advanceNextRun(plan, dueMs, zoneId)
            }
        }
        return result
    }

    fun remainingCreditCommitmentCents(
        plan: CyclePlanEntity,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        if (plan.isDeleted != 0 || !isInstallment(plan.cycleType) || plan.includeRemainingInAccount == 0 || isFinished(plan)) {
            return 0L
        }
        val schedule = installmentSchedule(plan, zoneId)
        val includeFee = plan.feeInCreditLimit != 0
        return schedule
            .filter { it.index >= plan.executedCount }
            .sumOf { it.principalCents + if (includeFee) it.feeCents else 0L }
    }

    fun collectDueExecutions(
        plan: CyclePlanEntity,
        nowMs: Long,
        maxCatchUp: Int = 366,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<List<PlannedCycleExecution>, CyclePlanEntity> {
        if (!isDue(plan, nowMs)) return emptyList<PlannedCycleExecution>() to plan

        val schedule = if (isInstallment(plan.cycleType)) installmentSchedule(plan, zoneId) else emptyList()
        val executions = mutableListOf<PlannedCycleExecution>()
        var cursor = plan
        var iterations = 0

        while (isDue(cursor, nowMs) && iterations < maxCatchUp) {
            if (cursor.isPaused == 0) {
                if (isInstallment(cursor.cycleType)) {
                    val idx = cursor.executedCount
                    val period = schedule.getOrNull(idx)
                    if (period != null) {
                        executions += PlannedCycleExecution(
                            runTimeMs = cursor.nextRunTimeMs,
                            installmentIndex = idx + 1,
                            principalCents = period.principalCents,
                            feeCents = period.feeCents,
                        )
                    }
                } else {
                    executions += PlannedCycleExecution(
                        runTimeMs = cursor.nextRunTimeMs,
                        installmentIndex = 0,
                        principalCents = cursor.amountCents,
                        feeCents = cursor.handlingFeeCents,
                    )
                }
                cursor = cursor.copy(executedCount = cursor.executedCount + 1)
            }
            val nextMs = advanceNextRun(cursor, cursor.nextRunTimeMs, zoneId)
            cursor = cursor.copy(
                nextRunTimeMs = if (nextMs > cursor.nextRunTimeMs) nextMs else cursor.nextRunTimeMs + 86_400_000L,
            )
            iterations++
        }
        return executions to cursor
    }

    fun planSingleImmediateExecution(
        plan: CyclePlanEntity,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<PlannedCycleExecution, CyclePlanEntity>? {
        if (plan.isDeleted != 0 || plan.isPaused != 0 || isFinished(plan)) return null
        val exec = if (isInstallment(plan.cycleType)) {
            val schedule = installmentSchedule(plan, zoneId)
            val idx = plan.executedCount
            val period = schedule.getOrNull(idx) ?: return null
            PlannedCycleExecution(
                runTimeMs = nowMs,
                installmentIndex = idx + 1,
                principalCents = period.principalCents,
                feeCents = period.feeCents,
            )
        } else {
            PlannedCycleExecution(
                runTimeMs = nowMs,
                installmentIndex = 0,
                principalCents = plan.amountCents,
                feeCents = plan.handlingFeeCents,
            )
        }
        val nextMs = advanceNextRun(plan, plan.nextRunTimeMs.takeIf { it > 0L } ?: nowMs, zoneId)
        val updated = plan.copy(
            executedCount = plan.executedCount + 1,
            nextRunTimeMs = nextMs,
            updatedAtMs = nowMs,
        )
        return exec to updated
    }
}
