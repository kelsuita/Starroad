package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PlannedCycleExecution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Transactional repository for periodic tasks, credit installments, and family-card resets.
 * Matches Xiaoxing's foreground catch-up model (`source = 3, cycle_id = plan.id`).
 */
class CycleRepository(private val database: StarroadDatabase) {
    suspend fun savePlan(
        plan: CyclePlanEntity,
        executeImmediately: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val validAmount = if (plan.cycleType == CycleEngine.CYCLE_FAMILY_RESET) {
            plan.amountCents >= 0L
        } else {
            plan.amountCents > 0L
        }
        require(validAmount && plan.accountId > 0L) { "Invalid cycle plan parameters" }

        val isNew = plan.id == 0L
        val normalized = plan.copy(
            totalCount = if (CycleEngine.isInstallment(plan.cycleType)) plan.totalCount.coerceAtLeast(1) else plan.totalCount,
            endMode = if (CycleEngine.isInstallment(plan.cycleType)) CycleEngine.END_BY_COUNT else plan.endMode,
            nextRunTimeMs = if (plan.nextRunTimeMs > 0L) plan.nextRunTimeMs else plan.startTimeMs,
            createdAtMs = if (plan.createdAtMs > 0L) plan.createdAtMs else nowMs,
            updatedAtMs = nowMs,
        )

        val savedId = database.withTransaction {
            val id = if (isNew) {
                database.cyclePlanDao().insert(normalized)
            } else {
                database.cyclePlanDao().update(normalized)
                normalized.id
            }

            if (isNew && normalized.cycleType == CycleEngine.CYCLE_BILL_INSTALLMENT) {
                val book = database.bookDao().getById(normalized.bookId)
                val baseCurrencyId = book?.currencyId ?: 0
                val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
                val planRate = database.currencyDao().getById(normalized.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
                val acc = database.accountDao().getById(normalized.accountId)
                val accRate = acc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }?.takeIf { it > 0.0 } ?: 1.0

                val bookAmt = Money.convert(normalized.amountCents, planRate, baseRate)
                val accAmt = Money.convert(normalized.amountCents, planRate, accRate)
                val sysSmall = database.categoryDao().getSystemSmallByName(normalized.bookId, "账单分期")

                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = normalized.bookId,
                        timeMs = minOf(nowMs, normalized.startTimeMs),
                        detailType = 4,
                        isNotInclude = normalized.isNotInclude,
                        source = 3,
                        amountCents = bookAmt,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = normalized.currencyId,
                        currencyAmountCents = normalized.amountCents,
                        accountAmountCents = accAmt,
                        accountAmount2Cents = accAmt,
                        baseCurrencyAmountCents = bookAmt,
                        bigTypeId = sysSmall?.bigTypeId ?: 0L,
                        bigTypeName = "系统",
                        smallTypeId = sysSmall?.id ?: 0L,
                        smallTypeName = "账单分期",
                        accountId = normalized.accountId,
                        cycleId = id,
                        installment = 0,
                        remark = "申请账单分期",
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }
            id
        }

        if (executeImmediately) {
            runDueForPlan(savedId, nowMs)
        }
        savedId
    }

    suspend fun runDueCycles(nowMs: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val active = database.cyclePlanDao().getActive()
        var totalGenerated = 0
        for (plan in active) {
            if (!CycleEngine.isDue(plan, nowMs)) continue
            totalGenerated += runDueForPlanInternal(plan.id, nowMs)
        }
        totalGenerated
    }

    suspend fun runDueForPlan(planId: Long, nowMs: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            runDueForPlanInternal(planId, nowMs)
        }

    private suspend fun runDueForPlanInternal(planId: Long, nowMs: Long): Int =
        database.withTransaction {
            val plan = database.cyclePlanDao().getById(planId) ?: return@withTransaction 0
            val (executions, updatedPlan) = CycleEngine.collectDueExecutions(plan, nowMs)
            if (updatedPlan == plan && executions.isEmpty()) return@withTransaction 0
            var count = 0
            for (exec in executions) {
                count += insertExecutionDetails(plan, exec, nowMs)
            }
            database.cyclePlanDao().update(updatedPlan.copy(updatedAtMs = nowMs))
            count
        }

