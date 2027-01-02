package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

data class DetailFilterCriteria(
    val keyword: String = "",
    val range: PeriodRange? = null,
    val detailTypes: Set<Int> = emptySet(),
    val accountIds: Set<Long> = emptySet(),
    val bigTypeIds: Set<Long> = emptySet(),
    val smallTypeIds: Set<Long> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
    val shopIds: Set<Long> = emptySet(),
    val memberIds: Set<Long> = emptySet(),
    val defaultMemberId: Long = 0L,
    val currencyIds: Set<Int> = emptySet(),
    val minAmountCents: Long? = null,
    val maxAmountCents: Long? = null,
    val onlyWithImage: Boolean = false,
    val onlyPre: Boolean = false,
    val hideSystem: Boolean = true,
    val excludeNotInclude: Boolean = false,
    val excludeBx: Boolean = false,
    val excludeReimbursement: Boolean = false,
    val onlyNoTag: Boolean = false,
    val onlyNoShop: Boolean = false,
) {
    val activeFilterCount: Int
        get() {
            var c = 0
            if (detailTypes.isNotEmpty()) c++
            if (accountIds.isNotEmpty()) c++
            if (bigTypeIds.isNotEmpty()) c++
            if (smallTypeIds.isNotEmpty()) c++
            if (tagIds.isNotEmpty()) c++
            if (shopIds.isNotEmpty()) c++
            if (memberIds.isNotEmpty()) c++
            if (currencyIds.isNotEmpty()) c++
            if (minAmountCents != null || maxAmountCents != null) c++
            if (onlyWithImage) c++
            if (onlyPre) c++
            if (!hideSystem) c++
            if (excludeNotInclude) c++
            if (excludeBx) c++
            if (excludeReimbursement) c++
            if (onlyNoTag) c++
            if (onlyNoShop) c++
            return c
        }
}

data class DayDetailGroup(
    val date: LocalDate,
    val items: List<DetailEntity>,
    val incomeCents: Long,
    val expenseCents: Long,
) {
    val balanceCents: Long get() = incomeCents - expenseCents
}

data class PeriodDetailGroup(
    val key: String,
    val year: Int,
    val month: Int?, // null for year-level group in ALL view
    val items: List<DetailEntity>,
    val incomeCents: Long,
    val expenseCents: Long,
) {
    val balanceCents: Long get() = incomeCents - expenseCents
}

object DetailFilterEngine {
    fun filter(
        details: List<DetailEntity>,
        criteria: DetailFilterCriteria,
        smallToBigMap: Map<Long, Long> = emptyMap(),
    ): List<DetailEntity> {
        val kw = criteria.keyword.trim().lowercase()
        return details.filter { d ->
            if (d.isDeleted != 0) return@filter false
            if (criteria.onlyPre) {
                if (d.isPre == 0) return@filter false
            } else {
                if (d.isPre != 0) return@filter false
            }
            if (criteria.hideSystem && d.detailType == 4) return@filter false
            if (criteria.excludeNotInclude && d.isNotInclude != 0) return@filter false
            if (criteria.excludeBx && d.bx != 0) return@filter false
            if (criteria.excludeReimbursement && d.isReimbursement != 0) return@filter false
            if (criteria.onlyNoTag && TagCodec.detailHasAnyTag(d)) return@filter false
            if (criteria.onlyNoShop && d.shopId != 0L) return@filter false
            if (criteria.range != null && !criteria.range.contains(d.timeMs)) return@filter false
            if (criteria.detailTypes.isNotEmpty() && d.detailType !in criteria.detailTypes) return@filter false
            if (criteria.accountIds.isNotEmpty() && d.accountId !in criteria.accountIds && d.account2Id !in criteria.accountIds) {
                return@filter false
            }
            if (criteria.bigTypeIds.isNotEmpty()) {
                val resolvedBigId = d.bigTypeId.takeIf { it > 0L } ?: smallToBigMap[d.smallTypeId] ?: 0L
                if (resolvedBigId !in criteria.bigTypeIds) return@filter false
            }
            if (criteria.smallTypeIds.isNotEmpty() && d.smallTypeId !in criteria.smallTypeIds) return@filter false
            if (criteria.tagIds.isNotEmpty()) {
                val ids = TagCodec.detailTagIds(d)
                val matchNoTag = 0L in criteria.tagIds && !TagCodec.detailHasAnyTag(d)
                if (!matchNoTag && ids.none { it in criteria.tagIds }) return@filter false
            }
            if (criteria.shopIds.isNotEmpty() && d.shopId !in criteria.shopIds) return@filter false
            if (criteria.memberIds.isNotEmpty()) {
                val ids = extractDetailMemberIds(d.memberAmount)
                val matchDefault = ids.isEmpty() && criteria.defaultMemberId > 0L && criteria.defaultMemberId in criteria.memberIds
                if (!matchDefault && ids.none { it in criteria.memberIds }) return@filter false
            }
            if (criteria.currencyIds.isNotEmpty() && d.currencyId !in criteria.currencyIds) return@filter false
            if (criteria.minAmountCents != null && d.amountCents < criteria.minAmountCents) return@filter false
            if (criteria.maxAmountCents != null && d.amountCents > criteria.maxAmountCents) return@filter false
            if (criteria.onlyWithImage && d.img.isNullOrBlank()) return@filter false
            if (kw.isNotEmpty()) {
                val hay = listOfNotNull(d.remark, d.bigTypeName, d.smallTypeName, d.shopName, d.tagName)
                if (hay.none { it.lowercase().contains(kw) }) return@filter false
            }
            true
        }.sortedWith(compareByDescending<DetailEntity> { it.timeMs }.thenByDescending { it.id })
    }

