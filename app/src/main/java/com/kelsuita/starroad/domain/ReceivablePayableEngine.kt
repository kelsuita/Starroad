package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity

data class PreConfirmPlan(
    val toUpdate: List<DetailEntity>,
    val toInsert: List<DetailEntity>,
    val toHardDeleteIds: List<Long>,
)

/**
 * Pure receivable (`detailType=1, isPre=1`) and payable (`detailType=0, isPre=1`) engine.
 * Confirmation rules follow Xiaoxing §2.11:
 * - Single partial payment: flips main row to `isPre=0` with paid amount and inserts remaining `isPre=1`.
 * - Multi + merge: inserts one merged `isPre=0` row and physically deletes all source `isPre=1` rows.
 * - Multi separate / single full: flips rows to `isPre=0` with +1ms stagger.
 */
object ReceivablePayableEngine {
    fun receivables(details: List<DetailEntity>, bookId: Long? = null): List<DetailEntity> =
        details.filter {
            it.isDeleted == 0 &&
                it.isPre == 1 &&
                it.detailType == 1 &&
                (bookId == null || it.bookId == bookId)
        }

    fun payables(details: List<DetailEntity>, bookId: Long? = null): List<DetailEntity> =
        details.filter {
            it.isDeleted == 0 &&
                it.isPre == 1 &&
                it.detailType == 0 &&
                (bookId == null || it.bookId == bookId)
        }

    fun planConfirmation(
        selected: List<DetailEntity>,
        targetAccountId: Long,
        confirmTimeMs: Long,
        actualAmountCents: Long?,
        merge: Boolean,
        noteSuffix: String,
    ): PreConfirmPlan? {
        if (selected.isEmpty() || targetAccountId <= 0L) return null

        // Case A: single partial split
        if (selected.size == 1 && actualAmountCents != null && actualAmountCents in 1 until selected.first().amountCents) {
            val orig = selected.first()
            val remain = orig.amountCents - actualAmountCents
            val realized = orig.copy(
                isPre = 0,
                amountCents = actualAmountCents,
                currencyAmountCents = actualAmountCents,
                accountAmountCents = actualAmountCents,
                baseCurrencyAmountCents = actualAmountCents,
                accountId = targetAccountId,
                timeMs = confirmTimeMs,
                remark = appendNote(orig.remark, noteSuffix),
                lastUpdateTimeMs = confirmTimeMs,
            )
            val remainingRow = orig.copy(
                id = 0L,
                isPre = 1,
                amountCents = remain,
                currencyAmountCents = remain,
                accountAmountCents = remain,
                baseCurrencyAmountCents = remain,
                lastUpdateTimeMs = confirmTimeMs,
                createdAtMs = confirmTimeMs,
            )
            return PreConfirmPlan(
                toUpdate = listOf(realized),
                toInsert = listOf(remainingRow),
                toHardDeleteIds = emptyList(),
            )
        }

        // Case B: multiple merged into one row, hard-deleting sources
        if (selected.size > 1 && merge) {
            val first = selected.first()
            val total = actualAmountCents?.takeIf { it > 0L } ?: selected.sumOf { it.amountCents }
            val mergedNote = selected
                .mapNotNull { it.remark?.trim()?.takeIf(String::isNotEmpty) }
                .distinct()
                .joinToString(" / ")
                .ifEmpty { null }
            val merged = first.copy(
                id = 0L,
                isPre = 0,
                amountCents = total,
                currencyAmountCents = total,
                accountAmountCents = total,
                baseCurrencyAmountCents = total,
                accountId = targetAccountId,
                timeMs = confirmTimeMs,
                remark = appendNote(mergedNote, noteSuffix),
                lastUpdateTimeMs = confirmTimeMs,
                createdAtMs = confirmTimeMs,
            )
            return PreConfirmPlan(
                toUpdate = emptyList(),
                toInsert = listOf(merged),
                toHardDeleteIds = selected.map { it.id },
            )
        }

        // Case C: single full or multiple separate with +1ms stagger
        val updates = selected.mapIndexed { idx, item ->
            val amt = if (selected.size == 1 && actualAmountCents != null && actualAmountCents > 0L) {
                actualAmountCents
            } else {
                item.amountCents
            }
            item.copy(
                isPre = 0,
                amountCents = amt,
                currencyAmountCents = amt,
                accountAmountCents = amt,
                baseCurrencyAmountCents = amt,
                accountId = targetAccountId,
                timeMs = confirmTimeMs + idx,
                remark = appendNote(item.remark, noteSuffix),
                lastUpdateTimeMs = confirmTimeMs,
            )
        }
        return PreConfirmPlan(
            toUpdate = updates,
            toInsert = emptyList(),
            toHardDeleteIds = emptyList(),
        )
    }

    private fun appendNote(existing: String?, suffix: String): String? {
        val cleanExisting = existing?.trim().orEmpty()
        val cleanSuffix = suffix.trim()
        return when {
            cleanExisting.isEmpty() && cleanSuffix.isEmpty() -> null
            cleanExisting.isEmpty() -> cleanSuffix
            cleanSuffix.isEmpty() -> cleanExisting
            else -> "$cleanExisting $cleanSuffix"
        }
    }
}