    suspend fun executeNextNow(planId: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val plan = database.cyclePlanDao().getById(planId) ?: return@withTransaction false
                val (exec, updatedPlan) = CycleEngine.planSingleImmediateExecution(plan, nowMs)
                    ?: return@withTransaction false
                insertExecutionDetails(plan, exec, nowMs)
                database.cyclePlanDao().update(updatedPlan)
                true
            }
        }

    suspend fun earlyRepayInstallment(planId: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val plan = database.cyclePlanDao().getById(planId) ?: return@withTransaction false
                if (!CycleEngine.isInstallment(plan.cycleType) || CycleEngine.isFinished(plan)) {
                    return@withTransaction false
                }
                val schedule = CycleEngine.installmentSchedule(plan)
                val remaining = schedule.filter { it.index >= plan.executedCount }
                val remainPrincipal = remaining.sumOf { it.principalCents }
                val remainFee = remaining.sumOf { it.feeCents }

                val book = database.bookDao().getById(plan.bookId)
                val baseCurrencyId = book?.currencyId ?: 0
                val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
                val planRate = database.currencyDao().getById(plan.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
                val acc = database.accountDao().getById(plan.accountId)
                val accRate = acc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }?.takeIf { it > 0.0 } ?: 1.0

                val isBill = plan.cycleType == CycleEngine.CYCLE_BILL_INSTALLMENT
                val linkId = if (!isBill && remainPrincipal > 0L && remainFee > 0L) {
                    database.detailDao().insertLink(DetailLinkEntity(name = "关联明细"))
                } else {
                    0L
                }

                if (remainPrincipal > 0L) {
                    val signedCur = if (isBill) -remainPrincipal else remainPrincipal
                    val signedBook = Money.convert(signedCur, planRate, baseRate)
                    val signedAcc = Money.convert(signedCur, planRate, accRate)
                    val sysSmall = if (isBill) database.categoryDao().getSystemSmallByName(plan.bookId, "账单分期") else null
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = nowMs,
                            detailType = if (isBill) 4 else 0,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = signedBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = signedCur,
                            accountAmountCents = signedAcc,
                            accountAmount2Cents = signedAcc,
                            baseCurrencyAmountCents = signedBook,
                            bigTypeId = if (isBill) (sysSmall?.bigTypeId ?: 0L) else plan.bigTypeId,
                            bigTypeName = if (isBill) "系统" else plan.bigTypeName,
                            smallTypeId = if (isBill) (sysSmall?.id ?: 0L) else plan.smallTypeId,
                            smallTypeName = if (isBill) "账单分期" else plan.smallTypeName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = plan.totalCount,
                            linkId = linkId,
                            remark = if (isBill) "[分期提前结清] 账单分期本金入账" else "[分期提前结清] ${plan.name}",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                }

                if (remainFee > 0L) {
                    val feeBook = Money.convert(remainFee, planRate, baseRate)
                    val feeAcc = Money.convert(remainFee, planRate, accRate)
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = nowMs,
                            detailType = 0,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = feeBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = remainFee,
                            accountAmountCents = feeAcc,
                            accountAmount2Cents = feeAcc,
                            baseCurrencyAmountCents = feeBook,
                            bigTypeId = plan.bigTypeId,
                            bigTypeName = plan.bigTypeName,
                            smallTypeId = plan.smallTypeId,
                            smallTypeName = plan.smallTypeName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = plan.totalCount,
                            linkId = linkId,
                            remark = if (isBill) "[分期提前结清] 账单分期手续费入账" else "[分期提前结清] 消费分期手续费入账",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                }

                database.cyclePlanDao().update(
                    plan.copy(
                        executedCount = plan.totalCount,
                        updatedAtMs = nowMs,
                    ),
                )
                true
            }
        }

    suspend fun setPaused(planId: Long, paused: Boolean, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            database.cyclePlanDao().setPaused(planId, if (paused) 1 else 0, nowMs)
        }

    suspend fun softDelete(planId: Long, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            database.cyclePlanDao().softDelete(planId, nowMs)
        }

    private suspend fun insertExecutionDetails(
        plan: CyclePlanEntity,
        exec: PlannedCycleExecution,
        nowMs: Long,
    ): Int {
        val book = database.bookDao().getById(plan.bookId)
        val baseCurrencyId = book?.currencyId ?: 0
        val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
        val planRate = database.currencyDao().getById(plan.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
        val acc = database.accountDao().getById(plan.accountId) ?: return 0
        val accRate = database.currencyDao().getById(acc.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0

        return when (plan.cycleType) {
            CycleEngine.CYCLE_FAMILY_RESET -> {
                val relevant = database.detailDao().getAllActive().filter { it.timeMs <= exec.runTimeMs }
                val currentBalance = BalanceCalculator.computeBalances(listOf(acc), relevant)[acc.id] ?: 0L
                val delta = exec.principalCents - currentBalance
                if (delta == 0L) return 0
                val sysSmall = database.categoryDao().getSystemSmallByName(plan.bookId, "余额变更")
                val bookDelta = Money.convert(delta, accRate, baseRate)
                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = plan.bookId,
                        timeMs = exec.runTimeMs,
                        detailType = 4,
                        isNotInclude = plan.isNotInclude,
                        source = 3,
                        amountCents = bookDelta,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = acc.currencyId,
                        currencyAmountCents = delta,
                        accountAmountCents = delta,
                        accountAmount2Cents = delta,
                        baseCurrencyAmountCents = bookDelta,
                        bigTypeId = sysSmall?.bigTypeId ?: 0L,
                        bigTypeName = "系统",
                        smallTypeId = sysSmall?.id ?: 0L,
                        smallTypeName = "余额变更",
                        accountId = plan.accountId,
                        cycleId = plan.id,
                        remark = "余额自动重置",
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
                1
            }

            CycleEngine.CYCLE_BILL_INSTALLMENT -> {
                var inserted = 0
                val periodTag = "[分期${exec.installmentIndex}/${plan.totalCount}]"
                if (exec.principalCents > 0L) {
                    val signedCur = -exec.principalCents
                    val signedBook = Money.convert(signedCur, planRate, baseRate)
                    val signedAcc = Money.convert(signedCur, planRate, accRate)
                    val sysSmall = database.categoryDao().getSystemSmallByName(plan.bookId, "账单分期")
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = exec.runTimeMs,
                            detailType = 4,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = signedBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = signedCur,
                            accountAmountCents = signedAcc,
                            accountAmount2Cents = signedAcc,
                            baseCurrencyAmountCents = signedBook,
                            bigTypeId = sysSmall?.bigTypeId ?: 0L,
                            bigTypeName = "系统",
                            smallTypeId = sysSmall?.id ?: 0L,
                            smallTypeName = "账单分期",
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            remark = "$periodTag 账单分期本金入账",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                if (exec.feeCents > 0L) {
                    val feeBook = Money.convert(exec.feeCents, planRate, baseRate)
                    val feeAcc = Money.convert(exec.feeCents, planRate, accRate)
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = exec.runTimeMs,
                            detailType = 0,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = feeBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = exec.feeCents,
                            accountAmountCents = feeAcc,
                            accountAmount2Cents = feeAcc,
                            baseCurrencyAmountCents = feeBook,
                            bigTypeId = plan.bigTypeId,
                            bigTypeName = plan.bigTypeName,
                            smallTypeId = plan.smallTypeId,
                            smallTypeName = plan.smallTypeName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            remark = "$periodTag 账单分期手续费入账",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                inserted
            }

            CycleEngine.CYCLE_CONSUME_INSTALLMENT -> {
                var inserted = 0
                val periodTag = "[分期${exec.installmentIndex}/${plan.totalCount}]"
                val linkId = if (exec.principalCents > 0L && exec.feeCents > 0L) {
                    database.detailDao().insertLink(DetailLinkEntity(name = "关联明细"))
                } else {
                    0L
                }
                if (exec.principalCents > 0L) {
                    val bookAmt = Money.convert(exec.principalCents, planRate, baseRate)
                    val accAmt = Money.convert(exec.principalCents, planRate, accRate)
                    val note = listOfNotNull("$periodTag ${plan.name}", plan.remark?.takeIf { it.isNotBlank() })
                        .joinToString(" ")
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = exec.runTimeMs,
                            detailType = 0,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = bookAmt,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = exec.principalCents,
                            accountAmountCents = accAmt,
                            accountAmount2Cents = accAmt,
                            baseCurrencyAmountCents = bookAmt,
                            bigTypeId = plan.bigTypeId,
                            bigTypeName = plan.bigTypeName,
                            smallTypeId = plan.smallTypeId,
                            smallTypeName = plan.smallTypeName,
                            tagId = plan.tagId,
                            tagName = plan.tagName,
                            shopId = plan.shopId,
                            shopName = plan.shopName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            linkId = linkId,
                            remark = note,
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                if (exec.feeCents > 0L) {
                    val feeBook = Money.convert(exec.feeCents, planRate, baseRate)
                    val feeAcc = Money.convert(exec.feeCents, planRate, accRate)
                    database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = plan.bookId,
                            timeMs = exec.runTimeMs,
                            detailType = 0,
                            isNotInclude = plan.isNotInclude,
                            source = 3,
                            amountCents = feeBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = exec.feeCents,
                            accountAmountCents = feeAcc,
                            accountAmount2Cents = feeAcc,
                            baseCurrencyAmountCents = feeBook,
                            bigTypeId = plan.bigTypeId,
                            bigTypeName = plan.bigTypeName,
                            smallTypeId = plan.smallTypeId,
                            smallTypeName = plan.smallTypeName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            linkId = linkId,
                            remark = "$periodTag 消费分期手续费",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                inserted
            }

            else -> {
                val bookAmt = Money.convert(exec.principalCents, planRate, baseRate)
                val acc1Amt = Money.convert(exec.principalCents, planRate, accRate)
                val acc2Amt = if (plan.detailType == 2 || plan.detailType == 3) {
                    val acc2 = database.accountDao().getById(plan.account2Id)
                    val acc2Rate = acc2?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }
                        ?.takeIf { it > 0.0 } ?: 1.0
                    Money.convert(exec.principalCents, planRate, acc2Rate)
                } else {
                    acc1Amt
                }
                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = plan.bookId,
                        timeMs = exec.runTimeMs,
                        detailType = plan.detailType,
                        isNotInclude = plan.isNotInclude,
                        source = 3,
                        amountCents = bookAmt,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = plan.currencyId,
                        currencyAmountCents = exec.principalCents,
                        accountAmountCents = acc1Amt,
                        accountAmount2Cents = acc2Amt,
                        baseCurrencyAmountCents = bookAmt,
                        bigTypeId = plan.bigTypeId,
                        bigTypeName = plan.bigTypeName,
                        smallTypeId = plan.smallTypeId,
                        smallTypeName = plan.smallTypeName,
                        tagId = plan.tagId,
                        tagName = plan.tagName,
                        shopId = plan.shopId,
                        shopName = plan.shopName,
                        accountId = plan.accountId,
                        account2Id = if (plan.detailType == 2 || plan.detailType == 3) plan.account2Id else 0L,
                        cycleId = plan.id,
                        installment = 0,
                        remark = plan.remark?.takeIf { it.isNotBlank() },
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
                1
            }
        }
    }
}
