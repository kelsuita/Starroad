package com.kelsuita.starroad.data

import com.kelsuita.starroad.domain.Money
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class SchemeCreateRequest(
    val detailType: Int,
    val amountCents: Long,
    val timeMs: Long,
    val parentName: String?,
    val childName: String?,
    val accountName: String?,
    val account2Name: String?,
    val remark: String?,
    val memberName: String?,
    val tagName: String?,
    val currencyCode: String?,
    val shopName: String?,
    val bookName: String?,
)

/**
 * Pure parser for `starroad://api/create?...` (and compatible `xxjz://api/create?...`).
 * Uses plain query map + path so unit tests do not require Robolectric `android.net.Uri`.
 */
object SchemeRouter {
    private val fmtDateTimeSec = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val fmtDateTimeMin = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val fmtDate = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun parseCreateRequest(
        path: String?,
        params: Map<String, String?>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SchemeCreateRequest? {
        if (path != "/create") return null
        return parseCommon(params, requireAmount = true, nowMs = nowMs, zoneId = zoneId)
    }

    /**
     * Parses `starroad://api/dialog?...` (and compatible `xxjz://api/dialog?...`) to open the
     * floating/translucent confirmation sheet with optional pre-filled fields.
     */
    fun parseDialogRequest(
        path: String?,
        params: Map<String, String?>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SchemeCreateRequest? {
        if (path != "/dialog") return null
        return parseCommon(params, requireAmount = false, nowMs = nowMs, zoneId = zoneId)
    }

    private fun parseCommon(
        params: Map<String, String?>,
        requireAmount: Boolean,
        nowMs: Long,
        zoneId: ZoneId,
    ): SchemeCreateRequest? {
        val typeRaw = params["type"]?.trim().orEmpty()
        val detailType = when (typeRaw) {
            "", "0", "支出" -> 0
            "1", "收入" -> 1
            "2", "转账" -> 2
            "3", "借贷" -> 3
            else -> return null
        }
        val amountRaw = params["amount"]?.trim()
        val amountCents = if (amountRaw.isNullOrEmpty()) {
            if (requireAmount) return null else 0L
        } else {
            Money.yuanStringToCents(amountRaw)?.takeIf { it > 0L } ?: return null
        }
        val timeMs = parseTimeMs(params["time"], nowMs, zoneId) ?: nowMs
        return SchemeCreateRequest(
            detailType = detailType,
            amountCents = amountCents,
            timeMs = timeMs,
            parentName = params["parent"]?.trim()?.takeIf { it.isNotEmpty() },
            childName = params["child"]?.trim()?.takeIf { it.isNotEmpty() },
            accountName = params["account"]?.trim()?.takeIf { it.isNotEmpty() },
            account2Name = params["account2"]?.trim()?.takeIf { it.isNotEmpty() },
            remark = params["remark"]?.trim()?.takeIf { it.isNotEmpty() },
            memberName = params["member"]?.trim()?.takeIf { it.isNotEmpty() },
            tagName = params["tag"]?.trim()?.takeIf { it.isNotEmpty() },
            currencyCode = params["currency"]?.trim()?.takeIf { it.isNotEmpty() },
            shopName = params["shop"]?.trim()?.takeIf { it.isNotEmpty() },
            bookName = params["book"]?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    internal fun parseTimeMs(
        raw: String?,
        fallbackMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return fallbackMs
        text.toLongOrNull()?.let { return if (it > 10_000_000_000L) it else it * 1000L }
        runCatching { return LocalDateTime.parse(text, fmtDateTimeSec).atZone(zoneId).toInstant().toEpochMilli() }
        runCatching { return LocalDateTime.parse(text, fmtDateTimeMin).atZone(zoneId).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(text, fmtDate).atStartOfDay(zoneId).toInstant().toEpochMilli() }
        return null
    }
}
