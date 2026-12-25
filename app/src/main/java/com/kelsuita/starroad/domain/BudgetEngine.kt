package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.BudgetItemFilterEntity
import com.kelsuita.starroad.data.db.DetailEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class BudgetFilterSpec(
    val smallCategoryIds: Set<Long> = emptySet(),
    val accountIds: Set<Long> = emptySet(),
    val memberIds: Set<Long> = emptySet(),
    val shopIds: Set<Long> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
) {
    val isEmpty: Boolean
        get() = smallCategoryIds.isEmpty() &&
            accountIds.isEmpty() &&
            memberIds.isEmpty() &&
            shopIds.isEmpty() &&
            tagIds.isEmpty()

    fun toEntities(budgetItemId: Long): List<BudgetItemFilterEntity> = buildList {
        smallCategoryIds.forEach { add(BudgetItemFilterEntity(budgetItemId = budgetItemId, kind = BudgetEngine.KIND_SMALL_CATEGORY, refId = it)) }
        accountIds.forEach { add(BudgetItemFilterEntity(budgetItemId = budgetItemId, kind = BudgetEngine.KIND_ACCOUNT, refId = it)) }
        memberIds.forEach { add(BudgetItemFilterEntity(budgetItemId = budgetItemId, kind = BudgetEngine.KIND_MEMBER, refId = it)) }
        shopIds.forEach { add(BudgetItemFilterEntity(budgetItemId = budgetItemId, kind = BudgetEngine.KIND_SHOP, refId = it)) }
        tagIds.forEach { add(BudgetItemFilterEntity(budgetItemId = budgetItemId, kind = BudgetEngine.KIND_TAG, refId = it)) }
    }

    companion object {
        fun fromEntities(list: List<BudgetItemFilterEntity>): BudgetFilterSpec {
            if (list.isEmpty()) return BudgetFilterSpec()
            val smalls = HashSet<Long>()
            val accounts = HashSet<Long>()
            val members = HashSet<Long>()
            val shops = HashSet<Long>()
            val tags = HashSet<Long>()
            for (f in list) {
                when (f.kind) {
                    BudgetEngine.KIND_SMALL_CATEGORY -> smalls += f.refId
                    BudgetEngine.KIND_ACCOUNT -> accounts += f.refId
                    BudgetEngine.KIND_MEMBER -> members += f.refId
                    BudgetEngine.KIND_SHOP -> shops += f.refId
                    BudgetEngine.KIND_TAG -> tags += f.refId
                }
            }
            return BudgetFilterSpec(
                smallCategoryIds = smalls,
                accountIds = accounts,
                memberIds = members,
                shopIds = shops,
                tagIds = tags,
            )
        }
    }
}

data class BudgetProgress(
    val item: BudgetItemEntity,
    val filters: BudgetFilterSpec,
    val range: PeriodRange,
    val availableCents: Long,
    val usedCents: Long,
    val remainingCents: Long,
    val todayUsedCents: Long,
    val remainingDays: Int,
    val dailyAvailableCents: Long,
    val progress: Float,
    val isOverspent: Boolean,
)

/**
 * Pure budget evaluation, carry-over, and transfer engine matching Xiaoxing §7.1–7.6:
 * - Used amount intentionally INCLUDES `isNotInclude == 1` and EXCLUDES `isReimbursement == 1`,
 *   `bx != 0`, `isPre != 0`, and `isDeleted != 0`.
 * - Non-repeat budgets always include `transferAmountCents`; repeat budgets only include it
 *   while `nowMs <= transferValidTimeMs`.
 * - Carry-over is NOT clamped to zero (overspending rolls over as a negative balance).
 */
object BudgetEngine {
    const val TYPE_MONTH = 0
    const val TYPE_YEAR = 1
    const val TYPE_WEEK = 2

    const val DETAIL_EXPENSE = 0
    const val DETAIL_INCOME = 1
    const val DETAIL_BALANCE = 2

    const val KIND_SMALL_CATEGORY = "small_category"
    const val KIND_ACCOUNT = "account"
    const val KIND_MEMBER = "member"
    const val KIND_SHOP = "shop"
    const val KIND_TAG = "tag"

