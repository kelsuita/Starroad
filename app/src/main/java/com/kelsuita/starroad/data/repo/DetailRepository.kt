package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.LocationEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.DetailValidationError
import com.kelsuita.starroad.domain.DetailValidator
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SaveDetailResult {
    data class Success(val primaryId: Long) : SaveDetailResult
    data class ValidationFailed(val error: DetailValidationError) : SaveDetailResult
}

/**
 * Transactional repository for creating, updating, moving, and soft-deleting details,
 * keeping refund child records (`detail_type=4, source=5, cycle_id=parentId`) in strict sync.
 */
class DetailRepository(private val database: StarroadDatabase) {
    suspend fun switchCurrentBook(bookId: Long) = withContext(Dispatchers.IO) {
        database.appConfigDao().put(AppConfigEntity(DatabaseSeeder.KEY_CURRENT_BOOK_ID, bookId.toString()))
    }

    suspend fun loadDetailWithRefunds(detailId: Long): Pair<DetailEntity, List<DetailEntity>>? =
        withContext(Dispatchers.IO) {
            val detail = database.detailDao().getById(detailId) ?: return@withContext null
            val children = if (detail.detailType == 0 || detail.detailType == 1) {
                database.detailDao().getActiveRefundChildren(detailId)
            } else {
                emptyList()
            }
            detail to children
        }

    /** Returns the linked sibling rows when [detail] belongs to a multi-account split. */
    suspend fun loadMultiAccountSiblings(detail: DetailEntity): List<DetailEntity> =
        withContext(Dispatchers.IO) {
            activeMultiSiblings(detail)
        }

    private suspend fun activeMultiSiblings(detail: DetailEntity): List<DetailEntity> {
        if (detail.linkId <= 0L) return emptyList()
        val linked = database.detailDao().getActiveByLinkId(detail.linkId)
        if (linked.size < 2) return emptyList()
        val group = linked.filter { row ->
            row.detailType == detail.detailType &&
                row.smallTypeId == detail.smallTypeId &&
                row.bigTypeId == detail.bigTypeId &&
                row.timeMs == detail.timeMs &&
                row.accountId > 0L
        }
        if (group.size < 2) return emptyList()
        if (group.map { it.accountId }.distinct().size != group.size) return emptyList()
        return group.sortedBy { it.id }
    }

    private fun encodeMemberAmount(memberId: Long, amountCents: Long, existingRaw: String?): String? {
        if (memberId <= 0L) return null
        // Preserve existing multi-member split JSON if the first member matches and has >1 entries
        if (!existingRaw.isNullOrBlank() && existingRaw.contains("\"memberId\":$memberId") && existingRaw.indexOf("\"memberId\"") != existingRaw.lastIndexOf("\"memberId\"")) {
            return existingRaw
        }
        val yuan = "%.2f".format(Locale.US, kotlin.math.abs(amountCents) / 100.0)
        return """{"data":[{"memberId":$memberId,"amount":$yuan}]}"""
    }

