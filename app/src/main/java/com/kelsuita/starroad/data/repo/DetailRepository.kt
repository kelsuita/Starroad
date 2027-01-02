package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.LocationEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.ShopGroupEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.domain.AccountCurrencyRules
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.DetailValidationError
import com.kelsuita.starroad.domain.DetailValidator
import com.kelsuita.starroad.domain.MemberSplitCodec
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import com.kelsuita.starroad.domain.ReimbursementEngine
import com.kelsuita.starroad.domain.TagCodec
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SaveDetailResult {
    data class Success(val primaryId: Long) : SaveDetailResult
    data class ValidationFailed(val error: DetailValidationError) : SaveDetailResult
}

data class MoveDetailsResult(
    val moved: Int,
    val failed: Int,
)

sealed interface SplitDetailResult {
    data class Success(val ids: List<Long>) : SplitDetailResult
    data class Failed(val messageKey: String, val partIndex: Int = 0) : SplitDetailResult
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
        // Preserve existing multi-member split JSON only when the selected member is the first
        // entry and the record truly contains multiple distinct members (never substring matching).
        val existingEntries = MemberSplitCodec.parseEntries(existingRaw)
        if (existingEntries.map { it.memberId }.distinct().size > 1 &&
            existingEntries.firstOrNull()?.memberId == memberId
        ) {
            return existingRaw
        }
        return MemberSplitCodec.encodeSingle(memberId, amountCents)
    }

    private fun scaleMemberSplitsToInputPart(
        splits: List<Pair<Long, Long>>,
        partInputCents: Long,
        totalInputCents: Long,
    ): String? {
        if (splits.isEmpty() || partInputCents <= 0L || totalInputCents <= 0L) return null
        var allocated = 0L
        val entries = splits.mapIndexed { index, (memberId, amountCents) ->
            val share = if (index == splits.lastIndex) {
                (partInputCents - allocated).coerceAtLeast(0L)
            } else {
                val v = Math.round(amountCents.toDouble() * partInputCents.toDouble() / totalInputCents.toDouble())
                allocated += v
                v.coerceAtLeast(0L)
            }
            MemberSplitCodec.Entry(
                memberId = memberId,
                amountYuan = java.math.BigDecimal.valueOf(share.coerceAtLeast(0L)).movePointLeft(2),
            )
        }
        return MemberSplitCodec.encodeEntries(entries)
    }

    suspend fun saveDetail(
        form: DetailForm,
        nowMs: Long = System.currentTimeMillis(),
    ): SaveDetailResult = withContext(Dispatchers.IO) {
        database.withTransaction {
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

            val validationAccounts = database.accountDao().getActiveAccounts()
            val validationCurrencies = database.currencyDao().getAll()
            val validationForm = form.copy(
                smallTypeName = small?.name,
                smallTypeDetailType = small?.detailType ?: form.smallTypeDetailType,
                activeAccountIds = validationAccounts.mapTo(HashSet()) { it.id },
                accountBooks = validationAccounts.associate { it.id to it.books },
                accountTypes = validationAccounts.associate { it.id to it.type },
                currencyRates = validationCurrencies.associate { it.id.toInt() to it.rate },
                shopBookId = shop?.bookId,
            )
            val error = DetailValidator.validate(validationForm)
            if (error != null) return@withTransaction SaveDetailResult.ValidationFailed(error)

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
                        bookId = form.bookId,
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
                        memberAmount = if (form.memberSplits.size >= 2) {
                            scaleMemberSplitsToInputPart(
                                splits = form.memberSplits,
                                partInputCents = alloc.amountCents,
                                totalInputCents = form.amountCents,
                            )
                        } else {
                            encodeMemberAmount(form.memberId, alloc.amountCents, prev?.memberAmount)
                        },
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
                if (existing != null && existing.bookId != form.bookId) {
                    ensureSingleBookLink(linkId, nowMs)
                }
                if (form.smallTypeId > 0L) database.categoryDao().incrementUseCount(form.smallTypeId)
                return@withTransaction SaveDetailResult.Success(firstId)
            }

            // Collapsing an existing multi-account split back to a single account
            val collapsedFromMulti = existingSiblings.isNotEmpty()
            val collapsedOldLinkId = if (collapsedFromMulti) existing?.linkId ?: 0L else 0L
            if (collapsedFromMulti) {
                val otherIds = existingSiblings.map { it.id }.filter { it != existing?.id }
                if (otherIds.isNotEmpty()) {
                    database.detailDao().softDeleteByIds(otherIds, nowMs)
                    database.detailDao().softDeleteRefundChildrenForParents(otherIds, nowMs)
                    database.detailDao().softDeleteRefundDiffChildrenForParents(otherIds, nowMs)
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
            val companionAccountMatches = existingCompanion?.let { comp ->
                val expectedCompanionAccountId = when {
                    isTransfer -> if (transferFeeCents < 0L) form.account2Id else form.accountId
                    else -> if (borrowSmallName == "收款") form.account2Id else form.accountId
                }
                comp.accountId == expectedCompanionAccountId
            } ?: true
            val companionUnchanged = when (form.detailType) {
                2 -> needsCompanion == (existingCompanion != null) &&
                    (existingCompanion?.currencyAmountCents ?: 0L) == kotlin.math.abs(transferFeeCents) &&
                    (existing?.outIncludeHandlingFee != 0) == form.outIncludeHandlingFee &&
                    companionAccountMatches
                3 -> needsCompanion == (existingCompanion != null) &&
                    (existingCompanion?.currencyAmountCents ?: 0L) ==
                    (if (borrowInterestEligible) kotlin.math.abs(form.interestCents) else 0L) &&
                    companionAccountMatches
                else -> existingCompanion == null
            }
            val moneyContextUnchanged = existing != null &&
                !collapsedFromMulti &&
                existing.bookId == form.bookId &&
                existing.detailType == form.detailType &&
                existing.currencyId == form.currencyId &&
                existing.accountId == form.accountId &&
                existing.account2Id == (if (form.detailType == 2 || form.detailType == 3) form.account2Id else 0L) &&
                form.overrideBookAmountCents == null &&
                form.overrideAccountAmountCents == null &&
                form.overrideAccount2AmountCents == null &&
                existing.currencyAmountCents == effectiveTransferInputCents &&
                companionUnchanged

            val acc1Amount = when {
                moneyContextUnchanged -> existing!!.accountAmountCents
                else -> form.overrideAccountAmountCents?.takeIf { it > 0L }
                    ?: Money.convert(effectiveTransferInputCents, inputRate, acc1Rate)
            }
            val finalBookAmount = when {
                moneyContextUnchanged -> existing!!.amountCents
                else -> form.overrideBookAmountCents?.takeIf { it > 0L } ?: effectiveBookAmt
            }

            val acc2Amount = if (form.detailType == 2 || form.detailType == 3) {
                if (moneyContextUnchanged) {
                    existing!!.accountAmount2Cents
                } else {
                    val acc2 = database.accountDao().getById(form.account2Id)
                    val acc2Rate = acc2?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                    form.overrideAccount2AmountCents?.takeIf { it > 0L }
                        ?: Money.convert(effectiveTransferInputCents, inputRate, acc2Rate)
                }
            } else {
                acc1Amount
            }

            var parentLinkId = if (collapsedFromMulti) 0L else (existing?.linkId ?: 0L)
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
                    .filter { it.id != existing?.id }
                if (remaining.isEmpty()) parentLinkId = 0L
            }

            val entity = DetailEntity(
                id = existing?.id ?: 0L,
                bookId = form.bookId,
                timeMs = form.timeMs,
                detailType = form.detailType,
                source = existing?.source ?: form.source,
                amountCents = finalBookAmount,
                baseCurrencyId = baseCurrencyId,
                currencyId = form.currencyId,
                currencyAmountCents = if (moneyContextUnchanged) existing!!.currencyAmountCents else effectiveTransferInputCents,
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
                    encodeMemberAmount(form.memberId, form.amountCents, existing?.memberAmount)
                },
                linkId = parentLinkId,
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
                val keepCompanion = moneyContextUnchanged && existingCompanion != null
                val companionBookCents = if (keepCompanion) {
                    existingCompanion!!.amountCents
                } else {
                    Money.convert(companionCents, inputRate, baseRate)
                }
                val companionAccCents = if (keepCompanion) {
                    existingCompanion!!.accountAmountCents
                } else {
                    Money.convert(companionCents, inputRate, companionAccRate)
                }
                val companionCurrencyCents = if (keepCompanion) {
                    existingCompanion!!.currencyAmountCents
                } else {
                    companionCents
                }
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
                    currencyAmountCents = companionCurrencyCents,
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
                    memberAmount = encodeMemberAmount(form.memberId, companionCurrencyCents, null),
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
            val linkCleanupCandidates = LinkedHashSet<Long>()
            existing?.linkId?.takeIf { it > 0L }?.let { linkCleanupCandidates += it }
            existingCompanion?.linkId?.takeIf { it > 0L }?.let { linkCleanupCandidates += it }
            collapsedOldLinkId.takeIf { it > 0L }?.let { linkCleanupCandidates += it }
            if (existing != null && existing.bookId != form.bookId && parentLinkId > 0L) {
                ensureSingleBookLink(parentLinkId, nowMs)
            }
            for (lid in linkCleanupCandidates) {
                if (lid == parentLinkId && needsCompanion) continue
                val active = database.detailDao().getActiveByLinkId(lid)
                if (active.isEmpty()) database.detailDao().deleteLinkById(lid)
            }

            // Rebuild active refund children atomically only when refunds or book/type context changed,
            // preserving existing FX refund-diff rows (RATE_REFUND_DIFF) when refunds are untouched.
            if (form.detailType == 0 || form.detailType == 1) {
                val existingRefunds = if (existing != null) {
                    database.detailDao().getActiveRefundChildren(savedId)
                } else {
                    emptyList()
                }
                val refundsUnchanged = existing != null &&
                    existing.bookId == entity.bookId &&
                    existing.detailType == form.detailType &&
                    existingRefunds.size == form.refunds.size &&
                    existingRefunds.zip(form.refunds).all { (oldRow, draft) ->
                        val oldAmt = kotlin.math.abs(
                            if (oldRow.currencyAmountCents != 0L) oldRow.currencyAmountCents else oldRow.amountCents,
                        )
                        oldAmt == draft.amountCents &&
                            oldRow.accountId == draft.accountId &&
                            oldRow.timeMs == draft.timeMs &&
                            oldRow.currencyId == draft.currencyId &&
                            oldRow.remark.orEmpty() == draft.remark.trim()
                    }
                if (!refundsUnchanged) {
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
            }

            if (form.accountId > 0L) database.accountDao().updateRecentUse(form.accountId, nowMs)
            if (form.smallTypeId > 0L) database.categoryDao().incrementUseCount(form.smallTypeId)
            SaveDetailResult.Success(savedId)
        }
    }

    private suspend fun ensureSingleBookLink(linkId: Long, nowMs: Long) {
        if (linkId <= 0L) return
        val active = database.detailDao().getActiveByLinkId(linkId)
        val groups = active.groupBy { it.bookId }
        if (groups.size <= 1) {
            if (active.size < 2) {
                if (active.isNotEmpty()) {
                    database.detailDao().clearLinkIdForIds(active.map { it.id }, nowMs)
                }
                database.detailDao().deleteLinkById(linkId)
            }
            return
        }
        val linkName = database.detailDao().getAllLinks().firstOrNull { it.id == linkId }?.name
        val ordered = groups.entries.sortedWith(
            compareByDescending<Map.Entry<Long, List<DetailEntity>>> { it.value.size }
                .thenBy { it.key },
        )
        for ((_, rows) in ordered.drop(1)) {
            if (rows.size >= 2) {
                val newLinkId = database.detailDao().insertLink(DetailLinkEntity(name = linkName))
                rows.forEach { row ->
                    database.detailDao().updateDetail(row.copy(linkId = newLinkId, lastUpdateTimeMs = nowMs))
                }
            } else {
                rows.forEach { row ->
                    database.detailDao().updateDetail(row.copy(linkId = 0L, lastUpdateTimeMs = nowMs))
                }
            }
        }
    }

    private fun isCompanionRate(rate: Double): Boolean =
        kotlin.math.abs(rate - RATE_TRANSFER_FEE) < 0.001 ||
            kotlin.math.abs(rate - RATE_LOAN_INTEREST) < 0.001

    suspend fun softDeleteDetails(ids: Collection<Long>, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val list = ids.toList()
            database.withTransaction {
                val rows = database.detailDao().getByIds(list).filter { it.isDeleted == 0 }
                if (rows.isEmpty()) return@withTransaction
                val expanded = LinkedHashMap<Long, DetailEntity>()
                rows.forEach { expanded[it.id] = it }
                // Select companion rows (transfer fee / installment fee / loan interest) together with their parent.
                rows.forEach { row ->
                    if (row.linkId <= 0L) return@forEach
                    if (isCompanionRate(row.currencyRate)) {
                        database.detailDao().getActiveByLinkId(row.linkId)
                            .filter { it.id != row.id && !isCompanionRate(it.currencyRate) }
                            .forEach { expanded[it.id] = it }
                    } else {
                        database.detailDao().getActiveByLinkId(row.linkId)
                            .filter { it.id != row.id && isCompanionRate(it.currencyRate) }
                            .forEach { expanded[it.id] = it }
                    }
                }
                val allRows = expanded.values.toList()
                val preIds = allRows.filter { it.isPre != 0 }.mapTo(LinkedHashSet()) { it.id }
                val companionIdsOfPre = allRows.filter { isCompanionRate(it.currencyRate) && it.linkId > 0L }.filter { companion ->
                    allRows.any { it.linkId == companion.linkId && it.id in preIds }
                }.map { it.id }
                preIds.addAll(companionIdsOfPre)
                val normalIds = allRows.map { it.id }.filter { it !in preIds }
                if (preIds.isNotEmpty()) {
                    database.detailDao().hardDeleteByIds(preIds.toList())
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
            if (selected.isEmpty()) return@withTransaction false
            val targetAcc = database.accountDao().getById(targetAccountId) ?: return@withTransaction false
            val targetRate = database.currencyDao().getById(targetAcc.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
            val totalRemaining = selected.sumOf { ReimbursementEngine.remainingCents(it) }
            if (totalRemaining <= 0L) return@withTransaction false

            val groups = selected.groupBy { it.bookId }.values.toList()
            var settledAny = false
            var allocatedActual = 0L
            groups.forEachIndexed { groupIdx, groupRows ->
                val groupRemaining = groupRows.sumOf { ReimbursementEngine.remainingCents(it) }
                if (groupRemaining <= 0L) return@forEachIndexed
                val groupActual = if (groups.size == 1) {
                    actualAmountCents
                } else if (groupIdx == groups.lastIndex) {
                    (actualAmountCents - allocatedActual).coerceAtLeast(0L)
                } else {
                    ((actualAmountCents.toDouble() * groupRemaining.toDouble()) / totalRemaining.toDouble()).toLong()
                }
                allocatedActual += groupActual
                val plan = ReimbursementEngine.planSettlement(groupRows, groupActual, complete, nowMs)
                    ?: return@forEachIndexed
                val first = groupRows.first()
                val book = database.bookDao().getById(first.bookId)
                val baseCurrencyId = book?.currencyId ?: 0
                val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0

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
                            cycleId = if (groupRows.size == 1) first.id else 0L,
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
                settledAny = true
            }
            if (!settledAny) return@withTransaction false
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
            if (selected.isEmpty()) return@withTransaction false
            val targetAcc = database.accountDao().getById(targetAccountId) ?: return@withTransaction false
            val targetRate = database.currencyDao().getById(targetAcc.currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
            val groups = selected.groupBy { it.bookId }.values.toList()
            var confirmedAny = false
            groups.forEachIndexed { groupIdx, groupRows ->
                val groupActual = if (groups.size == 1) actualAmountCents else null
                val plan = ReceivablePayableEngine.planConfirmation(
                    selected = groupRows,
                    targetAccountId = targetAccountId,
                    confirmTimeMs = confirmTimeMs + groupIdx,
                    actualAmountCents = groupActual,
                    merge = merge,
                    noteSuffix = noteSuffix,
                ) ?: return@forEachIndexed
                val book = database.bookDao().getById(groupRows.first().bookId)
                val baseRate = database.currencyDao().getById((book?.currencyId ?: 0).toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0

                for (row in plan.toUpdate) {
                    val rowRate = if (row.accountId == targetAccountId) {
                        targetRate
                    } else {
                        val rowAcc = database.accountDao().getById(row.accountId)
                        rowAcc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }
                            ?.takeIf { it > 0.0 } ?: targetRate
                    }
                    val accAmt = Money.convert(row.amountCents, baseRate, rowRate)
                    database.detailDao().updateDetail(row.copy(accountAmountCents = accAmt, accountAmount2Cents = accAmt))
                }
                for (row in plan.toInsert) {
                    val rowRate = if (row.accountId == targetAccountId) {
                        targetRate
                    } else {
                        val rowAcc = database.accountDao().getById(row.accountId)
                        rowAcc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate }
                            ?.takeIf { it > 0.0 } ?: targetRate
                    }
                    val accAmt = Money.convert(row.amountCents, baseRate, rowRate)
                    database.detailDao().insertDetail(row.copy(accountAmountCents = accAmt, accountAmount2Cents = accAmt))
                }
                if (plan.toHardDeleteIds.isNotEmpty()) {
                    database.detailDao().hardDeleteByIds(plan.toHardDeleteIds)
                }
                confirmedAny = true
            }
            if (!confirmedAny) return@withTransaction false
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
    ): MoveDetailsResult = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext MoveDetailsResult(0, 0)
        database.withTransaction {
            val targetBook = database.bookDao().getById(targetBookId)
                ?: return@withTransaction MoveDetailsResult(0, ids.size)
            val selectedRows = database.detailDao().getByIds(ids.toList())
                .filter { it.isDeleted == 0 }
            if (selectedRows.isEmpty()) return@withTransaction MoveDetailsResult(0, 0)

            val allAccountsById = database.accountDao().getAllAccounts().associateBy { it.id }
            val currenciesById = database.currencyDao().getAll().associateBy { it.id }
            val targetRate = currenciesById[targetBook.currencyId.toLong()]?.rate
                ?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0

            val targetBigs = database.categoryDao().getAllBig()
                .filter { it.bookId == targetBookId && it.isDeleted == 0 }
                .toMutableList()
            val targetSmalls = database.categoryDao().getAllSmall()
                .filter { it.bookId == targetBookId && it.isDeleted == 0 }
                .toMutableList()
            val targetTagsByName = database.tagDao().getActiveByBook(targetBookId)
                .associateBy { it.name }.toMutableMap()
            val targetShopsByName = database.shopDao().getActiveByBook(targetBookId)
                .associateBy { it.name }.toMutableMap()
            val targetMembersByName = database.memberDao().getActiveByBook(targetBookId)
                .associateBy { it.name }.toMutableMap()
            val targetTagGroups = database.tagDao().getActiveGroups(targetBookId).toMutableList()
            val targetShopGroups = database.shopDao().getActiveGroups(targetBookId).toMutableList()

            val allSourceTagsById = database.tagDao().getAll().associateBy { it.id }
            val allSourceShopsById = database.shopDao().getAll().associateBy { it.id }
            val allSourceMembersById = database.memberDao().getAll().associateBy { it.id }
            val allSourceTagGroupsById = database.tagDao().getAllGroups().associateBy { it.id }
            val allSourceShopGroupsById = database.shopDao().getAllGroups().associateBy { it.id }
            val allSourceBigsById = database.categoryDao().getAllBig().associateBy { it.id }
            val allSourceSmallsById = database.categoryDao().getAllSmall().associateBy { it.id }
            val allDetailsSnapshot = database.detailDao().getAllDetails()

            var nextTagGroupOrder = database.tagDao().maxGroupSortOrder(targetBookId) + 1L
            var nextTagOrder = database.tagDao().maxSortOrder(targetBookId) + 1L
            var nextShopGroupOrder = database.shopDao().maxGroupSortOrder(targetBookId) + 1L
            var nextShopOrder = database.shopDao().maxSortOrder(targetBookId) + 1L
            var nextMemberOrder = database.memberDao().maxSortOrder(targetBookId) + 1L

            val memberIdMap = LinkedHashMap<Long, Long>()
            for ((sourceId, source) in allSourceMembersById) {
                if (source.isDeleted != 0) continue
                val target = targetMembersByName[source.name] ?: continue
                memberIdMap[sourceId] = target.id
            }

            suspend fun ensureTargetTagByName(name: String, source: TagEntity?): TagEntity {
                targetTagsByName[name]?.let { return it }
                var destGroupId = 0L
                val srcGroup = source?.let { allSourceTagGroupsById[it.groupId] }?.takeIf { it.isDeleted == 0 }
                if (srcGroup != null) {
                    val existingGroup = targetTagGroups.firstOrNull { it.name == srcGroup.name }
                    destGroupId = if (existingGroup != null) {
                        existingGroup.id
                    } else {
                        val gid = database.tagDao().insertGroup(
                            TagGroupEntity(
                                bookId = targetBookId,
                                name = srcGroup.name,
                                sortOrder = nextTagGroupOrder++,
                            ),
                        )
                        targetTagGroups += TagGroupEntity(
                            id = gid,
                            bookId = targetBookId,
                            name = srcGroup.name,
                            sortOrder = nextTagGroupOrder - 1L,
                        )
                        gid
                    }
                }
                val order = nextTagOrder++
                val id = database.tagDao().insertTag(
                    TagEntity(
                        bookId = targetBookId,
                        groupId = destGroupId,
                        name = name,
                        color = source?.color ?: 0,
                        isMark = source?.isMark ?: 0,
                        markOrder = source?.markOrder ?: 0L,
                        sortOrder = order,
                        isDeleted = 0,
                    ),
                )
                val created = TagEntity(
                    id = id,
                    bookId = targetBookId,
                    groupId = destGroupId,
                    name = name,
                    color = source?.color ?: 0,
                    isMark = source?.isMark ?: 0,
                    markOrder = source?.markOrder ?: 0L,
                    sortOrder = order,
                )
                targetTagsByName[name] = created
                return created
            }

            suspend fun ensureTargetShopByName(name: String, source: ShopEntity?): ShopEntity {
                targetShopsByName[name]?.let { return it }
                var destGroupId = 0L
                val srcGroup = source?.let { allSourceShopGroupsById[it.groupId] }?.takeIf { it.isDeleted == 0 }
                if (srcGroup != null) {
                    val existingGroup = targetShopGroups.firstOrNull { it.name == srcGroup.name }
                    destGroupId = if (existingGroup != null) {
                        existingGroup.id
                    } else {
                        val gid = database.shopDao().insertGroup(
                            ShopGroupEntity(
                                bookId = targetBookId,
                                name = srcGroup.name,
                                sortOrder = nextShopGroupOrder++,
                            ),
                        )
                        targetShopGroups += ShopGroupEntity(
                            id = gid,
                            bookId = targetBookId,
                            name = srcGroup.name,
                            sortOrder = nextShopGroupOrder - 1L,
                        )
                        gid
                    }
                }
                val order = nextShopOrder++
                val id = database.shopDao().insertShop(
                    ShopEntity(
                        bookId = targetBookId,
                        groupId = destGroupId,
                        name = name,
                        icon = source?.icon,
                        sortOrder = order,
                        isDeleted = 0,
                    ),
                )
                val created = ShopEntity(
                    id = id,
                    bookId = targetBookId,
                    groupId = destGroupId,
                    name = name,
                    icon = source?.icon,
                    sortOrder = order,
                )
                targetShopsByName[name] = created
                return created
            }

            suspend fun ensureTargetMemberByName(name: String, source: MemberEntity?): MemberEntity? {
                if (name.isBlank()) return null
                targetMembersByName[name]?.let { return it }
                val order = nextMemberOrder++
                val id = database.memberDao().insertMember(
                    MemberEntity(
                        bookId = targetBookId,
                        name = name,
                        icon = source?.icon,
                        isDefault = 0,
                        sortOrder = order,
                        isDeleted = 0,
                    ),
                )
                val created = MemberEntity(
                    id = id,
                    bookId = targetBookId,
                    name = name,
                    icon = source?.icon,
                    isDefault = 0,
                    sortOrder = order,
                )
                targetMembersByName[name] = created
                return created
            }

            var nextBigOrder = database.categoryDao().maxBigSortOrder(targetBookId) + 1L
            var nextSmallOrder = database.categoryDao().maxSmallSortOrder(targetBookId) + 1L

            suspend fun resolveTargetCategory(
                detailType: Int,
                bigName: String,
                smallName: String,
                sourceBig: CategoryBigEntity?,
                sourceSmall: CategorySmallEntity?,
            ): Pair<CategoryBigEntity, CategorySmallEntity> {
                targetSmalls.firstOrNull { it.detailType == detailType && it.name == smallName }?.let { s ->
                    val b = targetBigs.firstOrNull { it.id == s.bigTypeId }
                        ?: CategoryBigEntity(
                            id = s.bigTypeId,
                            bookId = targetBookId,
                            name = bigName,
                            detailType = detailType,
                        )
                    return b to s
                }
                val resolvedBigName = bigName.trim().ifEmpty { "其他" }
                var big = targetBigs.firstOrNull { it.detailType == detailType && it.name == resolvedBigName }
                if (big == null) {
                    val order = nextBigOrder++
                    val id = database.categoryDao().insertBig(
                        CategoryBigEntity(
                            bookId = targetBookId,
                            name = resolvedBigName,
                            icon = sourceBig?.icon,
                            tint = sourceBig?.tint ?: 0,
                            detailType = detailType,
                            sortOrder = order,
                            isSystem = if (detailType == 4) 1 else 0,
                            isDeleted = 0,
                        ),
                    )
                    big = CategoryBigEntity(
                        id = id,
                        bookId = targetBookId,
                        name = resolvedBigName,
                        icon = sourceBig?.icon,
                        tint = sourceBig?.tint ?: 0,
                        detailType = detailType,
                        sortOrder = order,
                        isSystem = if (detailType == 4) 1 else 0,
                    )
                    targetBigs += big
                }
                val smallOrder = nextSmallOrder++
                val tint = sourceSmall?.tint ?: big.tint
                val smallId = database.categoryDao().insertSmall(
                    CategorySmallEntity(
                        bookId = targetBookId,
                        bigTypeId = big.id,
                        name = smallName,
                        icon = sourceSmall?.icon,
                        tint = tint,
                        detailType = detailType,
                        sortOrder = smallOrder,
                        isSystem = if (detailType == 4) 1 else (sourceSmall?.isSystem ?: 0),
                        isDeleted = 0,
                    ),
                )
                val small = CategorySmallEntity(
                    id = smallId,
                    bookId = targetBookId,
                    bigTypeId = big.id,
                    name = smallName,
                    icon = sourceSmall?.icon,
                    tint = tint,
                    detailType = detailType,
                    sortOrder = smallOrder,
                    isSystem = if (detailType == 4) 1 else (sourceSmall?.isSystem ?: 0),
                )
                targetSmalls += small
                return big to small
            }

            suspend fun mapRowToTargetBook(
                row: DetailEntity,
                forceRefundSystem: Boolean = false,
            ): DetailEntity {
                if (row.bookId == targetBookId) return row
                val sourceBook = database.bookDao().getById(row.bookId)
                val oldBaseId = row.baseCurrencyId
                val oldBaseRate = currenciesById[oldBaseId.toLong()]?.rate
                    ?.takeIf { it.isFinite() && it > 0.0 }
                    ?: currenciesById[(sourceBook?.currencyId ?: 0).toLong()]?.rate
                        ?.takeIf { it.isFinite() && it > 0.0 }
                    ?: 1.0
                val sameBase = oldBaseId == targetBook.currencyId
                fun conv(cents: Long): Long =
                    if (sameBase || cents == 0L) cents else Money.convert(cents, oldBaseRate, targetRate)

                val sourceSmall = allSourceSmallsById[row.smallTypeId]
                val sourceBig = allSourceBigsById[row.bigTypeId]
                    ?: sourceSmall?.let { allSourceBigsById[it.bigTypeId] }
                val categoryDetailType = if (forceRefundSystem) 4 else row.detailType
                val categoryBigName = if (forceRefundSystem) "系统" else (row.bigTypeName ?: sourceBig?.name ?: "")
                val categorySmallName = if (forceRefundSystem) "退款" else (row.smallTypeName ?: sourceSmall?.name ?: "")
                val resolvedCategory = if (categorySmallName.isNotBlank()) {
                    resolveTargetCategory(
                        detailType = categoryDetailType,
                        bigName = categoryBigName,
                        smallName = categorySmallName,
                        sourceBig = sourceBig,
                        sourceSmall = sourceSmall,
                    )
                } else {
                    null
                }

                val mappedTagIds = LinkedHashSet<Long>()
                val sourceTagIds = TagCodec.detailTagIds(row)
                if (sourceTagIds.isNotEmpty()) {
                    for (tid in sourceTagIds) {
                        val sourceTag = allSourceTagsById[tid]?.takeIf { it.isDeleted == 0 } ?: continue
                        val name = sourceTag.name.takeIf { it.isNotBlank() } ?: continue
                        mappedTagIds += ensureTargetTagByName(name, sourceTag).id
                    }
                } else if (!row.tagName.isNullOrBlank()) {
                    for (name in TagCodec.splitTagNames(row.tagName)) {
                        mappedTagIds += ensureTargetTagByName(name, null).id
                    }
                }
                val mappedTagIdList = mappedTagIds.toList()
                val targetTagsById = targetTagsByName.values.associateBy { it.id }
                val mappedTagName = mappedTagIdList
                    .mapNotNull { targetTagsById[it]?.name }
                    .joinToString(",")
                    .ifEmpty { null }

                val sourceShopName = row.shopName?.takeIf { it.isNotBlank() }
                    ?: allSourceShopsById[row.shopId]?.name?.takeIf { it.isNotBlank() }
                val targetShop = sourceShopName?.let { name ->
                    val sourceShop = allSourceShopsById[row.shopId]?.takeIf { it.isDeleted == 0 }
                        ?: allSourceShopsById.values.firstOrNull { it.name == name && it.isDeleted == 0 }
                    ensureTargetShopByName(name, sourceShop)
                }
                val mappedShopId = targetShop?.id ?: 0L
                val mappedShopName = targetShop?.name ?: sourceShopName

                val sourceMemberEntries = MemberSplitCodec.parseEntries(row.memberAmount)
                for (entry in sourceMemberEntries) {
                    if (entry.memberId in memberIdMap) continue
                    val sourceMember = allSourceMembersById[entry.memberId]?.takeIf { it.isDeleted == 0 } ?: continue
                    val targetMember = ensureTargetMemberByName(sourceMember.name, sourceMember) ?: continue
                    memberIdMap[entry.memberId] = targetMember.id
                }
                val mappedMemberAmount = MemberSplitCodec.remap(row.memberAmount, memberIdMap) { cents ->
                    cents
                }

                return row.copy(
                    bookId = targetBookId,
                    amountCents = conv(row.amountCents),
                    baseCurrencyId = targetBook.currencyId,
                    baseCurrencyAmountCents = conv(row.baseCurrencyAmountCents),
                    bigTypeId = resolvedCategory?.first?.id ?: row.bigTypeId,
                    bigTypeName = resolvedCategory?.first?.name ?: row.bigTypeName,
                    smallTypeId = resolvedCategory?.second?.id ?: row.smallTypeId,
                    smallTypeName = resolvedCategory?.second?.name ?: row.smallTypeName,
                    tagId = mappedTagIdList.firstOrNull() ?: 0L,
                    tagIds = TagCodec.encodeTagIds(mappedTagIdList),
                    tagName = mappedTagName,
                    shopId = mappedShopId,
                    shopName = mappedShopName,
                    refundAmountCents = conv(row.refundAmountCents),
                    bxAmountCents = conv(row.bxAmountCents),
                    preferentialAmountCents = conv(row.preferentialAmountCents),
                    memberAmount = mappedMemberAmount,
                    lastUpdateTimeMs = nowMs,
                )
            }

            fun accountAllowed(row: DetailEntity): Boolean {
                val acc1 = allAccountsById[row.accountId] ?: return row.accountId <= 0L
                if (!AccountLinkRules.isApplicableToBook(acc1, targetBookId)) return false
                if (row.account2Id > 0L) {
                    val acc2 = allAccountsById[row.account2Id] ?: return true
                    if (!AccountLinkRules.isApplicableToBook(acc2, targetBookId)) return false
                }
                return true
            }

            val movedIds = LinkedHashSet<Long>()
            val processedSelectedIds = LinkedHashSet<Long>()
            var movedCount = 0
            var failedCount = 0

            for (selected in selectedRows) {
                if (selected.id in processedSelectedIds || selected.id in movedIds) {
                    processedSelectedIds += selected.id
                    continue
                }
                if (selected.bookId == targetBookId) {
                    processedSelectedIds += selected.id
                    movedIds += selected.id
                    continue
                }
                val groupRows = LinkedHashSet<DetailEntity>()
                groupRows += selected
                if (selected.linkId > 0L) {
                    allDetailsSnapshot.filter { row ->
                        row.isDeleted == 0 &&
                            row.linkId == selected.linkId &&
                            row.id != selected.id &&
                            (kotlin.math.abs(row.currencyRate - RATE_TRANSFER_FEE) < 0.001 ||
                                kotlin.math.abs(row.currencyRate - RATE_LOAN_INTEREST) < 0.001)
                    }.forEach { groupRows += it }
                }
                if (selected.detailType == 0 || selected.detailType == 1) {
                    database.detailDao().getActiveRefundChildren(selected.id).forEach { groupRows += it }
                    database.detailDao().getActiveRefundDiffChildren(selected.id).forEach { groupRows += it }
                }
                val allAllowed = groupRows.all { accountAllowed(it) }
                if (!allAllowed) {
                    failedCount++
                    processedSelectedIds += selected.id
                    continue
                }
                for (row in groupRows) {
                    if (row.id in movedIds) continue
                    if (row.bookId == targetBookId) {
                        movedIds += row.id
                        continue
                    }
                    val isRefundChild = row.detailType == 4 && row.source == 5
                    val mapped = mapRowToTargetBook(row, forceRefundSystem = isRefundChild)
                    database.detailDao().updateDetail(mapped)
                    database.categoryVectorDao().deleteByDetailId(row.id)
                    movedIds += row.id
                }
                processedSelectedIds += selected.id
                movedCount++
            }

            // Preserve linked groups only inside a single book after migration.
            val movedRows = if (movedIds.isEmpty()) emptyList() else {
                database.detailDao().getByIds(movedIds.toList())
            }
            val affectedLinkIds = movedRows.map { it.linkId }.filter { it > 0L }.distinct()
            if (affectedLinkIds.isNotEmpty()) {
                val linkNames = database.detailDao().getAllLinks().associate { it.id to it.name }
                for (oldLinkId in affectedLinkIds) {
                    val active = database.detailDao().getActiveByLinkId(oldLinkId)
                    val groups = active.groupBy { it.bookId }
                    if (groups.size <= 1) {
                        if (active.size < 2) {
                            if (active.isNotEmpty()) {
                                database.detailDao().clearLinkIdForIds(active.map { it.id }, nowMs)
                            }
                            database.detailDao().deleteLinkById(oldLinkId)
                        }
                        continue
                    }
                    val ordered = groups.entries.sortedWith(
                        compareByDescending<Map.Entry<Long, List<DetailEntity>>> { it.value.size }
                            .thenBy { it.key },
                    )
                    val linkName = linkNames[oldLinkId]
                    val keepIds = ordered.first().value.mapTo(HashSet()) { it.id }
                    for ((_, rows) in ordered.drop(1)) {
                        if (rows.size >= 2) {
                            val newLinkId = database.detailDao().insertLink(DetailLinkEntity(name = linkName))
                            rows.forEach { row ->
                                database.detailDao().updateDetail(row.copy(linkId = newLinkId, lastUpdateTimeMs = nowMs))
                            }
                        } else {
                            rows.forEach { row ->
                                database.detailDao().updateDetail(row.copy(linkId = 0L, lastUpdateTimeMs = nowMs))
                            }
                        }
                    }
                    // Re-check kept group; if it ended up with fewer than 2 active rows, unlink it.
                    val keptActive = database.detailDao().getActiveByLinkId(oldLinkId)
                    if (keptActive.size < 2) {
                        if (keptActive.isNotEmpty()) {
                            database.detailDao().clearLinkIdForIds(keptActive.map { it.id }, nowMs)
                        }
                        database.detailDao().deleteLinkById(oldLinkId)
                    } else if (keepIds.isEmpty()) {
                        database.detailDao().deleteLinkById(oldLinkId)
                    }
                }
            }

            MoveDetailsResult(moved = movedCount, failed = failedCount)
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
            val targetAccount = accountId?.takeIf { it > 0L }?.let { id ->
                database.accountDao().getById(id)?.takeIf { it.isDeleted == 0 }
            }
            if (accountId != null && accountId > 0L && targetAccount == null) {
                return@withTransaction 0
            }
            val currencyRates = if (targetAccount != null) {
                database.currencyDao().getAll().associate { it.id.toInt() to it.rate }
            } else {
                emptyMap()
            }
            val resolvedTagName = tagId?.takeIf { it > 0L }?.let { database.tagDao().getById(it)?.name }
            val resolvedShopName = shopId?.takeIf { it > 0L }?.let { database.shopDao().getById(it)?.name }
            var updatedCount = 0
            rows.forEach { row ->
                var next = row.copy(lastUpdateTimeMs = nowMs)
                if (targetAccount != null) {
                    if (!AccountLinkRules.isApplicableToBook(targetAccount, row.bookId)) return@forEach
                    if (row.detailType in 2..3 && row.account2Id == targetAccount.id) return@forEach
                    val newAccAmt = AccountCurrencyRules.convertAccountAmountToCurrency(
                        detail = row,
                        newCurrencyId = targetAccount.currencyId,
                        currencyRates = currencyRates,
                    )
                    next = next.copy(
                        accountId = targetAccount.id,
                        accountAmountCents = newAccAmt,
                        accountAmount2Cents = if (row.detailType !in 2..3) newAccAmt else row.accountAmount2Cents,
                    )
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
                updatedCount++
            }
            updatedCount
        }
    }

    suspend fun mergeDetails(
        ids: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (ids.size < 2) return@withContext false
        database.withTransaction {
            // Xiaoxing keeps the most recent detail as the merged base.
            val rows = database.detailDao().getByIds(ids.toList())
                .filter { it.isDeleted == 0 }
                .sortedWith(compareByDescending<DetailEntity> { it.timeMs }.thenByDescending { it.id })
            if (rows.size < 2) return@withTransaction false
            val first = rows.first()
            fun isBorrowRepay(d: DetailEntity): Boolean =
                d.smallTypeName == "借入" || d.smallTypeName == "收款"
            val compatible = rows.all {
                it.bookId == first.bookId &&
                    it.detailType == first.detailType &&
                    it.currencyId == first.currencyId &&
                    it.accountId == first.accountId &&
                    it.account2Id == first.account2Id &&
                    it.isNotInclude == first.isNotInclude &&
                    it.isPre == first.isPre &&
                    it.bx == first.bx &&
                    it.isReimbursement == first.isReimbursement &&
                    kotlin.math.abs(it.currencyRate - first.currencyRate) < 0.001 &&
                    (first.detailType != 3 || isBorrowRepay(it) == isBorrowRepay(first))
            }
            if (!compatible) return@withTransaction false
            val remarks = rows.mapNotNull { it.remark?.takeIf(String::isNotBlank) }.distinct()
            val images = rows
                .flatMap { row -> row.img.orEmpty().split(",").map { it.trim() } }
                .filter { it.isNotEmpty() }
                .distinct()
            val mergedIds = rows.drop(1).map { it.id }
            if (mergedIds.isNotEmpty()) {
                // Keep existing refund child rows under the merged parent so refunds are not lost.
                database.detailDao().reassignRefundChildren(mergedIds, first.id)
                database.detailDao().reassignRefundDiffChildren(mergedIds, first.id)
            }
            val mergedMemberTotals = LinkedHashMap<Long, BigDecimal>()
            rows.forEach { row ->
                MemberSplitCodec.parseEntries(row.memberAmount).forEach { entry ->
                    mergedMemberTotals[entry.memberId] = (mergedMemberTotals[entry.memberId] ?: BigDecimal.ZERO) + entry.amountYuan
                }
            }
            val mergedMemberAmount = if (mergedMemberTotals.isNotEmpty()) {
                MemberSplitCodec.encodeEntries(
                    mergedMemberTotals.entries.map { (mid, amt) -> MemberSplitCodec.Entry(mid, amt) },
                )
            } else {
                first.memberAmount
            }
            database.detailDao().updateDetail(
                first.copy(
                    amountCents = rows.sumOf { it.amountCents },
                    currencyAmountCents = rows.sumOf { it.currencyAmountCents },
                    baseCurrencyAmountCents = rows.sumOf { it.baseCurrencyAmountCents },
                    accountAmountCents = rows.sumOf { it.accountAmountCents },
                    accountAmount2Cents = rows.sumOf { it.accountAmount2Cents },
                    refundAmountCents = rows.sumOf { it.refundAmountCents },
                    refundCurrencyAmountCents = rows.sumOf { it.refundCurrencyAmountCents },
                    preferentialAmountCents = rows.sumOf { it.preferentialAmountCents },
                    bxAmountCents = rows.sumOf { it.bxAmountCents },
                    bxCurrencyAmountCents = rows.sumOf { it.bxCurrencyAmountCents },
                    memberAmount = mergedMemberAmount,
                    img = images.joinToString(",").takeIf { it.isNotBlank() } ?: first.img,
                    remark = remarks.joinToString(" / ").takeIf { it.isNotBlank() } ?: first.remark,
                    lastUpdateTimeMs = nowMs,
                ),
            )
            if (mergedIds.isNotEmpty()) {
                if (first.isPre != 0) {
                    database.detailDao().hardDeleteByIds(mergedIds)
                } else {
                    database.detailDao().softDeleteByIds(mergedIds, nowMs)
                }
            }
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
        database.withTransaction {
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

    suspend fun duplicateDetail(
        detailId: Long,
        keepTime: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val src = database.detailDao().getById(detailId) ?: return@withContext 0L
        if (src.isDeleted != 0 || src.detailType == 4) return@withContext 0L
        // Generated companion/refund-diff rows cannot be duplicated standalone as orphans.
        if (isCompanionRate(src.currencyRate) || (src.source == 5 && src.cycleId > 0L)) {
            return@withContext 0L
        }
        database.detailDao().insertDetail(
            src.copy(
                id = 0L,
                timeMs = if (keepTime) src.timeMs else nowMs,
                linkId = 0L,
                cycleId = 0L,
                installment = 0,
                bxAmountCents = 0L,
                bxCurrencyAmountCents = 0L,
                refundAmountCents = 0L,
                refundCurrencyAmountCents = 0L,
                refundAccountId = 0L,
                lastUpdateTimeMs = nowMs,
                createdAtMs = nowMs,
            ),
        )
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
                        cycleId = 0L,
                        installment = 0,
                        bxAmountCents = 0L,
                        bxCurrencyAmountCents = 0L,
                        refundAmountCents = 0L,
                        refundCurrencyAmountCents = 0L,
                        refundAccountId = 0L,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
            }
            group.size
        }
    }

    /**
     * Splits an existing expense/income detail into 2+ parts, matching Xiaoxing `DetailSplitViewModel`:
     * - each part is validated independently;
     * - the sum of part amounts must equal the original net amount (amount minus refund);
     * - refunds and refund children are cleared, preferential stays on part 1 only;
     * - new parts share the original link group or a new `"交易拆分"` link;
     * - the original row and its refund children are removed (soft-deleted, or hard-deleted if pre-recorded).
     */
    suspend fun splitDetail(
        detailId: Long,
        parts: List<Pair<Long, String>>, // (amountCents in detail currency, remark)
        nowMs: Long = System.currentTimeMillis(),
    ): SplitDetailResult = withContext(Dispatchers.IO) {
        if (parts.size < 2) return@withContext SplitDetailResult.Failed("detail.split.error_min_parts")
        if (parts.any { it.first <= 0L || it.first > DetailValidator.MAX_AMOUNT_CENTS }) {
            return@withContext SplitDetailResult.Failed("detail.error.invalid_amount")
        }
        database.withTransaction {
            val orig = database.detailDao().getById(detailId)?.takeIf { it.isDeleted == 0 }
                ?: return@withTransaction SplitDetailResult.Failed("detail.error.detail_not_found")
            if (orig.detailType != 0 && orig.detailType != 1) {
                return@withTransaction SplitDetailResult.Failed("detail.error.category_mismatch")
            }
            val book = database.bookDao().getById(orig.bookId)
                ?: return@withTransaction SplitDetailResult.Failed("detail.error.missing_book")
            val baseCurrencyId = book.currencyId
            val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate
                ?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val inputRate = database.currencyDao().getById(orig.currencyId.toLong())?.rate
                ?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val acc1 = database.accountDao().getById(orig.accountId)
            val acc1Rate = acc1?.let {
                database.currencyDao().getById(it.currencyId.toLong())?.rate
                    ?.takeIf { r -> r.isFinite() && r > 0.0 }
            } ?: 1.0
            val acc2Rate = if (orig.detailType == 2 || orig.detailType == 3) {
                database.accountDao().getById(orig.account2Id)?.let {
                    database.currencyDao().getById(it.currencyId.toLong())?.rate
                        ?.takeIf { r -> r.isFinite() && r > 0.0 }
                } ?: 1.0
            } else {
                acc1Rate
            }

            val inputTotal = orig.currencyAmountCents.takeIf { it != 0L } ?: orig.amountCents
            val refundInput = orig.refundCurrencyAmountCents.takeIf { it != 0L } ?: orig.refundAmountCents
            val netInput = (inputTotal - refundInput).coerceAtLeast(0L)
            if (netInput <= 0L) return@withTransaction SplitDetailResult.Failed("detail.error.invalid_amount")
            if (parts.sumOf { it.first } != netInput) {
                return@withTransaction SplitDetailResult.Failed("detail.split.error_sum_mismatch")
            }

            val activeAccounts = database.accountDao().getActiveAccounts()
            val activeAccountIds = activeAccounts.mapTo(HashSet()) { it.id }
            val validationCurrencies = database.currencyDao().getAll()
            val validationCurrencyRates = validationCurrencies.associate { it.id.toInt() to it.rate }
            val small = database.categoryDao().getSmallById(orig.smallTypeId)
            val shopBookId = if (orig.shopId > 0L) database.shopDao().getById(orig.shopId)?.bookId else null
            for ((index, part) in parts.withIndex()) {
                val form = DetailForm(
                    bookId = orig.bookId,
                    detailType = orig.detailType,
                    source = orig.source,
                    amountCents = part.first,
                    currencyId = orig.currencyId,
                    timeMs = orig.timeMs,
                    bigTypeId = orig.bigTypeId,
                    smallTypeId = orig.smallTypeId,
                    smallTypeDetailType = small?.detailType,
                    smallTypeName = small?.name,
                    accountId = orig.accountId,
                    account2Id = orig.account2Id,
                    isPre = orig.isPre != 0,
                    bx = orig.bx,
                    isReimbursement = orig.isReimbursement != 0,
                    isNotInclude = orig.isNotInclude != 0,
                    activeAccountIds = activeAccountIds,
                    accountBooks = activeAccounts.associate { it.id to it.books },
                    accountTypes = activeAccounts.associate { it.id to it.type },
                    currencyRates = validationCurrencyRates,
                    shopBookId = shopBookId,
                )
                val error = DetailValidator.validate(form)
                if (error != null) {
                    return@withTransaction SplitDetailResult.Failed(error.messageKey, partIndex = index + 1)
                }
            }

            val linkId = if (orig.linkId > 0L && database.detailDao().getLinkById(orig.linkId) != null) {
                orig.linkId
            } else {
                database.detailDao().insertLink(DetailLinkEntity(name = "交易拆分"))
            }

            fun allocate(total: Long): List<Long> {
                if (total <= 0L) return List(parts.size) { 0L }
                var allocated = 0L
                return parts.mapIndexed { index, (partAmt, _) ->
                    if (index == parts.lastIndex) {
                        (total - allocated).coerceAtLeast(0L)
                    } else {
                        val share = Math.round(total.toDouble() * partAmt.toDouble() / netInput.toDouble())
                        allocated += share
                        share.coerceAtLeast(0L)
                    }
                }
            }

            val bxBookParts = allocate(orig.bxAmountCents)
            val bxCurrencyParts = allocate(orig.bxCurrencyAmountCents)
            val memberEntries = MemberSplitCodec.parseEntries(orig.memberAmount)

            database.categoryVectorDao().deleteByDetailId(orig.id)
            if (orig.isPre != 0) {
                database.detailDao().deleteActiveRefundChildren(orig.id)
                database.detailDao().deleteRefundDiffChildren(orig.id)
                database.detailDao().hardDeleteById(orig.id)
            } else {
                database.detailDao().softDeleteByIds(listOf(orig.id), nowMs)
                database.detailDao().softDeleteRefundChildrenForParents(listOf(orig.id), nowMs)
                database.detailDao().softDeleteRefundDiffChildrenForParents(listOf(orig.id), nowMs)
            }
            if (orig.linkId > 0L && orig.linkId != linkId) {
                database.detailDao().deleteLinkIfUnused(orig.linkId)
            }

            val newIds = ArrayList<Long>(parts.size)
            parts.forEachIndexed { index, (partAmt, remark) ->
                val bookAmt = Money.convert(partAmt, inputRate, baseRate)
                val accAmt = Money.convert(partAmt, inputRate, acc1Rate)
                val acc2Amt = if (orig.detailType == 2 || orig.detailType == 3) {
                    Money.convert(partAmt, inputRate, acc2Rate)
                } else {
                    accAmt
                }
                val partMemberAmount = when {
                    memberEntries.isEmpty() -> null
                    memberEntries.size == 1 -> {
                        val newMemberId = memberEntries.first().memberId
                        MemberSplitCodec.encodeSingle(newMemberId, partAmt)
                    }
                    else -> {
                        val denom = inputTotal.takeIf { it > 0L } ?: 1L
                        val ratio = BigDecimal.valueOf(partAmt.toDouble() / denom.toDouble())
                        MemberSplitCodec.encodeEntries(
                            memberEntries.map { entry ->
                                entry.copy(
                                    amountYuan = entry.amountYuan.multiply(ratio),
                                )
                            },
                        )
                    }
                }
                val newId = database.detailDao().insertDetail(
                    orig.copy(
                        id = 0L,
                        amountCents = bookAmt,
                        baseCurrencyId = baseCurrencyId,
                        currencyAmountCents = partAmt,
                        accountAmountCents = accAmt,
                        accountAmount2Cents = acc2Amt,
                        baseCurrencyAmountCents = bookAmt,
                        refundAmountCents = 0L,
                        refundCurrencyAmountCents = 0L,
                        refundAccountId = 0L,
                        preferentialAmountCents = if (index == 0) orig.preferentialAmountCents else 0L,
                        bxAmountCents = bxBookParts[index],
                        bxCurrencyAmountCents = bxCurrencyParts[index],
                        memberAmount = partMemberAmount,
                        remark = remark.trim().ifEmpty { null },
                        linkId = linkId,
                        lastUpdateTimeMs = nowMs,
                        createdAtMs = nowMs,
                    ),
                )
                newIds += newId
            }
            if (orig.smallTypeId > 0L) database.categoryDao().incrementUseCount(orig.smallTypeId)
            SplitDetailResult.Success(newIds)
        }
    }

    private fun encodeMultiMemberSplits(splits: List<Pair<Long, Long>>): String {
        val items = splits.joinToString(prefix = "[", postfix = "]") { (mId, amt) ->
            val yuan = "%.2f".format(Locale.US, kotlin.math.abs(amt) / 100.0)
            """{"memberId":$mId,"amount":$yuan}"""
        }
        return """{"data":$items}"""
    }

    companion object {
        /** Xiaoxing magic currencyRate values for linked companion rows. */
        const val RATE_TRANSFER_FEE = -1.0
        const val RATE_LOAN_INTEREST = -2.0
        const val RATE_REIMBURSE_DIFF = -3.0
        const val RATE_REFUND_DIFF = -4.0
    }
}