    fun currentRange(
        item: BudgetItemEntity,
        nowMs: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange {
        if (item.isRepeat == 0) {
            return PeriodRange(item.startDateMs, maxOf(item.endDateMs, item.startDateMs + 1L))
        }
        return when (item.type) {
            TYPE_YEAR -> DatePeriods.yearRange(nowMs, monthStart, zoneId)
            TYPE_WEEK -> DatePeriods.weekRange(nowMs, weekStart, zoneId)
            else -> DatePeriods.monthRange(nowMs, monthStart, zoneId)
        }
    }

    fun previousRangeBefore(
        item: BudgetItemEntity,
        boundaryStartMs: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange = currentRange(item, boundaryStartMs - 1L, monthStart, weekStart, zoneId)

    fun availableCents(item: BudgetItemEntity, nowMs: Long): Long {
        val activeTransfer = if (item.isRepeat == 0 || nowMs <= item.transferValidTimeMs) {
            item.transferAmountCents
        } else {
            0L
        }
        return item.amountCents + item.carryOverAmountCents + activeTransfer
    }

    fun usedCents(
        item: BudgetItemEntity,
        filters: BudgetFilterSpec,
        details: List<DetailEntity>,
        range: PeriodRange,
    ): Long {
        var income = 0L
        var expense = 0L
        for (d in details) {
            if (d.isDeleted != 0 || d.isPre != 0 || d.bx != 0 || d.isReimbursement != 0) continue
            if (d.bookId != item.bookId) continue
            if (!range.contains(d.timeMs)) continue
            if (d.detailType != 0 && d.detailType != 1) continue
            if (!matchesFilters(d, filters)) continue
            val net = d.amountCents - d.refundAmountCents
            if (d.detailType == 0) expense += net else income += net
        }
        return when (item.detailType) {
            DETAIL_INCOME -> income
            DETAIL_BALANCE -> income - expense
            else -> expense
        }
    }

    private fun matchesFilters(d: DetailEntity, filters: BudgetFilterSpec): Boolean {
        if (filters.smallCategoryIds.isNotEmpty() && d.smallTypeId !in filters.smallCategoryIds) return false
        if (filters.accountIds.isNotEmpty() && d.accountId !in filters.accountIds) return false
        if (filters.shopIds.isNotEmpty() && d.shopId !in filters.shopIds) return false
        if (filters.tagIds.isNotEmpty()) {
            val ids = TagCodec.detailTagIds(d)
            val matchNoTag = 0L in filters.tagIds && !TagCodec.detailHasAnyTag(d)
            if (!matchNoTag && ids.none { it in filters.tagIds }) return false
        }
        if (filters.memberIds.isNotEmpty()) {
            val raw = d.memberAmount.orEmpty()
            val detailMemberIds = Regex("\"memberId\"\\s*:\\s*(\\d+)")
                .findAll(raw)
                .mapNotNull { it.groupValues.getOrNull(1)?.toLongOrNull() }
                .toSet()
            val matchNoMember = 0L in filters.memberIds && detailMemberIds.isEmpty()
            if (!matchNoMember && detailMemberIds.none { it in filters.memberIds }) return false
        }
        return true
    }

    fun evaluate(
        item: BudgetItemEntity,
        filters: BudgetFilterSpec,
        details: List<DetailEntity>,
        nowMs: Long = System.currentTimeMillis(),
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): BudgetProgress {
        val range = currentRange(item, nowMs, monthStart, weekStart, zoneId)
        val available = availableCents(item, nowMs)
        val used = usedCents(item, filters, details, range)
        val remaining = available - used
        val todayUsed = usedCents(item, filters, details, DatePeriods.dayRange(nowMs, zoneId))
        val today = DatePeriods.localDateOf(nowMs, zoneId)
        val endDate = Instant.ofEpochMilli(range.endMs).atZone(zoneId).toLocalDate()
        val remainingDays = ChronoUnit.DAYS.between(today, endDate).toInt().coerceAtLeast(1)
        val dailyAvailable = if (remaining > 0L) remaining / remainingDays else 0L
        val progress = when {
            available > 0L -> (used.toFloat() / available.toFloat()).coerceIn(0f, 1.5f)
            used > 0L -> 1f
            else -> 0f
        }
        val isOverspent = item.detailType == DETAIL_EXPENSE && remaining < 0L
        return BudgetProgress(
            item = item,
            filters = filters,
            range = range,
            availableCents = available,
            usedCents = used,
            remainingCents = remaining,
            todayUsedCents = todayUsed,
            remainingDays = remainingDays,
            dailyAvailableCents = dailyAvailable,
            progress = progress,
            isOverspent = isOverspent,
        )
    }

    fun settleCarryOver(
        item: BudgetItemEntity,
        filters: BudgetFilterSpec,
        details: List<DetailEntity>,
        nowMs: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxPeriods: Int = 120,
    ): BudgetItemEntity {
        var cursor = item
        var steps = 0
        while (cursor.isRepeat != 0 &&
            cursor.isCarryOver != 0 &&
            cursor.nextCarryOverTimeMs in 1..nowMs &&
            steps < maxPeriods
        ) {
            val boundary = cursor.nextCarryOverTimeMs
            val prevRange = previousRangeBefore(cursor, boundary, monthStart, weekStart, zoneId)
            val prevUsed = usedCents(cursor, filters, details, prevRange)
            val prevTransfer = if (cursor.transferValidTimeMs > 0L && prevRange.contains(cursor.transferValidTimeMs)) {
                cursor.transferAmountCents
            } else {
                0L
            }
            val nextCarry = cursor.carryOverAmountCents + cursor.amountCents + prevTransfer - prevUsed
            val nextBoundary = currentRange(cursor, boundary, monthStart, weekStart, zoneId).endMs
            cursor = cursor.copy(
                carryOverAmountCents = nextCarry,
                nextCarryOverTimeMs = if (nextBoundary > boundary) nextBoundary else boundary + 86_400_000L,
            )
            steps++
        }
        return cursor
    }

    fun planTransfer(
        from: BudgetItemEntity,
        to: BudgetItemEntity,
        amountCents: Long,
        nowMs: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<BudgetItemEntity, BudgetItemEntity>? {
        if (from.id == to.id || from.detailType != to.detailType || amountCents <= 0L) return null

        val fromBase = if (from.isRepeat != 0 && nowMs > from.transferValidTimeMs) 0L else from.transferAmountCents
        val toBase = if (to.isRepeat != 0 && nowMs > to.transferValidTimeMs) 0L else to.transferAmountCents

        val fromValid = if (from.isRepeat != 0) {
            currentRange(from, nowMs, monthStart, weekStart, zoneId).endMs - 1L
        } else {
            from.transferValidTimeMs
        }
        val toValid = if (to.isRepeat != 0) {
            currentRange(to, nowMs, monthStart, weekStart, zoneId).endMs - 1L
        } else {
            to.transferValidTimeMs
        }

        return from.copy(
            transferAmountCents = fromBase - amountCents,
            transferValidTimeMs = fromValid,
        ) to to.copy(
            transferAmountCents = toBase + amountCents,
            transferValidTimeMs = toValid,
        )
    }
}