    fun extractDetailMemberIds(raw: String?): Set<Long> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptySet()
        if (text.startsWith("{") || text.startsWith("[")) {
            val parsed = runCatching {
                val arr = when (val root = Json.parseToJsonElement(text)) {
                    is JsonArray -> root
                    is JsonObject -> root["data"] as? JsonArray
                    else -> null
                } ?: return@runCatching emptySet()
                arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    (obj["memberId"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0L }
                }.toSet()
            }.getOrDefault(emptySet())
            if (parsed.isNotEmpty()) return parsed
        }
        return text.substringBefore(":").trim().toLongOrNull()?.takeIf { it > 0L }?.let(::setOf) ?: emptySet()
    }

    fun summarize(details: List<DetailEntity>): HomePeriodTotals {
        var income = 0L
        var expense = 0L
        for (d in details) {
            if (d.isDeleted != 0 || d.isPre != 0 || d.isNotInclude != 0 || d.bx != 0) continue
            val net = d.amountCents - d.refundAmountCents
            when (d.detailType) {
                0 -> expense += net
                1 -> income += net
            }
        }
        return HomePeriodTotals(incomeCents = income, expenseCents = expense)
    }

    fun groupByDay(
        details: List<DetailEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<DayDetailGroup> {
        return details
            .groupBy { Instant.ofEpochMilli(it.timeMs).atZone(zoneId).toLocalDate() }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                val totals = summarize(list)
                DayDetailGroup(date, list, totals.incomeCents, totals.expenseCents)
            }
    }

    fun groupByMonth(
        details: List<DetailEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<PeriodDetailGroup> {
        return details
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.timeMs).atZone(zoneId)) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, list) ->
                val totals = summarize(list)
                PeriodDetailGroup(
                    key = "${ym.year}-${ym.monthValue}",
                    year = ym.year,
                    month = ym.monthValue,
                    items = list,
                    incomeCents = totals.incomeCents,
                    expenseCents = totals.expenseCents,
                )
            }
    }

    fun groupByYear(
        details: List<DetailEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<PeriodDetailGroup> {
        return details
            .groupBy { Year.from(Instant.ofEpochMilli(it.timeMs).atZone(zoneId)).value }
            .entries
            .sortedByDescending { it.key }
            .map { (year, list) ->
                val totals = summarize(list)
                PeriodDetailGroup(
                    key = "$year",
                    year = year,
                    month = null,
                    items = list,
                    incomeCents = totals.incomeCents,
                    expenseCents = totals.expenseCents,
                )
            }
    }
}
