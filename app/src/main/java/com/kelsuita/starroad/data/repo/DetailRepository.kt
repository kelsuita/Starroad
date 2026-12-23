package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.DetailValidationError
import com.kelsuita.starroad.domain.DetailValidator
import com.kelsuita.starroad.domain.Money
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
            val tag = if (form.tagId > 0L) database.tagDao().getById(form.tagId) else null
            val shop = if (form.shopId > 0L) database.shopDao().getById(form.shopId) else null

            val bookAmount = Money.convert(form.amountCents, inputRate, baseRate)
            val refundCurrencyTotal = form.refunds.sumOf { it.amountCents }
            val refundBookTotal = Money.convert(refundCurrencyTotal, inputRate, baseRate)

            // Multi-account split creates linked sibling rows under one DetailLinkEntity
            if (form.editId == null && form.multiAccounts.size >= 2) {
                val linkId = database.detailDao().insertLink(DetailLinkEntity(name = small?.name ?: "组合支付"))
                var firstId = 0L
                for (alloc in form.multiAccounts) {
                    val acc = database.accountDao().getById(alloc.accountId)
                    val accRate = acc?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                    val partBook = Money.convert(alloc.amountCents, inputRate, baseRate)
                    val partAcc = Money.convert(alloc.amountCents, inputRate, accRate)
                    val rowId = database.detailDao().insertDetail(
                        DetailEntity(
                            bookId = form.bookId,
                            timeMs = form.timeMs,
                            detailType = form.detailType,
                            source = 0,
                            amountCents = partBook,
                            baseCurrencyId = baseCurrencyId,
                            currencyId = form.currencyId,
                            currencyAmountCents = alloc.amountCents,
                            accountAmountCents = partAcc,
                            accountAmount2Cents = partAcc,
                            baseCurrencyAmountCents = partBook,
                            bigTypeId = form.bigTypeId,
                            bigTypeName = big?.name,
                            smallTypeId = form.smallTypeId,
                            smallTypeName = small?.name,
                            tagId = form.tagId,
                            tagName = tag?.name,
                            shopId = form.shopId,
                            shopName = shop?.name,
                            accountId = alloc.accountId,
                            account2Id = form.account2Id,
                            remark = form.remark.trim().ifEmpty { null },
                            preferentialAmountCents = 0L,
                            isPre = if (form.isPre) 1 else 0,
                            isNotInclude = if (form.isNotInclude) 1 else 0,
                            borrowDateMs = form.borrowDateMs,
                            linkId = linkId,
                            lastUpdateTimeMs = nowMs,
                            createdAtMs = nowMs,
                        ),
                    )
                    if (firstId == 0L) firstId = rowId
                    database.accountDao().updateRecentUse(alloc.accountId, nowMs)
                }
                if (form.smallTypeId > 0L) database.categoryDao().incrementUseCount(form.smallTypeId)
                return@withTransaction firstId
            }

            val existing = form.editId?.let { database.detailDao().getById(it) }
            val acc1 = database.accountDao().getById(form.accountId)
            val acc1Rate = acc1?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
            val acc1Amount = Money.convert(form.amountCents, inputRate, acc1Rate)

            val acc2Amount = if (form.detailType == 2 || form.detailType == 3) {
                val acc2 = database.accountDao().getById(form.account2Id)
                val acc2Rate = acc2?.let { database.currencyDao().getById(it.currencyId.toLong())?.rate } ?: 1.0
                Money.convert(form.amountCents, inputRate, acc2Rate)
            } else {
                acc1Amount
            }

            val entity = DetailEntity(
                id = existing?.id ?: 0L,
                bookId = existing?.bookId ?: form.bookId,
                timeMs = form.timeMs,
                detailType = form.detailType,
                source = existing?.source ?: 0,
                amountCents = bookAmount,
                baseCurrencyId = baseCurrencyId,
                currencyId = form.currencyId,
                currencyAmountCents = form.amountCents,
                accountAmountCents = acc1Amount,
                accountAmount2Cents = acc2Amount,
                baseCurrencyAmountCents = bookAmount,
                currencyRate = existing?.currencyRate ?: 0.0,
                isReimbursement = existing?.isReimbursement ?: 0,
                bx = existing?.bx ?: 0,
                remark = form.remark.trim().ifEmpty { null },
                isDeleted = 0,
                bigTypeId = form.bigTypeId,
                bigTypeName = big?.name ?: existing?.bigTypeName,
                smallTypeId = form.smallTypeId,
                smallTypeName = small?.name ?: existing?.smallTypeName,
                tagId = form.tagId,
                tagName = tag?.name,
                shopId = form.shopId,
                shopName = shop?.name,
                accountId = form.accountId,
                account2Id = if (form.detailType == 2 || form.detailType == 3) form.account2Id else 0L,
                cycleId = existing?.cycleId ?: 0L,
                installment = existing?.installment ?: 0,
                refundAmountCents = refundBookTotal,
                refundCurrencyAmountCents = refundCurrencyTotal,
                refundAccountId = existing?.refundAccountId ?: 0L,
                img = existing?.img,
                isPre = if (form.isPre) 1 else 0,
                isNotInclude = if (form.isNotInclude) 1 else 0,
                preferentialAmountCents = form.preferentialCents,
                bxAmountCents = existing?.bxAmountCents ?: 0L,
                bxCurrencyAmountCents = existing?.bxCurrencyAmountCents ?: 0L,
                borrowDateMs = form.borrowDateMs,
                lastUpdateTimeMs = nowMs,
                memberAmount = existing?.memberAmount,
                linkId = existing?.linkId ?: 0L,
                locationId = existing?.locationId ?: 0L,
                createdAtMs = existing?.createdAtMs ?: nowMs,
            )

            val savedId = if (existing != null) {
                database.detailDao().updateDetail(entity)
                existing.id
            } else {
                database.detailDao().insertDetail(entity)
            }

            // Rebuild active refund children atomically (expense parent -> positive child, income -> negative)
            if (form.detailType == 0 || form.detailType == 1) {
                database.detailDao().deleteActiveRefundChildren(savedId)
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
                        val signedAcc = sign * Money.convert(r.amountCents, rRate, rAccRate)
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
                database.detailDao().softDeleteByIds(list, nowMs)
                database.detailDao().softDeleteRefundChildrenForParents(list, nowMs)
            }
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
}
