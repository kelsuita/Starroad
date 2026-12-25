package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

enum class ChartPeriodMode { WEEK, MONTH, YEAR, ALL }

enum class ChartDimension(val id: Int, val labelKey: String) {
    SMALL_CATEGORY(0, "chart.dim.small"),
    BIG_CATEGORY(1, "chart.dim.big"),
    TAG(2, "chart.dim.tag"),
    MEMBER(3, "chart.dim.member"),
    SHOP(4, "chart.dim.shop"),
    ACCOUNT(5, "chart.dim.account"),
}

data class ChartSlice(
    val key: String,
    val label: String,
    val refId: Long,
    val isNoneBucket: Boolean,
    val amountCents: Long,
    val count: Int,
    val fraction: Float,
    val colorIndex: Int,
)

data class ChartBreakdown(
    val slices: List<ChartSlice>,
    val visibleTotalCents: Long,
    val grandTotalCents: Long,
    val totalCount: Int,
)

data class ChartTrendPoint(
    val label: String,
    val range: PeriodRange,
    val expenseCents: Long,
    val incomeCents: Long,
) {
    val balanceCents: Long get() = incomeCents - expenseCents
}

data class ChartSummary(
    val expenseCents: Long,
    val incomeCents: Long,
    val balanceCents: Long,
    val dailyAvgExpenseCents: Long,
    val dailyAvgIncomeCents: Long,
    val recordCount: Int,
    val prevExpenseCents: Long,
    val prevIncomeCents: Long,
    val topExpense: DetailEntity?,
    val topIncome: DetailEntity?,
)

/**
 * Pure analytics engine matching Xiaoxing §6.1–6.2 semantics:
 * - Includes `isDeleted == 0 && isPre == 0 && isNotInclude == 0 && bx == 0 && detailType in 0..1`.
 * - Does NOT exclude `isReimbursement == 1`.
 * - Net amount per row = `(amountCents - refundAmountCents).coerceAtLeast(0L)`.
 * - Hiding "无标签" / "无商家" removes the none bucket from visible slices and visible total,
 *   while preserving `grandTotalCents`.
 */
object ChartEngine {
    fun isEligible(d: DetailEntity): Boolean =
        d.isDeleted == 0 &&
            d.isPre == 0 &&
            d.isNotInclude == 0 &&
            d.bx == 0 &&
            (d.detailType == 0 || d.detailType == 1)

    fun netAmountCents(d: DetailEntity): Long =
        (d.amountCents - d.refundAmountCents).coerceAtLeast(0L)

