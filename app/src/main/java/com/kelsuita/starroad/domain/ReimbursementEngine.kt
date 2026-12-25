package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.DetailEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReimbursementPlan(
    val updatedExpenses: List<DetailEntity>,
    val receiptAmountCents: Long,
    val diffDetailType: Int?, // 0 = expense diff (under-reimbursed), 1 = income diff (over-reimbursed)
    val diffAmountCents: Long,
    val receiptRemark: String,
    val diffRemark: String?,
)

/**
 * Pure reimbursement selection, net-asset bonus, and settlement planning engine.
 * Settlement invariant for full completion matches Xiaoxing `BxConfirmViewModel`:
 * - `receiptAmountCents = totalRemaining` (income, `bx = 2`)
 * - If `actual < totalRemaining`: creates expense diff (`detailType = 0`) of `totalRemaining - actual`
 *   so target account net delta is `+totalRemaining - (totalRemaining - actual) = +actual`.
 * - If `actual > totalRemaining`: creates income diff (`detailType = 1`) of `actual - totalRemaining`.
 */
object ReimbursementEngine {
    fun remainingCents(d: DetailEntity): Long =
        (d.amountCents - d.refundAmountCents - d.bxAmountCents).coerceAtLeast(0L)

    fun remainingCurrencyCents(d: DetailEntity): Long {
        val base = if (d.currencyAmountCents > 0L) d.currencyAmountCents else d.amountCents
        return (base - d.refundCurrencyAmountCents - d.bxCurrencyAmountCents).coerceAtLeast(0L)
    }

    /**
     * Net reimbursable amount for a completed reimbursement (`bx == 2`), matching Xiaoxing
     * `BxWaitViewModel.transformData`: `amount - refundAmount`. Note that Xiaoxing only updates
     * `bxAmount` during partial reimbursements (`bx == 1`) and leaves it unchanged on final
     * completion, so `bxAmount` must NOT be used as the completed total.
     */
    fun completedCents(d: DetailEntity): Long =
        (d.amountCents - d.refundAmountCents).coerceAtLeast(0L)

    fun completedCurrencyCents(d: DetailEntity): Long {
        val base = if (d.currencyAmountCents > 0L) d.currencyAmountCents else d.amountCents
        return (base - d.refundCurrencyAmountCents).coerceAtLeast(0L)
    }

    /**
     * Returns active settlement records (reimbursement receipts and diff entries) linked to [expense].
     */
    fun linkedSettlementDetails(expense: DetailEntity, allDetails: List<DetailEntity>): List<DetailEntity> =
        allDetails
            .filter { d ->
                d.isDeleted == 0 &&
                    d.id != expense.id &&
                    !(d.detailType == 0 && d.bx != 0) &&
                    ((expense.linkId > 0L && d.linkId == expense.linkId) ||
                        (d.cycleId == expense.id && d.detailType == 1 && d.bx == 2))
            }
            .sortedWith(compareBy<DetailEntity> { it.timeMs }.thenBy { it.id })

    fun pendingItems(details: List<DetailEntity>, bookId: Long? = null): List<DetailEntity> =
        details.filter {
            it.isDeleted == 0 &&
                it.isPre == 0 &&
                it.detailType == 0 &&
                it.bx == 1 &&
                (bookId == null || it.bookId == bookId)
        }

    fun completedItems(details: List<DetailEntity>, bookId: Long? = null): List<DetailEntity> =
        details.filter {
            it.isDeleted == 0 &&
                it.isPre == 0 &&
                it.detailType == 0 &&
                it.bx == 2 &&
                (bookId == null || it.bookId == bookId)
        }

    fun pendingNetAssetsBonusCents(
        details: List<DetailEntity>,
        accounts: List<AccountEntity>,
    ): Long {
        val netAccountIds = accounts
            .filter { it.isDeleted == 0 && it.isRecordNetAssets != 0 }
            .mapTo(HashSet()) { it.id }
        return pendingItems(details)
            .filter { it.accountId in netAccountIds }
            .sumOf { remainingCents(it) }
    }

