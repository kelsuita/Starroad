package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PlannedCycleExecution
import com.kelsuita.starroad.domain.TagCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Transactional repository for periodic tasks, credit installments, and family-card resets.
 * Matches Xiaoxing's foreground catch-up model (`source = 3, cycle_id = plan.id`).
 */
class CycleRepository(private val database: StarroadDatabase) {
    private suspend fun ensureSmallCategory(
        bookId: Long,
        bigName: String,
        smallName: String,
        detailType: Int,
        tint: Int,
    ): CategorySmallEntity {
        database.categoryDao().getSmallByNameAndType(bookId, smallName, detailType)?.let { return it }
        val bigId = database.categoryDao().insertBig(
            CategoryBigEntity(
                bookId = bookId,
                name = bigName,
                detailType = detailType,
                tint = tint,
                sortOrder = database.categoryDao().maxBigSortOrder(bookId) + 1L,
            ),
        )
        val smallId = database.categoryDao().insertSmall(
            CategorySmallEntity(
                bookId = bookId,
                bigTypeId = bigId,
                name = smallName,
                detailType = detailType,
                tint = tint,
                sortOrder = database.categoryDao().maxSmallSortOrder(bookId) + 1L,
            ),
        )
        return CategorySmallEntity(
            id = smallId,
            bookId = bookId,
            bigTypeId = bigId,
            name = smallName,
            detailType = detailType,
            tint = tint,
        )
    }

    private suspend fun resolveCompanionCategory(
        bookId: Long,
        detailType: Int,
        rate: Double,
        fallbackBig: String,
        fallbackSmall: String,
    ): CategorySmallEntity {
        val last = database.detailDao().findLatestCompanion(bookId, detailType, rate)
        if (last != null && last.smallTypeId > 0L) {
            database.categoryDao().getSmallById(last.smallTypeId)?.let { return it }
        }
        return ensureSmallCategory(
            bookId = bookId,
            bigName = fallbackBig,
            smallName = fallbackSmall,
            detailType = detailType,
            tint = if (detailType == 0) 0 else 1,
        )
    }