    fun activeRange(
        mode: ChartPeriodMode,
        anchorDate: LocalDate,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PeriodRange? {
        val anchorMs = DatePeriods.startOfDayMs(anchorDate, zoneId)
        return when (mode) {
            ChartPeriodMode.WEEK -> DatePeriods.weekRange(anchorMs, weekStart, zoneId)
            ChartPeriodMode.MONTH -> DatePeriods.monthRange(anchorMs, monthStart, zoneId)
            ChartPeriodMode.YEAR -> DatePeriods.yearRange(anchorMs, monthStart, zoneId)
            ChartPeriodMode.ALL -> null
        }
    }

    fun shiftAnchor(mode: ChartPeriodMode, anchorDate: LocalDate, delta: Int): LocalDate = when (mode) {
        ChartPeriodMode.WEEK -> anchorDate.plusWeeks(delta.toLong())
        ChartPeriodMode.MONTH -> anchorDate.plusMonths(delta.toLong())
        ChartPeriodMode.YEAR -> anchorDate.plusYears(delta.toLong())
        ChartPeriodMode.ALL -> anchorDate
    }

    fun computeBreakdown(
        details: List<DetailEntity>,
        detailType: Int,
        dimension: ChartDimension,
        range: PeriodRange?,
        accountNames: Map<Long, String> = emptyMap(),
        memberNames: Map<Long, String> = emptyMap(),
        defaultMemberName: String = "默认",
        noTagLabel: String = "无标签",
        noShopLabel: String = "无商家",
        unknownLabel: String = "其他",
        showTagNone: Boolean = true,
        showShopNone: Boolean = true,
    ): ChartBreakdown {
        data class Acc(
            val label: String,
            val refId: Long,
            val isNoneBucket: Boolean,
            var amount: Long = 0L,
            var count: Int = 0,
        )

        val buckets = LinkedHashMap<String, Acc>()
        for (d in details) {
            if (!isEligible(d) || d.detailType != detailType) continue
            if (range != null && !range.contains(d.timeMs)) continue
            val net = netAmountCents(d)
            if (net <= 0L) continue

            if (dimension == ChartDimension.MEMBER) {
                val shares = extractMemberShares(d.memberAmount, net, memberNames, defaultMemberName)
                for ((memberId, label, shareCents) in shares) {
                    if (shareCents <= 0L) continue
                    val key = if (memberId > 0L) "member:$memberId" else "member:$label"
                    val acc = buckets.getOrPut(key) { Acc(label, memberId, false) }
                    acc.amount += shareCents
                    acc.count += 1
                }
                continue
            }

            if (dimension == ChartDimension.TAG) {
                val tagIds = TagCodec.detailTagIds(d)
                val names = TagCodec.splitTagNames(d.tagName)
                if (tagIds.isEmpty() && names.isEmpty()) {
                    val acc = buckets.getOrPut("tag:0") { Acc(noTagLabel, 0L, true) }
                    acc.amount += net
                    acc.count += 1
                } else if (tagIds.isNotEmpty()) {
                    tagIds.forEachIndexed { idx, id ->
                        val name = names.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "#$id"
                        val acc = buckets.getOrPut("tag:$id") { Acc(name, id, false) }
                        acc.amount += net
                        acc.count += 1
                    }
                } else {
                    names.forEach { name ->
                        val acc = buckets.getOrPut("tag:$name") { Acc(name, 0L, false) }
                        acc.amount += net
                        acc.count += 1
                    }
                }
                continue
            }

            val (key, label, refId, isNone) = when (dimension) {
                ChartDimension.SMALL_CATEGORY -> {
                    val big = d.bigTypeName?.takeIf { it.isNotBlank() } ?: unknownLabel
                    val small = d.smallTypeName?.takeIf { it.isNotBlank() } ?: big
                    BucketKey("$big-$small", small, d.smallTypeId, false)
                }
                ChartDimension.BIG_CATEGORY -> {
                    val big = d.bigTypeName?.takeIf { it.isNotBlank() } ?: unknownLabel
                    BucketKey(big, big, d.bigTypeId, false)
                }
                ChartDimension.TAG -> error("handled above")
                ChartDimension.MEMBER -> error("handled above")
                ChartDimension.SHOP -> {
                    if (d.shopId == 0L) {
                        BucketKey("shop:0", noShopLabel, 0L, true)
                    } else {
                        val name = d.shopName?.takeIf { it.isNotBlank() } ?: "#${d.shopId}"
                        BucketKey("shop:${d.shopId}", name, d.shopId, false)
                    }
                }
                ChartDimension.ACCOUNT -> {
                    val name = accountNames[d.accountId] ?: "#${d.accountId}"
                    BucketKey("acc:${d.accountId}", name, d.accountId, false)
                }
            }

            val acc = buckets.getOrPut(key) { Acc(label = label, refId = refId, isNoneBucket = isNone) }
            acc.amount += net
            acc.count += 1
        }

        val positive = buckets.entries
            .filter { it.value.amount > 0L }
            .sortedByDescending { it.value.amount }

        val grandTotal = positive.sumOf { it.value.amount }
        val hideNone = (dimension == ChartDimension.TAG && !showTagNone) ||
            (dimension == ChartDimension.SHOP && !showShopNone)
        val visible = if (hideNone) positive.filterNot { it.value.isNoneBucket } else positive
        val visibleTotal = visible.sumOf { it.value.amount }
        val visibleCount = visible.sumOf { it.value.count }

        val slices = visible.mapIndexed { idx, (key, acc) ->
            ChartSlice(
                key = key,
                label = acc.label,
                refId = acc.refId,
                isNoneBucket = acc.isNoneBucket,
                amountCents = acc.amount,
                count = acc.count,
                fraction = if (visibleTotal > 0L) acc.amount.toFloat() / visibleTotal.toFloat() else 0f,
                colorIndex = idx,
            )
        }
        return ChartBreakdown(
            slices = slices,
            visibleTotalCents = visibleTotal,
            grandTotalCents = grandTotal,
            totalCount = visibleCount,
        )
    }

    fun computeTrend(
        details: List<DetailEntity>,
        mode: ChartPeriodMode,
        anchorDate: LocalDate,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<ChartTrendPoint> {
        val eligible = details.filter { isEligible(it) }
        val anchorMs = DatePeriods.startOfDayMs(anchorDate, zoneId)
        val buckets = mutableListOf<Pair<String, PeriodRange>>()

        when (mode) {
            ChartPeriodMode.WEEK -> {
                val range = DatePeriods.weekRange(anchorMs, weekStart, zoneId)
                val startDay = Instant.ofEpochMilli(range.startMs).atZone(zoneId).toLocalDate()
                for (i in 0 until 7) {
                    val day = startDay.plusDays(i.toLong())
                    val lbl = "${day.monthValue}/${day.dayOfMonth}"
                    buckets += lbl to PeriodRange(
                        DatePeriods.startOfDayMs(day, zoneId),
                        DatePeriods.startOfDayMs(day.plusDays(1), zoneId),
                    )
                }
            }
            ChartPeriodMode.MONTH -> {
                val range = DatePeriods.monthRange(anchorMs, monthStart, zoneId)
                val startDay = Instant.ofEpochMilli(range.startMs).atZone(zoneId).toLocalDate()
                val endDay = Instant.ofEpochMilli(range.endMs).atZone(zoneId).toLocalDate()
                val days = ChronoUnit.DAYS.between(startDay, endDay).toInt().coerceIn(1, 31)
                for (i in 0 until days) {
                    val day = startDay.plusDays(i.toLong())
                    val lbl = if (monthStart > 1) "${day.monthValue}/${day.dayOfMonth}" else "${day.dayOfMonth}"
                    buckets += lbl to PeriodRange(
                        DatePeriods.startOfDayMs(day, zoneId),
                        DatePeriods.startOfDayMs(day.plusDays(1), zoneId),
                    )
                }
            }
            ChartPeriodMode.YEAR -> {
                val range = DatePeriods.yearRange(anchorMs, monthStart, zoneId)
                val startDay = Instant.ofEpochMilli(range.startMs).atZone(zoneId).toLocalDate()
                for (i in 0 until 12) {
                    val s = startDay.plusMonths(i.toLong())
                    val e = s.plusMonths(1)
                    val ym = YearMonth.from(s)
                    buckets += "${ym.monthValue}月" to PeriodRange(
                        DatePeriods.startOfDayMs(s, zoneId),
                        DatePeriods.startOfDayMs(e, zoneId),
                    )
                }
            }
            ChartPeriodMode.ALL -> {
                if (eligible.isEmpty()) {
                    val y = anchorDate.year
                    buckets += "${y}年" to PeriodRange(
                        DatePeriods.startOfDayMs(LocalDate.of(y, 1, 1), zoneId),
                        DatePeriods.startOfDayMs(LocalDate.of(y + 1, 1, 1), zoneId),
                    )
                } else {
                    val years = eligible
                        .map { Instant.ofEpochMilli(it.timeMs).atZone(zoneId).year }
                        .filter { it in 1900..2200 }
                    val minY = years.minOrNull() ?: anchorDate.year
                    val maxY = years.maxOrNull() ?: anchorDate.year
                    for (y in minY..maxY) {
                        buckets += "${y}年" to PeriodRange(
                            DatePeriods.startOfDayMs(LocalDate.of(y, 1, 1), zoneId),
                            DatePeriods.startOfDayMs(LocalDate.of(y + 1, 1, 1), zoneId),
                        )
                    }
                }
            }
        }

        val expenseSums = LongArray(buckets.size)
        val incomeSums = LongArray(buckets.size)
        for (d in eligible) {
            val net = netAmountCents(d)
            if (net <= 0L) continue
            for (i in buckets.indices) {
                if (buckets[i].second.contains(d.timeMs)) {
                    if (d.detailType == 0) expenseSums[i] += net else incomeSums[i] += net
                    break
                }
            }
        }
        return buckets.mapIndexed { idx, (label, range) ->
            ChartTrendPoint(
                label = label,
                range = range,
                expenseCents = expenseSums[idx],
                incomeCents = incomeSums[idx],
            )
        }
    }

    /**
     * Monthly trend used by Xiaoxing's report cards: 12 months for a year period, otherwise the
     * rolling 6-month window ending at [anchorDate]'s month.
     */
    fun computeMonthlyTrend(
        details: List<DetailEntity>,
        anchorDate: LocalDate,
        mode: ChartPeriodMode,
        monthStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<ChartTrendPoint> {
        val startDay = DatePeriods.clampMonthStart(monthStart)
        val anchorPeriodStart = if (anchorDate.dayOfMonth >= startDay) {
            anchorDate.withDayOfMonth(startDay)
        } else {
            anchorDate.minusMonths(1).withDayOfMonth(startDay)
        }
        val months = if (mode == ChartPeriodMode.YEAR) {
            (1..12).map { YearMonth.of(anchorDate.year, it) }
        } else {
            val base = YearMonth.from(anchorPeriodStart)
            (-5..0).map { base.plusMonths(it.toLong()) }
        }
        val eligible = details.filter { isEligible(it) }
        val ranges = months.map { ym ->
            val periodAnchor = DatePeriods.startOfDayMs(ym.atDay(startDay), zoneId)
            DatePeriods.monthRange(periodAnchor, startDay, zoneId)
        }
        val expenseSums = LongArray(months.size)
        val incomeSums = LongArray(months.size)
        for (d in eligible) {
            val net = netAmountCents(d)
            if (net <= 0L) continue
            for (i in ranges.indices) {
                if (ranges[i].contains(d.timeMs)) {
                    if (d.detailType == 0) expenseSums[i] += net else incomeSums[i] += net
                    break
                }
            }
        }
        return months.mapIndexed { idx, ym ->
            ChartTrendPoint(
                label = "${ym.monthValue}月",
                range = ranges[idx],
                expenseCents = expenseSums[idx],
                incomeCents = incomeSums[idx],
            )
        }
    }

    fun computeSummary(
        details: List<DetailEntity>,
        mode: ChartPeriodMode,
        anchorDate: LocalDate,
        monthStart: Int = 1,
        weekStart: Int = 1,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ChartSummary {
        val currentRange = activeRange(mode, anchorDate, monthStart, weekStart, zoneId)
        val currentItems = details.filter { d ->
            isEligible(d) && (currentRange == null || currentRange.contains(d.timeMs))
        }
        var exp = 0L
        var inc = 0L
        var topExp: DetailEntity? = null
        var topExpNet = 0L
        var topInc: DetailEntity? = null
        var topIncNet = 0L

        for (d in currentItems) {
            val net = netAmountCents(d)
            if (d.detailType == 0) {
                exp += net
                if (net > topExpNet) {
                    topExpNet = net
                    topExp = d
                }
            } else {
                inc += net
                if (net > topIncNet) {
                    topIncNet = net
                    topInc = d
                }
            }
        }

        val days = if (currentRange != null) {
            DatePeriods.elapsedDaysInPeriod(currentRange, nowMs, zoneId).coerceAtLeast(1)
        } else {
            val minMs = currentItems.minOfOrNull { it.timeMs }
            val maxMs = currentItems.maxOfOrNull { it.timeMs }
            if (minMs != null && maxMs != null) {
                val s = Instant.ofEpochMilli(minMs).atZone(zoneId).toLocalDate()
                val e = Instant.ofEpochMilli(maxMs).atZone(zoneId).toLocalDate()
                (ChronoUnit.DAYS.between(s, e).toInt() + 1).coerceAtLeast(1)
            } else {
                1
            }
        }

        val prevTotals = if (mode == ChartPeriodMode.ALL) {
            HomePeriodTotals()
        } else {
            val prevAnchor = shiftAnchor(mode, anchorDate, -1)
            val prevRange = activeRange(mode, prevAnchor, monthStart, weekStart, zoneId)
            HomeSummaryCalculator.sumRange(details, prevRange)
        }

        return ChartSummary(
            expenseCents = exp,
            incomeCents = inc,
            balanceCents = inc - exp,
            dailyAvgExpenseCents = exp / days,
            dailyAvgIncomeCents = inc / days,
            recordCount = currentItems.size,
            prevExpenseCents = prevTotals.expenseCents,
            prevIncomeCents = prevTotals.incomeCents,
            topExpense = topExp,
            topIncome = topInc,
        )
    }

    private fun extractMemberShares(
        raw: String?,
        netCents: Long,
        memberNames: Map<Long, String>,
        defaultMemberName: String,
    ): List<Triple<Long, String, Long>> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return listOf(Triple(0L, defaultMemberName, netCents))
        if (text.startsWith("{")) {
            val parsed = runCatching {
                val root = Json.parseToJsonElement(text) as? JsonObject ?: return@runCatching null
                val arr = root["data"] as? JsonArray ?: return@runCatching null
                val items = arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    val mid = (obj["memberId"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
                    val amt = (obj["amount"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
                    mid to Money.yuanToCents(amt)
                }
                if (items.isEmpty()) return@runCatching null
                val positiveTotal = items.sumOf { it.second.coerceAtLeast(0L) }
                if (positiveTotal > 0L) {
                    items.map { (mid, cents) ->
                        val share = if (positiveTotal == netCents) cents else (cents * netCents) / positiveTotal
                        Triple(mid, memberNames[mid] ?: defaultMemberName, share)
                    }
                } else {
                    val each = netCents / items.size
                    val rem = netCents - each * items.size
                    items.mapIndexed { idx, (mid, _) ->
                        Triple(mid, memberNames[mid] ?: defaultMemberName, each + if (idx == 0) rem else 0L)
                    }
                }
            }.getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
            return listOf(Triple(0L, defaultMemberName, netCents))
        }
        val label = text.substringBefore(":").trim().ifEmpty { defaultMemberName }
        return listOf(Triple(0L, label, netCents))
    }

    private data class BucketKey(
        val key: String,
        val label: String,
        val refId: Long,
        val isNoneBucket: Boolean,
    )
}
