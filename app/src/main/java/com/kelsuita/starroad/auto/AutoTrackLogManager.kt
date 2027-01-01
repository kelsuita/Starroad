package com.kelsuita.starroad.auto

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.kelsuita.starroad.data.db.StarroadDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class AutoLogEntry(
    val time: String,
    val level: String,
    val module: String,
    val message: String,
)

object AutoTrackLogManager {
    private const val PREFS = "starroad_auto_logs"
    private const val KEY_LOGS = "entries_json"
    private const val MAX_LOGS = 80

    private val lock = Any()
    private val timeFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)

    @Volatile
    var lastSnapshot: A11yNodeSnapshot? = null

    fun log(ctx: Context, module: String, message: String, level: String = "INFO") {
        if (!AutoTrackConfig.isLogEnabled(ctx)) return
        runCatching {
            when (level) {
                "ERROR" -> Log.e("StarroadA11y", "[$module] $message")
                "WARN" -> Log.w("StarroadA11y", "[$module] $message")
                else -> Log.i("StarroadA11y", "[$module] $message")
            }
        }
        synchronized(lock) {
            val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val arr = runCatching { JSONArray(prefs.getString(KEY_LOGS, "[]")) }.getOrDefault(JSONArray())
            val obj = JSONObject().apply {
                put("t", timeFmt.format(Date()))
                put("l", level)
                put("m", module)
                put("msg", message.take(300))
            }
            val next = JSONArray()
            next.put(obj)
            val limit = minOf(arr.length(), MAX_LOGS - 1)
            for (i in 0 until limit) next.put(arr.get(i))
            prefs.edit { putString(KEY_LOGS, next.toString()) }
        }
    }

    fun getLogs(ctx: Context): List<AutoLogEntry> = synchronized(lock) {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY_LOGS, "[]")) }.getOrDefault(JSONArray())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AutoLogEntry(
                        time = o.optString("t"),
                        level = o.optString("l", "INFO"),
                        module = o.optString("m"),
                        message = o.optString("msg"),
                    ),
                )
            }
        }
    }

    fun clearLogs(ctx: Context) = synchronized(lock) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { remove(KEY_LOGS) }
    }
}

sealed class AutoDedupResult {
    data object None : AutoDedupResult()
    data class ShortCircuit(val existingId: Long) : AutoDedupResult()
    data class Duplicate(val existingId: Long, val reason: String) : AutoDedupResult()
}

object AutoDedupEngine {
    /**
     * Implements Layer 3 (platform 60s short-circuit) and Layer 4 (DB Q/P + detail_link group sum):
     * - Layer 3: Douyin / DouShengSheng / JD / Meituan -> if an auto-source (`source = 1`) record
     *   with matching amount exists within the last 60s, short-circuit silently.
     * - Layer 4 Q (`hasParsedTime == false`): query `source = 1` within `±dedupWindowMinutes`
     *   (default 1 min = 60s).
     * - Layer 4 P (`hasParsedTime == true`): query ALL sources (including manual) in the transaction's
     *   minute window `[minuteStart, minuteStart + 59_999]`, plus check any `detail_link` group
     *   (excluding `"报销关联"`, >= 2 active rows) whose summed amount equals `amountCents`.
     */
    suspend fun check(
        ctx: Context,
        database: StarroadDatabase,
        pkg: String,
        detailType: Int,
        amountCents: Long,
        timeMs: Long,
        hasParsedTime: Boolean,
    ): AutoDedupResult {
        if (!AutoTrackConfig.isDedupEnabled(ctx)) return AutoDedupResult.None
        if (amountCents <= 0L) return AutoDedupResult.None

        val dao = database.detailDao()
        val now = System.currentTimeMillis()

        // Layer 3: Douyin / JD / Meituan / Taobao 60s auto-source short-circuit (with optional <=¥2.00 discount tolerance)
        if (pkg in AutoDedupPipeline.SHORT_CIRCUIT_PACKAGES) {
            val recent = dao.findAutoSourceDuplicates(
                detailType = detailType,
                amountCents = amountCents,
                startMs = now - 60_000L,
                endMs = now + 60_000L,
            )
            if (recent.isNotEmpty()) {
                return AutoDedupResult.ShortCircuit(recent.first().id)
            }
            if (AutoTrackConfig.isSmallDiscountToleranceEnabled(ctx)) {
                val nearHit = dao.findActiveInTimeRange(now - 60_000L, now + 60_000L)
                    .firstOrNull { d ->
                        d.source == 1 &&
                            d.detailType == detailType &&
                            kotlin.math.abs(d.amountCents - amountCents) in 1L..200L
                    }
                if (nearHit != null) {
                    return AutoDedupResult.ShortCircuit(nearHit.id)
                }
            }
        }

        // Layer 4 Q: no parsed timestamp -> auto-source only within configured window (default 1 min)
        if (!hasParsedTime) {
            val windowMs = AutoTrackConfig.dedupWindowMinutes(ctx) * 60_000L
            val existing = dao.findAutoSourceDuplicates(
                detailType = detailType,
                amountCents = amountCents,
                startMs = timeMs - windowMs,
                endMs = timeMs + windowMs,
            )
            val hit = existing.firstOrNull()
            return if (hit != null) {
                AutoDedupResult.Duplicate(hit.id, "Q:自动来源窗口命中#${hit.id}")
            } else {
                AutoDedupResult.None
            }
        }

        // Layer 4 P: parsed timestamp present -> minute window across ALL sources (incl. manual)
        val (minStart, minEnd) = AutoDedupPipeline.minuteWindow(timeMs)
        val directHits = dao.findPotentialDuplicates(
            detailType = detailType,
            amountCents = amountCents,
            startMs = minStart,
            endMs = minEnd,
        )
        directHits.firstOrNull()?.let { hit ->
            return AutoDedupResult.Duplicate(hit.id, "P1:同分钟全来源命中#${hit.id}")
        }

        // Layer 4 P2: linked detail group sum (e.g. multi-account split) excluding "报销关联"
        val inMinute = dao.findActiveInTimeRange(minStart, minEnd)
        val candidateLinkIds = inMinute.mapNotNull { it.linkId.takeIf { id -> id > 0L } }.distinct()
        if (candidateLinkIds.isNotEmpty()) {
            val linksById = dao.getAllLinks().associateBy { it.id }
            val groupedMembers = dao.getAllActive()
                .filter { it.linkId in candidateLinkIds && it.detailType == detailType }
                .groupBy { it.linkId }
            for (linkId in candidateLinkIds) {
                val link = linksById[linkId]
                if (link?.name == "报销关联") continue
                val members = groupedMembers[linkId].orEmpty()
                if (members.size < 2) continue
                val sumCents = members.sumOf { d -> d.amountCents }
                if (sumCents == amountCents) {
                    return AutoDedupResult.Duplicate(members.first().id, "P2:关联明细组汇总命中#${members.first().id}")
                }
            }
        }

        return AutoDedupResult.None
    }
}