    private suspend fun insertCycleCompanion(
        plan: CyclePlanEntity,
        baseCurrencyId: Int,
        baseRate: Double,
        planRate: Double,
        companionType: Int,
        companionCents: Long,
        companionAccountId: Long,
        rate: Double,
        fallbackBig: String,
        fallbackSmall: String,
        linkId: Long,
        timeMs: Long,
        installmentIndex: Int,
        remark: String?,
        nowMs: Long,
    ): Int {
        if (companionCents <= 0L) return 0
        val acc = database.accountDao().getById(companionAccountId)
        val accRate = acc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }
            ?.takeIf { it > 0.0 } ?: 1.0
        val bookAmt = Money.convert(companionCents, planRate, baseRate)
        val accAmt = Money.convert(companionCents, planRate, accRate)
        val cat = resolveCompanionCategory(plan.bookId, companionType, rate, fallbackBig, fallbackSmall)
        val bigName = database.categoryDao().getBigById(cat.bigTypeId)?.name
        val tagIds = TagCodec.parseTagIds(plan.tagIds, plan.tagId)
        database.detailDao().insertDetail(
            DetailEntity(
                bookId = plan.bookId,
                timeMs = timeMs,
                detailType = companionType,
                source = 3,
                amountCents = bookAmt,
                baseCurrencyId = baseCurrencyId,
                currencyId = plan.currencyId,
                currencyAmountCents = companionCents,
                accountAmountCents = accAmt,
                accountAmount2Cents = accAmt,
                baseCurrencyAmountCents = bookAmt,
                currencyRate = rate,
                bigTypeId = cat.bigTypeId,
                bigTypeName = bigName,
                smallTypeId = cat.id,
                smallTypeName = cat.name,
                tagId = tagIds.firstOrNull() ?: 0L,
                tagName = plan.tagName,
                tagIds = TagCodec.encodeTagIds(tagIds),
                accountId = companionAccountId,
                cycleId = plan.id,
                installment = installmentIndex,
                linkId = linkId,
                remark = remark,
                lastUpdateTimeMs = nowMs,
                createdAtMs = nowMs,
            ),
        )
        return 1
    }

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
                val billTagIds = TagCodec.parseTagIds(normalized.tagIds, normalized.tagId)

                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = normalized.bookId,
                        timeMs = minOf(nowMs, normalized.startTimeMs),
                        detailType = 4,
                        isReimbursement = normalized.isReimbursement,
                        bx = normalized.bx,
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
                        tagId = billTagIds.firstOrNull() ?: 0L,
                        tagName = normalized.tagName,
                        tagIds = TagCodec.encodeTagIds(billTagIds),
                        accountId = normalized.accountId,
                        cycleId = id,
                        installment = 0,
                        isPre = normalized.isPre,
                        preferentialAmountCents = normalized.preferentialCents,
                        outIncludeHandlingFee = normalized.outIncludeHandlingFee,
                        memberAmount = normalized.memberAmount,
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
                val linkId = if (remainPrincipal > 0L && remainFee > 0L) {
                    database.detailDao().insertLink(DetailLinkEntity(name = "关联明细"))
                } else {
                    0L
                }
                val resolvedTagIds = TagCodec.parseTagIds(plan.tagIds, plan.tagId)
                val feeCat = resolveCompanionCategory(plan.bookId, 0, DetailRepository.RATE_TRANSFER_FEE, "居家", "手续费")
                val feeBigName = database.categoryDao().getBigById(feeCat.bigTypeId)?.name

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
                            isReimbursement = plan.isReimbursement,
                            bx = plan.bx,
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
                            tagId = resolvedTagIds.firstOrNull() ?: 0L,
                            tagName = plan.tagName,
                            tagIds = TagCodec.encodeTagIds(resolvedTagIds),
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = plan.totalCount,
                            isPre = plan.isPre,
                            preferentialAmountCents = plan.preferentialCents,
                            outIncludeHandlingFee = plan.outIncludeHandlingFee,
                            memberAmount = plan.memberAmount,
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
                            source = 3,
                            amountCents = feeBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = plan.currencyId,
                            currencyAmountCents = remainFee,
                            accountAmountCents = feeAcc,
                            accountAmount2Cents = feeAcc,
                            baseCurrencyAmountCents = feeBook,
                            currencyRate = DetailRepository.RATE_TRANSFER_FEE,
                            bigTypeId = feeCat.bigTypeId,
                            bigTypeName = feeBigName,
                            smallTypeId = feeCat.id,
                            smallTypeName = feeCat.name,
                            tagId = resolvedTagIds.firstOrNull() ?: 0L,
                            tagName = plan.tagName,
                            tagIds = TagCodec.encodeTagIds(resolvedTagIds),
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
        val resolvedTagIds = TagCodec.parseTagIds(plan.tagIds, plan.tagId)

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
                        tagId = resolvedTagIds.firstOrNull() ?: 0L,
                        tagName = plan.tagName,
                        tagIds = TagCodec.encodeTagIds(resolvedTagIds),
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
                val linkId = if (exec.principalCents > 0L && exec.feeCents > 0L) {
                    database.detailDao().insertLink(DetailLinkEntity(name = "关联明细"))
                } else {
                    0L
                }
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
                            isReimbursement = plan.isReimbursement,
                            bx = plan.bx,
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
                            tagId = resolvedTagIds.firstOrNull() ?: 0L,
                            tagName = plan.tagName,
                            tagIds = TagCodec.encodeTagIds(resolvedTagIds),
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            isPre = plan.isPre,
                            preferentialAmountCents = plan.preferentialCents,
                            outIncludeHandlingFee = plan.outIncludeHandlingFee,
                            memberAmount = plan.memberAmount,
                            linkId = linkId,
                            remark = "$periodTag 账单分期本金入账",
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                if (exec.feeCents > 0L) {
                    inserted += insertCycleCompanion(
                        plan = plan,
                        baseCurrencyId = baseCurrencyId,
                        baseRate = baseRate,
                        planRate = planRate,
                        companionType = 0,
                        companionCents = exec.feeCents,
                        companionAccountId = plan.accountId,
                        rate = DetailRepository.RATE_TRANSFER_FEE,
                        fallbackBig = "居家",
                        fallbackSmall = "手续费",
                        linkId = linkId,
                        timeMs = exec.runTimeMs,
                        installmentIndex = exec.installmentIndex,
                        remark = "$periodTag 账单分期手续费入账",
                        nowMs = nowMs,
                    )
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
                            isReimbursement = plan.isReimbursement,
                            bx = plan.bx,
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
                            tagId = resolvedTagIds.firstOrNull() ?: 0L,
                            tagName = plan.tagName,
                            tagIds = TagCodec.encodeTagIds(resolvedTagIds),
                            shopId = plan.shopId,
                            shopName = plan.shopName,
                            accountId = plan.accountId,
                            cycleId = plan.id,
                            installment = exec.installmentIndex,
                            isPre = plan.isPre,
                            preferentialAmountCents = if (exec.installmentIndex == 1) plan.preferentialCents else 0L,
                            outIncludeHandlingFee = plan.outIncludeHandlingFee,
                            memberAmount = plan.memberAmount,
                            linkId = linkId,
                            remark = note,
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    inserted++
                }
                if (exec.feeCents > 0L) {
                    inserted += insertCycleCompanion(
                        plan = plan,
                        baseCurrencyId = baseCurrencyId,
                        baseRate = baseRate,
                        planRate = planRate,
                        companionType = 0,
                        companionCents = exec.feeCents,
                        companionAccountId = plan.accountId,
                        rate = DetailRepository.RATE_TRANSFER_FEE,
                        fallbackBig = "居家",
                        fallbackSmall = "手续费",
                        linkId = linkId,
                        timeMs = exec.runTimeMs,
                        installmentIndex = exec.installmentIndex,
                        remark = "$periodTag 消费分期手续费",
                        nowMs = nowMs,
                    )
                }
                inserted
            }

            else -> {
                val isTransfer = plan.detailType == 2
                val isBorrow = plan.detailType == 3
                val smallName = plan.smallTypeName.orEmpty()
                val borrowInterestEligible = isBorrow && plan.interestCents > 0L &&
                    (smallName == "还款" || smallName == "收款")
                val transferFee = if (isTransfer) exec.feeCents else 0L
                val outInclude = plan.outIncludeHandlingFee != 0
                val feeAdjustment = when {
                    transferFee > 0L && !outInclude -> -transferFee
                    transferFee < 0L && outInclude -> transferFee
                    else -> 0L
                }
                val effectiveInput = when {
                    isTransfer && transferFee != 0L ->
                        (exec.principalCents + feeAdjustment).coerceAtLeast(0L)
                    borrowInterestEligible ->
                        (exec.principalCents - plan.interestCents).coerceAtLeast(0L)
                    else -> exec.principalCents
                }
                val bookAmt = Money.convert(effectiveInput, planRate, baseRate)
                val acc1Amt = plan.overrideAccountAmountCents.takeIf { it > 0L }
                    ?: Money.convert(effectiveInput, planRate, accRate)
                val acc2Amt = if (plan.detailType == 2 || plan.detailType == 3) {
                    val acc2 = database.accountDao().getById(plan.account2Id)
                    val acc2Rate = acc2?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }
                        ?.takeIf { it > 0.0 } ?: 1.0
                    plan.overrideAccount2AmountCents.takeIf { it > 0L }
                        ?: Money.convert(effectiveInput, planRate, acc2Rate)
                } else {
                    acc1Amt
                }
                val needsCompanion = (isTransfer && transferFee != 0L) || borrowInterestEligible
                val linkId = if (needsCompanion) {
                    database.detailDao().insertLink(
                        DetailLinkEntity(name = if (isTransfer) "转账关联" else "借贷关联"),
                    )
                } else {
                    0L
                }
                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = plan.bookId,
                        timeMs = exec.runTimeMs,
                        detailType = plan.detailType,
                        isReimbursement = plan.isReimbursement,
                        bx = plan.bx,
                        isNotInclude = plan.isNotInclude,
                        source = 3,
                        amountCents = bookAmt,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = plan.currencyId,
                        currencyAmountCents = effectiveInput,
                        accountAmountCents = acc1Amt,
                        accountAmount2Cents = acc2Amt,
                        baseCurrencyAmountCents = bookAmt,
                        bigTypeId = plan.bigTypeId,
                        bigTypeName = plan.bigTypeName,
                        smallTypeId = plan.smallTypeId,
                        smallTypeName = plan.smallTypeName,
                        tagId = resolvedTagIds.firstOrNull() ?: 0L,
                        tagName = plan.tagName,
                        tagIds = TagCodec.encodeTagIds(resolvedTagIds),
                        shopId = plan.shopId,
                        shopName = plan.shopName,
                        accountId = plan.accountId,
                        account2Id = if (plan.detailType == 2 || plan.detailType == 3) plan.account2Id else 0L,
                        cycleId = plan.id,
                        installment = 0,
                        isPre = plan.isPre,
                        preferentialAmountCents = plan.preferentialCents,
                        outIncludeHandlingFee = plan.outIncludeHandlingFee,
                        memberAmount = plan.memberAmount,
                        linkId = linkId,
                        remark = plan.remark?.takeIf { it.isNotBlank() },
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
                var inserted = 1
                if (needsCompanion) {
                    val companionIsIncome = if (isTransfer) transferFee < 0L else smallName == "收款"
                    val companionType = if (companionIsIncome) 1 else 0
                    val companionCents = kotlin.math.abs(
                        if (isTransfer) transferFee else plan.interestCents,
                    )
                    val companionAccountId = if (companionIsIncome) plan.account2Id else plan.accountId
                    val rate = if (isTransfer) {
                        DetailRepository.RATE_TRANSFER_FEE
                    } else {
                        DetailRepository.RATE_LOAN_INTEREST
                    }
                    val fallbackBig: String
                    val fallbackSmall: String
                    if (isTransfer) {
                        if (companionIsIncome) {
                            fallbackBig = "收入"
                            fallbackSmall = "福利补贴"
                        } else {
                            fallbackBig = "居家"
                            fallbackSmall = "手续费"
                        }
                    } else {
                        if (companionIsIncome) {
                            fallbackBig = "收入"
                            fallbackSmall = "利息"
                        } else {
                            fallbackBig = "投资"
                            fallbackSmall = "利息支出"
                        }
                    }
                    inserted += insertCycleCompanion(
                        plan = plan,
                        baseCurrencyId = baseCurrencyId,
                        baseRate = baseRate,
                        planRate = planRate,
                        companionType = companionType,
                        companionCents = companionCents,
                        companionAccountId = companionAccountId,
                        rate = rate,
                        fallbackBig = fallbackBig,
                        fallbackSmall = fallbackSmall,
                        linkId = linkId,
                        timeMs = exec.runTimeMs,
                        installmentIndex = 0,
                        remark = null,
                        nowMs = nowMs,
                    )
                }
                inserted
            }
        }
    }
}