    suspend fun saveDetail(
        form: DetailForm,
        nowMs: Long = System.currentTimeMillis(),
    ): SaveDetailResult = withContext(Dispatchers.IO) {
        val error = DetailValidator.validate(form)
        if (error != null) return@withContext SaveDetailResult.ValidationFailed(error)

        val primaryId = database.withTransaction {
            val book = database.bookDao().getById(form.bookId)
            val baseCurrencyId = book?.currencyId ?: 0
            val baseCurrency = database.currencyDao().getById(baseCurrencyId.toLong())
            val inputCurrency = database.currencyDao().getById(form.currencyId.toLong())
            val baseRate = baseCurrency?.rate?.takeIf { it > 0.0 } ?: 1.0
            val inputRate = inputCurrency?.rate?.takeIf { it > 0.0 } ?: 1.0

            val big = if (form.bigTypeId > 0L) database.categoryDao().getBigById(form.bigTypeId) else null
            val small = if (form.smallTypeId > 0L) database.categoryDao().getSmallById(form.smallTypeId) else null
            val effectiveTagIds = if (form.tagIds.isNotEmpty()) {
                form.tagIds.filter { it > 0L }.distinct()
            } else if (form.tagId > 0L) {
                listOf(form.tagId)
            } else {
                emptyList()
            }
            val resolvedTagId = effectiveTagIds.firstOrNull() ?: 0L
            val resolvedTagName = effectiveTagIds
                .mapNotNull { database.tagDao().getById(it)?.name?.takeIf { n -> n.isNotBlank() } }
                .joinToString(",")
                .ifEmpty { null }
            val shop = if (form.shopId > 0L) database.shopDao().getById(form.shopId) else null

            val bookAmount = Money.convert(form.amountCents, inputRate, baseRate)
            var refundCurrencyTotal = 0L
            var refundBookTotal = 0L
            for (r in form.refunds) {
                val rRate = database.currencyDao().getById(r.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: inputRate
                refundCurrencyTotal += Money.convert(r.amountCents, rRate, inputRate)
                refundBookTotal += Money.convert(r.amountCents, rRate, baseRate)
            }

            val existing = form.editId?.let { database.detailDao().getById(it) }
            val existingSiblings = existing?.let { activeMultiSiblings(it) }.orEmpty()

            // Multi-account split (create or edit) keeps linked sibling rows under one DetailLinkEntity
            if (form.multiAccounts.size >= 2) {
                val linkId = if (existingSiblings.isNotEmpty()) {
                    existing!!.linkId
                } else {
                    database.detailDao().insertLink(DetailLinkEntity(name = "组合支付"))
                }
                val byAccount = existingSiblings.associateBy { it.accountId }
                val usedIds = mutableSetOf<Long>()
                var firstId = 0L
                for (alloc in form.multiAccounts) {
                    val acc = database.accountDao().getById(alloc.accountId)
                    val accRate = acc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                    val partBook = Money.convert(alloc.amountCents, inputRate, baseRate)
                    val partAcc = Money.convert(alloc.amountCents, inputRate, accRate)
                    val prev = byAccount[alloc.accountId]
                    val row = DetailEntity(
                        id = prev?.id ?: 0L,
                        bookId = prev?.bookId ?: form.bookId,
                        timeMs = form.timeMs,
                        detailType = form.detailType,
                        source = prev?.source ?: form.source,
                        amountCents = partBook,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = form.currencyId,
                        currencyAmountCents = alloc.amountCents,
                        accountAmountCents = partAcc,
                        accountAmount2Cents = partAcc,
                        baseCurrencyAmountCents = partBook,
                        currencyRate = prev?.currencyRate ?: 0.0,
                        bigTypeId = form.bigTypeId,
                        bigTypeName = big?.name ?: prev?.bigTypeName,
                        smallTypeId = form.smallTypeId,
                        smallTypeName = small?.name ?: prev?.smallTypeName,
                        tagId = resolvedTagId,
                        tagName = resolvedTagName,
                        tagIds = effectiveTagIds.takeIf { it.isNotEmpty() }?.joinToString(","),
                        shopId = form.shopId,
                        shopName = shop?.name,
                        accountId = alloc.accountId,
                        account2Id = 0L,
                        cycleId = prev?.cycleId ?: 0L,
                        installment = prev?.installment ?: 0,
                        refundAmountCents = 0L,
                        refundCurrencyAmountCents = 0L,
                        refundAccountId = prev?.refundAccountId ?: 0L,
                        img = form.img,
                        remark = form.remark.trim().ifEmpty { null },
                        preferentialAmountCents = 0L,
                        outIncludeHandlingFee = if (form.outIncludeHandlingFee) 1 else 0,
                        isReimbursement = if (form.isReimbursement) 1 else 0,
                        bx = form.bx,
                        isPre = if (form.isPre) 1 else 0,
                        isNotInclude = if (form.isNotInclude) 1 else 0,
                        borrowDateMs = form.borrowDateMs,
                        linkId = linkId,
                        locationId = form.locationId,
                        lastUpdateTimeMs = nowMs,
                        memberAmount = encodeMemberAmount(form.memberId, partBook, prev?.memberAmount),
                        createdAtMs = prev?.createdAtMs ?: nowMs,
                    )
                    val rowId = if (prev != null) {
                        database.detailDao().updateDetail(row)
                        prev.id
                    } else {
                        database.detailDao().insertDetail(row)
                    }
                    usedIds += rowId
                    if (prev != null) database.detailDao().deleteActiveRefundChildren(prev.id)
                    if (firstId == 0L) firstId = rowId
                    database.accountDao().updateRecentUse(alloc.accountId, nowMs)
                }
                val staleSiblingIds = existingSiblings.map { it.id }.filter { it !in usedIds }
                if (staleSiblingIds.isNotEmpty()) {
                    database.detailDao().softDeleteByIds(staleSiblingIds, nowMs)
                    database.detailDao().softDeleteRefundChildrenForParents(staleSiblingIds, nowMs)
                    database.detailDao().softDeleteRefundDiffChildrenForParents(staleSiblingIds, nowMs)
                }
                if (existing != null && existing.id !in usedIds && existing.id !in staleSiblingIds) {
                    database.detailDao().softDeleteByIds(listOf(existing.id), nowMs)
                    database.detailDao().softDeleteRefundChildrenForParents(listOf(existing.id), nowMs)
                    database.detailDao().softDeleteRefundDiffChildrenForParents(listOf(existing.id), nowMs)
                }
                if (form.smallTypeId > 0L) database.categoryDao().incrementUseCount(form.smallTypeId)
                return@withTransaction firstId
            }

            // Collapsing an existing multi-account split back to a single account
            if (existingSiblings.isNotEmpty()) {
                val otherIds = existingSiblings.map { it.id }.filter { it != existing?.id }
                if (otherIds.isNotEmpty()) {
                    database.detailDao().softDeleteByIds(otherIds, nowMs)
                    database.detailDao().softDeleteRefundChildrenForParents(otherIds, nowMs)
                }
            }

            val acc1 = database.accountDao().getById(form.accountId)
            val acc1Rate = acc1?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
            val isTransfer = form.detailType == 2
            val isBorrow = form.detailType == 3
            val borrowSmallName = small?.name.orEmpty()
            val borrowInterestEligible = isBorrow && form.interestCents > 0L &&
                (borrowSmallName == "还款" || borrowSmallName == "收款")
            val transferFeeCents = if (isTransfer) form.handlingFeeCents else 0L
            // Xiaoxing: positive fee reduces main amount only when NOT included outside;
            // negative fee (transfer discount) reduces main amount when included outside.
            val feeAdjustment = when {
                transferFeeCents > 0L && !form.outIncludeHandlingFee -> -transferFeeCents
                transferFeeCents < 0L && form.outIncludeHandlingFee -> transferFeeCents
                else -> 0L
            }
            val effectiveTransferInputCents = when {
                isTransfer && transferFeeCents != 0L ->
                    (form.amountCents + feeAdjustment).coerceAtLeast(0L)
                borrowInterestEligible ->
                    (form.amountCents - form.interestCents).coerceAtLeast(0L)
                else -> form.amountCents
            }
            val effectiveBookAmt = Money.convert(effectiveTransferInputCents, inputRate, baseRate)
            val acc1Amount = form.overrideAccountAmountCents?.takeIf { it > 0L }
                ?: Money.convert(effectiveTransferInputCents, inputRate, acc1Rate)
            val finalBookAmount = form.overrideBookAmountCents?.takeIf { it > 0L } ?: effectiveBookAmt

            val acc2Amount = if (form.detailType == 2 || form.detailType == 3) {
                val acc2 = database.accountDao().getById(form.account2Id)
                val acc2Rate = acc2?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                form.overrideAccount2AmountCents?.takeIf { it > 0L }
                    ?: Money.convert(effectiveTransferInputCents, inputRate, acc2Rate)
            } else {
                acc1Amount
            }

            val companionRate = when {
                isTransfer -> RATE_TRANSFER_FEE
                isBorrow -> RATE_LOAN_INTEREST
                else -> 0.0
            }
            val existingCompanion = existing?.let { ex ->
                val oldRate = when (ex.detailType) {
                    2 -> RATE_TRANSFER_FEE
                    3 -> RATE_LOAN_INTEREST
                    else -> 0.0
                }
                if (oldRate != 0.0 && ex.linkId > 0L) {
                    findCompanionDetail(ex.linkId, oldRate, ex.id)
                } else {
                    null
                }
            }
            val needsCompanion = (isTransfer && transferFeeCents != 0L) || borrowInterestEligible
            var parentLinkId = existing?.linkId ?: 0L
            if (needsCompanion && parentLinkId <= 0L) {
                parentLinkId = database.detailDao().insertLink(
                    DetailLinkEntity(name = if (isTransfer) "转账关联" else "借贷关联"),
                )
            } else if (!needsCompanion && existingCompanion != null) {
                if (existingCompanion.isPre != 0) {
                    database.detailDao().hardDeleteByIds(listOf(existingCompanion.id))
                } else {
                    database.detailDao().softDeleteByIds(listOf(existingCompanion.id), nowMs)
                }
                val remaining = database.detailDao().getActiveByLinkId(parentLinkId)
                    .filter { it.id != existing.id }
                if (remaining.isEmpty()) parentLinkId = 0L
            }

            val entity = DetailEntity(
                id = existing?.id ?: 0L,
                bookId = existing?.bookId ?: form.bookId,
                timeMs = form.timeMs,
                detailType = form.detailType,
                source = existing?.source ?: form.source,
                amountCents = finalBookAmount,
                baseCurrencyId = baseCurrencyId,
                currencyId = form.currencyId,
                currencyAmountCents = effectiveTransferInputCents,
                accountAmountCents = acc1Amount,
                accountAmount2Cents = acc2Amount,
                baseCurrencyAmountCents = finalBookAmount,
                currencyRate = existing?.currencyRate ?: 0.0,
                isReimbursement = if (form.isReimbursement) 1 else 0,
                bx = form.bx,
                remark = form.remark.trim().ifEmpty { null },
                isDeleted = 0,
                bigTypeId = form.bigTypeId,
                bigTypeName = big?.name ?: existing?.bigTypeName,
                smallTypeId = form.smallTypeId,
                smallTypeName = small?.name ?: existing?.smallTypeName,
                tagId = resolvedTagId,
                tagName = resolvedTagName,
                tagIds = effectiveTagIds.takeIf { it.isNotEmpty() }?.joinToString(","),
                shopId = form.shopId,
                shopName = shop?.name,
                accountId = form.accountId,
                account2Id = if (form.detailType == 2 || form.detailType == 3) form.account2Id else 0L,
                cycleId = existing?.cycleId ?: 0L,
                installment = existing?.installment ?: 0,
                refundAmountCents = refundBookTotal,
                refundCurrencyAmountCents = refundCurrencyTotal,
                refundAccountId = existing?.refundAccountId ?: 0L,
                img = form.img,
                isPre = if (form.isPre) 1 else 0,
                isNotInclude = if (form.isNotInclude) 1 else 0,
                preferentialAmountCents = form.preferentialCents,
                outIncludeHandlingFee = if (form.outIncludeHandlingFee) 1 else 0,
                bxAmountCents = existing?.bxAmountCents ?: 0L,
                bxCurrencyAmountCents = existing?.bxCurrencyAmountCents ?: 0L,
                borrowDateMs = form.borrowDateMs,
                lastUpdateTimeMs = nowMs,
                memberAmount = if (form.memberSplits.size >= 2) {
                    encodeMultiMemberSplits(form.memberSplits)
                } else {
                    encodeMemberAmount(form.memberId, bookAmount, existing?.memberAmount)
                },
                linkId = if (existingSiblings.isNotEmpty()) 0L else parentLinkId,
                locationId = form.locationId,
                createdAtMs = existing?.createdAtMs ?: nowMs,
            )

            val savedId = if (existing != null) {
                database.detailDao().updateDetail(entity)
                existing.id
            } else {
                database.detailDao().insertDetail(entity)
            }

            // Linked companion detail for transfer handling fee or borrow interest (matching Xiaoxing)
            if (needsCompanion) {
                val companionIsIncome = if (isTransfer) transferFeeCents < 0L else borrowSmallName == "收款"
                val companionType = if (companionIsIncome) 1 else 0
                val companionCents = kotlin.math.abs(
                    if (isTransfer) transferFeeCents else form.interestCents,
                )
                val companionAccountId = if (companionIsIncome) form.account2Id else form.accountId
                val companionAcc = database.accountDao().getById(companionAccountId)
                val companionAccRate = companionAcc?.let {
                    database.currencyDao().getById(it.currencyId.toLong())?.rate
                } ?: 1.0
                val companionBookCents = Money.convert(companionCents, inputRate, baseRate)
                val companionAccCents = Money.convert(companionCents, inputRate, companionAccRate)
                val companionCategory = resolveCompanionCategory(
                    bookId = entity.bookId,
                    detailType = companionType,
                    rate = companionRate,
                    isTransfer = isTransfer,
                )
                val companionBigName = database.categoryDao().getBigById(companionCategory.bigTypeId)?.name
                val companionEntity = DetailEntity(
                    id = existingCompanion?.id ?: 0L,
                    bookId = entity.bookId,
                    timeMs = form.timeMs,
                    detailType = companionType,
                    source = form.source,
                    amountCents = companionBookCents,
                    baseCurrencyId = baseCurrencyId,
                    currencyId = form.currencyId,
                    currencyAmountCents = companionCents,
                    accountAmountCents = companionAccCents,
                    accountAmount2Cents = companionAccCents,
                    baseCurrencyAmountCents = companionBookCents,
                    currencyRate = companionRate,
                    bigTypeId = companionCategory.bigTypeId,
                    bigTypeName = companionBigName,
                    smallTypeId = companionCategory.id,
                    smallTypeName = companionCategory.name,
                    tagId = resolvedTagId,
                    tagName = resolvedTagName,
                    tagIds = effectiveTagIds.takeIf { it.isNotEmpty() }?.joinToString(","),
                    accountId = companionAccountId,
                    account2Id = 0L,
                    cycleId = entity.cycleId,
                    installment = if (isTransfer) entity.installment else 0,
                    memberAmount = encodeMemberAmount(form.memberId, companionBookCents, null),
                    linkId = parentLinkId,
                    lastUpdateTimeMs = nowMs,
                    createdAtMs = existingCompanion?.createdAtMs ?: nowMs,
                )
                if (existingCompanion != null) {
                    database.detailDao().updateDetail(companionEntity)
                } else {
                    database.detailDao().insertDetail(companionEntity)
                }
            }

            // Rebuild active refund children atomically (expense parent -> positive child, income -> negative)
            if (form.detailType == 0 || form.detailType == 1) {
                database.detailDao().deleteActiveRefundChildren(savedId)
                database.detailDao().deleteRefundDiffChildren(savedId)
                if (form.refunds.isNotEmpty()) {
                    val sysRefundSmall = database.categoryDao().getSystemSmallByName(entity.bookId, "退款")
                    val dateFmt = SimpleDateFormat("yyyy年M月d日", Locale.CHINA)
                    val sign = if (form.detailType == 0) 1L else -1L
                    for (r in form.refunds) {
                        val rCurrency = database.currencyDao().getById(r.currencyId.toLong())
                        val rRate = rCurrency?.rate?.takeIf { it > 0.0 } ?: 1.0
                        val rAcc = database.accountDao().getById(r.accountId)
                        val rAccRate = rAcc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                        val signedCur = sign * r.amountCents
                        val signedBook = sign * Money.convert(r.amountCents, rRate, baseRate)
                        val accAmtAbs = r.accountAmountCents?.takeIf { it > 0L } ?: Money.convert(r.amountCents, rRate, rAccRate)
                        val signedAcc = sign * accAmtAbs
                        val smallName = entity.smallTypeName.orEmpty()
                        val autoRemark = "${dateFmt.format(Date(r.timeMs))}${smallName}-退款"
                        val remark = if (r.remark.isBlank() || r.remark.endsWith("-退款")) autoRemark else r.remark.trim()
                        database.detailDao().insertDetail(
                            DetailEntity(
                                bookId = entity.bookId,
                                timeMs = r.timeMs,
                                detailType = 4,
                                source = 5,
                                amountCents = signedBook,
                                baseCurrencyId = baseCurrencyId,
                                currencyId = r.currencyId,
                                currencyAmountCents = signedCur,
                                accountAmountCents = signedAcc,
                                accountAmount2Cents = signedAcc,
                                baseCurrencyAmountCents = signedBook,
                                bigTypeId = sysRefundSmall?.bigTypeId ?: 0L,
                                bigTypeName = "系统",
                                smallTypeId = sysRefundSmall?.id ?: 0L,
                                smallTypeName = "退款",
                                accountId = r.accountId,
                                cycleId = savedId,
                                remark = remark,
                                lastUpdateTimeMs = nowMs,
                                createdAtMs = nowMs,
                            ),
                        )
                    }
                }
            }

            if (form.accountId > 0L) database.accountDao().updateRecentUse(form.accountId, nowMs)
            if (form.smallTypeId > 0L) database.categoryDao().incrementUseCount(form.smallTypeId)
            savedId
        }

        SaveDetailResult.Success(primaryId)
    }

    suspend fun softDeleteDetails(ids: Collection<Long>, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val list = ids.toList()
            database.withTransaction {
                val rows = database.detailDao().getByIds(list)
                val companionIds = rows
                    .filter { (it.detailType == 2 || it.detailType == 3) && it.linkId > 0L }
                    .flatMap { row ->
                        val rate = if (row.detailType == 2) RATE_TRANSFER_FEE else RATE_LOAN_INTEREST
                        database.detailDao().getActiveByLinkId(row.linkId)
                            .filter { it.id != row.id && kotlin.math.abs(it.currencyRate - rate) < 0.001 }
                            .map { it.id }
                    }
                    .distinct()
                val allRows = rows + if (companionIds.isEmpty()) emptyList() else database.detailDao().getByIds(companionIds)
                val preIds = allRows.filter { it.isPre != 0 }.map { it.id }
                val normalIds = allRows.filter { it.isPre == 0 }.map { it.id }
                if (preIds.isNotEmpty()) {
                    database.detailDao().hardDeleteByIds(preIds)
                }
                if (normalIds.isNotEmpty()) {
                    database.detailDao().softDeleteByIds(normalIds, nowMs)
                    database.detailDao().softDeleteRefundChildrenForParents(normalIds, nowMs)
                    database.detailDao().softDeleteRefundDiffChildrenForParents(normalIds, nowMs)
                }
            }
        }

    suspend fun settleReimbursements(
        selectedIds: List<Long>,
        targetAccountId: Long,
        actualAmountCents: Long,
        confirmTimeMs: Long,
        complete: Boolean,
        customRemark: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (selectedIds.isEmpty() || targetAccountId <= 0L) return@withContext false
        database.withTransaction {
            val selected = database.detailDao().getByIds(selectedIds)
                .filter { it.isDeleted == 0 && it.isPre == 0 && it.detailType == 0 && it.bx == 1 }
            val plan = ReimbursementEngine.planSettlement(selected, actualAmountCents, complete, nowMs)
                ?: return@withTransaction false
            val first = selected.first()
            val book = database.bookDao().getById(first.bookId)
            val baseCurrencyId = book?.currencyId ?: 0
            val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
            val targetAcc = database.accountDao().getById(targetAccountId) ?: return@withTransaction false
            val targetRate = database.currencyDao().getById(targetAcc.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0

            val existingLinkId = first.linkId
            val existingLink = if (existingLinkId > 0L) {
                database.detailDao().getAllLinks().firstOrNull { it.id == existingLinkId }
            } else null
            val linkId = if (existingLink != null && existingLink.name == "报销关联") {
                existingLink.id
            } else {
                database.detailDao().insertLink(DetailLinkEntity(name = "报销关联"))
            }

            for (updated in plan.updatedExpenses) {
                database.detailDao().updateDetail(updated.copy(linkId = linkId))
            }

            val reimburseSmall = ensureSmallCategory(first.bookId, "收入", "报销款", 1, 5)
            if (plan.receiptAmountCents > 0L) {
                val accAmt = Money.convert(plan.receiptAmountCents, baseRate, targetRate)
                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = first.bookId,
                        timeMs = confirmTimeMs,
                        detailType = 1,
                        source = 0,
                        amountCents = plan.receiptAmountCents,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = baseCurrencyId,
                        currencyAmountCents = plan.receiptAmountCents,
                        accountAmountCents = accAmt,
                        accountAmount2Cents = accAmt,
                        baseCurrencyAmountCents = plan.receiptAmountCents,
                        bx = 2,
                        bigTypeId = reimburseSmall.bigTypeId,
                        bigTypeName = "收入",
                        smallTypeId = reimburseSmall.id,
                        smallTypeName = reimburseSmall.name,
                        shopId = first.shopId,
                        shopName = first.shopName,
                        accountId = targetAccountId,
                        cycleId = if (selected.size == 1) first.id else 0L,
                        linkId = linkId,
                        remark = customRemark?.trim()?.takeIf { it.isNotEmpty() } ?: plan.receiptRemark,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }

            val diffType = plan.diffDetailType
            if (diffType != null && plan.diffAmountCents > 0L) {
                val diffSmall = if (diffType == 1) {
                    reimburseSmall
                } else {
                    ensureSmallCategory(first.bookId, "人情", "代付款", 0, 4)
                }
                val diffAccAmt = Money.convert(plan.diffAmountCents, baseRate, targetRate)
                database.detailDao().insertDetail(
                    DetailEntity(
                        bookId = first.bookId,
                        timeMs = confirmTimeMs + 1L,
                        detailType = diffType,
                        source = 0,
                        amountCents = plan.diffAmountCents,
                        baseCurrencyId = baseCurrencyId,
                        currencyId = baseCurrencyId,
                        currencyAmountCents = plan.diffAmountCents,
                        accountAmountCents = diffAccAmt,
                        accountAmount2Cents = diffAccAmt,
                        baseCurrencyAmountCents = plan.diffAmountCents,
                        bx = 0,
                        bigTypeId = diffSmall.bigTypeId,
                        bigTypeName = if (diffType == 1) "收入" else "人情",
                        smallTypeId = diffSmall.id,
                        smallTypeName = diffSmall.name,
                        shopId = first.shopId,
                        shopName = first.shopName,
                        accountId = targetAccountId,
                        linkId = linkId,
                        remark = plan.diffRemark,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }
            database.accountDao().updateRecentUse(targetAccountId, nowMs)
            true
        }
    }

    suspend fun confirmPreDetails(
        selectedIds: List<Long>,
        targetAccountId: Long,
        confirmTimeMs: Long,
        actualAmountCents: Long?,
        merge: Boolean,
        noteSuffix: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (selectedIds.isEmpty() || targetAccountId <= 0L) return@withContext false
        database.withTransaction {
            val selected = database.detailDao().getByIds(selectedIds)
                .filter { it.isDeleted == 0 && it.isPre == 1 }
            val plan = ReceivablePayableEngine.planConfirmation(
                selected = selected,
                targetAccountId = targetAccountId,
                confirmTimeMs = confirmTimeMs,
                actualAmountCents = actualAmountCents,
                merge = merge,
                noteSuffix = noteSuffix,
            ) ?: return@withTransaction false

            val targetAcc = database.accountDao().getById(targetAccountId) ?: return@withTransaction false
            val targetRate = database.currencyDao().getById(targetAcc.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
            val book = database.bookDao().getById(selected.first().bookId)
            val baseRate = database.currencyDao().getById((book?.currencyId ?: 0).toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0

            for (row in plan.toUpdate) {
                val accAmt = Money.convert(row.amountCents, baseRate, targetRate)
                database.detailDao().updateDetail(row.copy(accountAmountCents = accAmt, accountAmount2Cents = accAmt))
            }
            for (row in plan.toInsert) {
                val accAmt = Money.convert(row.amountCents, baseRate, targetRate)
                database.detailDao().insertDetail(row.copy(accountAmountCents = accAmt, accountAmount2Cents = accAmt))
            }
            if (plan.toHardDeleteIds.isNotEmpty()) {
                database.detailDao().hardDeleteByIds(plan.toHardDeleteIds)
            }
            database.accountDao().updateRecentUse(targetAccountId, nowMs)
            true
        }
    }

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

    suspend fun moveDetailsToBook(
        ids: Collection<Long>,
        targetBookId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        database.withTransaction {
            database.detailDao().moveBookForIds(ids.toList(), targetBookId, nowMs)
        }
    }

    suspend fun batchUpdateDetails(
        ids: Collection<Long>,
        accountId: Long? = null,
        tagId: Long? = null,
        clearTag: Boolean = false,
        shopId: Long? = null,
        clearShop: Boolean = false,
        remark: String? = null,
        isNotInclude: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        database.withTransaction {
            val rows = database.detailDao().getByIds(ids.toList()).filter { it.isDeleted == 0 }
            if (rows.isEmpty()) return@withTransaction 0
            val resolvedTagName = tagId?.takeIf { it > 0L }?.let { database.tagDao().getById(it)?.name }
            val resolvedShopName = shopId?.takeIf { it > 0L }?.let { database.shopDao().getById(it)?.name }
            rows.forEach { row ->
                var next = row.copy(lastUpdateTimeMs = nowMs)
                if (accountId != null && accountId > 0L) {
                    next = next.copy(accountId = accountId)
                }
                if (clearTag) {
                    next = next.copy(tagId = 0L, tagName = null, tagIds = null)
                } else if (tagId != null && tagId > 0L) {
                    next = next.copy(tagId = tagId, tagName = resolvedTagName, tagIds = tagId.toString())
                }
                if (clearShop) {
                    next = next.copy(shopId = 0L, shopName = null)
                } else if (shopId != null && shopId > 0L) {
                    next = next.copy(shopId = shopId, shopName = resolvedShopName)
                }
                if (remark != null) {
                    next = next.copy(remark = remark.trim().ifEmpty { null })
                }
                if (isNotInclude != null) {
                    next = next.copy(isNotInclude = isNotInclude)
                }
                database.detailDao().updateDetail(next)
            }
            rows.size
        }
    }

    suspend fun mergeDetails(
        ids: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (ids.size < 2) return@withContext false
        database.withTransaction {
            val rows = database.detailDao().getByIds(ids.toList())
                .filter { it.isDeleted == 0 }
                .sortedWith(compareBy<DetailEntity> { it.timeMs }.thenBy { it.id })
            if (rows.size < 2) return@withTransaction false
            val first = rows.first()
            val compatible = rows.all {
                it.bookId == first.bookId &&
                    it.detailType == first.detailType &&
                    it.currencyId == first.currencyId &&
                    it.accountId == first.accountId &&
                    it.account2Id == first.account2Id
            }
            if (!compatible) return@withTransaction false
            val remarks = rows.mapNotNull { it.remark?.takeIf(String::isNotBlank) }.distinct()
            val mergedIds = rows.drop(1).map { it.id }
            database.detailDao().updateDetail(
                first.copy(
                    amountCents = rows.sumOf { it.amountCents },
                    currencyAmountCents = rows.sumOf { it.currencyAmountCents },
                    baseCurrencyAmountCents = rows.sumOf { it.baseCurrencyAmountCents },
                    accountAmountCents = rows.sumOf { it.accountAmountCents },
                    accountAmount2Cents = rows.sumOf { it.accountAmount2Cents },
                    remark = remarks.joinToString(" / ").takeIf { it.isNotBlank() } ?: first.remark,
                    lastUpdateTimeMs = nowMs,
                ),
            )
            database.detailDao().softDeleteByIds(mergedIds, nowMs)
            database.detailDao().softDeleteRefundChildrenForParents(mergedIds, nowMs)
            true
        }
    }

    suspend fun linkDetails(
        ids: Collection<Long>,
        name: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Long? = withContext(Dispatchers.IO) {
        if (ids.size < 2) return@withContext null
        val cleanName = name.trim().ifBlank { "关联明细" }
        database.withTransaction {
            val rows = database.detailDao().getByIds(ids.toList()).filter { it.isDeleted == 0 }
            if (rows.size < 2) return@withTransaction null
            val affectedOldLinks = rows.map { it.linkId }.filter { it > 0L }.distinct()
            val linkId = database.detailDao().insertLink(DetailLinkEntity(name = cleanName))
            rows.forEach { row ->
                database.detailDao().updateDetail(row.copy(linkId = linkId, lastUpdateTimeMs = nowMs))
            }
            // Clean up any previous link groups left with fewer than 2 active records
            affectedOldLinks.forEach { oldId ->
                val remaining = database.detailDao().getActiveByLinkId(oldId)
                if (remaining.size < 2) {
                    if (remaining.isNotEmpty()) {
                        database.detailDao().clearLinkIdForIds(remaining.map { it.id }, nowMs)
                    }
                    database.detailDao().deleteLinkById(oldId)
                }
            }
            linkId
        }
    }

    suspend fun renameLink(
        linkId: Long,
        newName: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (linkId <= 0L || trimmed.isBlank()) return@withContext false
        val existing = database.detailDao().getLinkById(linkId) ?: return@withContext false
        if (existing.name == "退款关联") return@withContext false
        database.detailDao().updateLinkName(linkId, trimmed)
        true
    }

    suspend fun unlinkAll(
        linkId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (linkId <= 0L) return@withContext 0
        database.withTransaction {
            val active = database.detailDao().getActiveByLinkId(linkId)
            database.detailDao().clearLinkIdByLink(linkId, nowMs)
            database.detailDao().deleteLinkById(linkId)
            active.size
        }
    }

    suspend fun unlinkDetails(
        ids: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        database.withTransaction {
            val rows = database.detailDao().getByIds(ids.toList()).filter { it.isDeleted == 0 && it.linkId > 0L }
            if (rows.isEmpty()) return@withTransaction 0
            val affectedLinks = rows.map { it.linkId }.distinct()
            database.detailDao().clearLinkIdForIds(rows.map { it.id }, nowMs)
            affectedLinks.forEach { linkId ->
                val remaining = database.detailDao().getActiveByLinkId(linkId)
                if (remaining.size < 2) {
                    if (remaining.isNotEmpty()) {
                        database.detailDao().clearLinkIdForIds(remaining.map { it.id }, nowMs)
                    }
                    database.detailDao().deleteLinkById(linkId)
                }
            }
            rows.size
        }
    }

    suspend fun toggleReconciled(ids: Collection<Long>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        val key = "detail_reconciled_ids"
        val existing = database.appConfigDao().get(key)
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            .orEmpty()
        val selected = ids.toSet()
        val next = if (selected.all { it in existing }) existing - selected else existing + selected
        database.appConfigDao().put(AppConfigEntity(key, next.sorted().joinToString(",")))
        selected.size
    }

    suspend fun saveLocation(
        latitude: Double,
        longitude: Double,
        address: String,
    ): Long = withContext(Dispatchers.IO) {
        database.detailDao().insertLocation(
            LocationEntity(
                latitude = latitude,
                longitude = longitude,
                address = address,
                addressDetail = address,
            ),
        )
    }

    suspend fun loadLocation(locationId: Long): LocationEntity? = withContext(Dispatchers.IO) {
        if (locationId <= 0L) null else database.detailDao().getLocationById(locationId)
    }

    suspend fun loadLinkedGroup(linkId: Long): List<DetailEntity> = withContext(Dispatchers.IO) {
        if (linkId <= 0L) emptyList() else database.detailDao().getActiveByLinkId(linkId)
    }

    suspend fun loadCompanionDetail(detail: DetailEntity): DetailEntity? = withContext(Dispatchers.IO) {
        val rate = when (detail.detailType) {
            2 -> RATE_TRANSFER_FEE
            3 -> RATE_LOAN_INTEREST
            else -> return@withContext null
        }
        findCompanionDetail(detail.linkId, rate, detail.id)
    }

    private suspend fun findCompanionDetail(linkId: Long, rate: Double, excludeId: Long): DetailEntity? {
        if (linkId <= 0L) return null
        return database.detailDao().getActiveByLinkId(linkId)
            .firstOrNull { it.id != excludeId && kotlin.math.abs(it.currencyRate - rate) < 0.001 }
    }

    private suspend fun resolveCompanionCategory(
        bookId: Long,
        detailType: Int,
        rate: Double,
        isTransfer: Boolean,
    ): CategorySmallEntity {
        val last = database.detailDao().findLatestCompanion(bookId, detailType, rate)
        if (last != null && last.smallTypeId > 0L) {
            database.categoryDao().getSmallById(last.smallTypeId)?.let { return it }
        }
        return if (isTransfer) {
            if (detailType == 0) ensureSmallCategory(bookId, "居家", "手续费", 0, 0)
            else ensureSmallCategory(bookId, "收入", "福利补贴", 1, 1)
        } else {
            if (detailType == 0) ensureSmallCategory(bookId, "投资", "利息支出", 0, 0)
            else ensureSmallCategory(bookId, "收入", "利息", 1, 1)
        }
    }

    suspend fun duplicateLinkedGroup(
        linkId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (linkId <= 0L) return@withContext 0
        database.withTransaction {
            val group = database.detailDao().getActiveByLinkId(linkId)
            if (group.isEmpty()) return@withTransaction 0
            val origName = database.detailDao().getLinkById(linkId)?.name?.takeIf { it.isNotBlank() } ?: "关联明细"
            val newLinkId = database.detailDao().insertLink(DetailLinkEntity(name = origName))
            group.forEach { d ->
                database.detailDao().insertDetail(
                    d.copy(
                        id = 0L,
                        timeMs = nowMs,
                        linkId = newLinkId,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }
            group.size
        }
    }

    /**
     * Splits an existing detail into 2+ parts (updating the original to part[0] and inserting
     * the remaining parts linked together in a shared [DetailLinkEntity] group).
     */
    suspend fun splitDetail(
        detailId: Long,
        parts: List<Pair<Long, String>>, // (amountCents, remark)
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        val valid = parts.filter { it.first > 0L }
        if (valid.size < 2) return@withContext false
        database.withTransaction {
            val orig = database.detailDao().getById(detailId) ?: return@withTransaction false
            val linkId = if (orig.linkId > 0L) {
                orig.linkId
            } else {
                database.detailDao().insertLink(DetailLinkEntity(name = "拆分明细"))
            }
            val origTotal = orig.amountCents.coerceAtLeast(1L)
            fun scaled(base: Long, partAmt: Long): Long =
                if (orig.amountCents <= 0L) partAmt else Math.round(base.toDouble() * partAmt / origTotal)

            val first = valid.first()
            database.detailDao().updateDetail(
                orig.copy(
                    amountCents = first.first,
                    currencyAmountCents = scaled(orig.currencyAmountCents, first.first),
                    accountAmountCents = scaled(orig.accountAmountCents, first.first),
                    accountAmount2Cents = scaled(orig.accountAmount2Cents, first.first),
                    baseCurrencyAmountCents = first.first,
                    remark = first.second.trim().ifBlank { orig.remark },
                    linkId = linkId,
                    lastUpdateTimeMs = nowMs,
                ),
            )
            valid.drop(1).forEach { (amt, rmk) ->
                database.detailDao().insertDetail(
                    orig.copy(
                        id = 0L,
                        amountCents = amt,
                        currencyAmountCents = scaled(orig.currencyAmountCents, amt),
                        accountAmountCents = scaled(orig.accountAmountCents, amt),
                        accountAmount2Cents = scaled(orig.accountAmount2Cents, amt),
                        baseCurrencyAmountCents = amt,
                        remark = rmk.trim().ifBlank { orig.remark },
                        linkId = linkId,
                        refundAmountCents = 0L,
                        refundCurrencyAmountCents = 0L,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }
            true
        }
    }

    private fun encodeMultiMemberSplits(splits: List<Pair<Long, Long>>): String =
        splits.joinToString(prefix = "[", postfix = "]") { (mId, amt) ->
            """{"memberId":$mId,"amount":${amt / 100.0}}"""
        }

    companion object {
        /** Xiaoxing magic currencyRate values for linked companion rows. */
        const val RATE_TRANSFER_FEE = -1.0
        const val RATE_LOAN_INTEREST = -2.0
        const val RATE_REIMBURSE_DIFF = -3.0
        const val RATE_REFUND_DIFF = -4.0
    }
}