    fun planSettlement(
        selected: List<DetailEntity>,
        actualAmountCents: Long,
        complete: Boolean,
        nowMs: Long,
    ): ReimbursementPlan? {
        if (selected.isEmpty() || actualAmountCents < 0L) return null
        val totalRemaining = selected.sumOf { remainingCents(it) }
        if (totalRemaining <= 0L) return null

        val summaryPrefix = buildSummaryPrefix(selected)
        val isPartial = !complete && selected.size == 1 && actualAmountCents in 1 until totalRemaining
        if (isPartial) {
            val d = selected.first()
            val curDelta = if (d.currencyAmountCents > 0L && d.amountCents > 0L) {
                val ratio = actualAmountCents.toDouble() / d.amountCents.toDouble()
                kotlin.math.round(d.currencyAmountCents * ratio).toLong()
            } else {
                actualAmountCents
            }
            val updated = d.copy(
                bx = 1,
                bxAmountCents = d.bxAmountCents + actualAmountCents,
                bxCurrencyAmountCents = d.bxCurrencyAmountCents + curDelta,
                lastUpdateTimeMs = nowMs,
            )
            return ReimbursementPlan(
                updatedExpenses = listOf(updated),
                receiptAmountCents = actualAmountCents,
                diffDetailType = null,
                diffAmountCents = 0L,
                receiptRemark = "${summaryPrefix}可报销${Money.format(totalRemaining)}，分批报销${Money.format(actualAmountCents)}",
                diffRemark = null,
            )
        }

        val updatedList = selected.map { d ->
            val fullBase = (d.amountCents - d.refundAmountCents).coerceAtLeast(0L)
            val fullCur = ((if (d.currencyAmountCents > 0L) d.currencyAmountCents else d.amountCents) - d.refundCurrencyAmountCents)
                .coerceAtLeast(0L)
            d.copy(
                bx = 2,
                bxAmountCents = fullBase,
                bxCurrencyAmountCents = fullCur,
                lastUpdateTimeMs = nowMs,
            )
        }

        val diff = actualAmountCents - totalRemaining
        val baseRemark = "${summaryPrefix}可报销${Money.format(totalRemaining)}，实际报销${Money.format(actualAmountCents)}"
        return when {
            diff == 0L -> ReimbursementPlan(
                updatedExpenses = updatedList,
                receiptAmountCents = totalRemaining,
                diffDetailType = null,
                diffAmountCents = 0L,
                receiptRemark = baseRemark,
                diffRemark = null,
            )
            diff > 0L -> ReimbursementPlan(
                updatedExpenses = updatedList,
                receiptAmountCents = totalRemaining,
                diffDetailType = 1,
                diffAmountCents = diff,
                receiptRemark = "${baseRemark}，存在差额收入${Money.format(diff)}",
                diffRemark = "${baseRemark}的报销差额",
            )
            else -> {
                val shortfall = -diff
                ReimbursementPlan(
                    updatedExpenses = updatedList,
                    receiptAmountCents = totalRemaining,
                    diffDetailType = 0,
                    diffAmountCents = shortfall,
                    receiptRemark = "${baseRemark}，存在差额支出${Money.format(shortfall)}",
                    diffRemark = "${baseRemark}的报销差额",
                )
            }
        }
    }

    private fun buildSummaryPrefix(list: List<DetailEntity>): String {
        val dateFmt = SimpleDateFormat("M月d日", Locale.CHINA)
        val sb = StringBuilder()
        val seenNames = HashSet<String>()
        var lastDate = ""
        var count = 0
        for (d in list.sortedBy { it.timeMs }) {
            val day = dateFmt.format(Date(d.timeMs))
            if (day != lastDate) {
                sb.append(day).append("的")
                seenNames.clear()
                lastDate = day
            }
            val label = d.smallTypeName?.takeIf { it.isNotBlank() } ?: d.bigTypeName ?: "支出"
            if (seenNames.add(label)) {
                sb.append(label)
                count++
                if (count >= 10) {
                    sb.append("等，")
                    return sb.toString()
                }
                sb.append("，")
            }
        }
        return sb.toString()
    }
}
