package com.kelsuita.starroad.sync

import android.content.Context
import androidx.core.content.edit
import com.kelsuita.starroad.domain.CycleEngine
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

data class HolidayCalendarData(
    val holidays: Set<LocalDate>,
    val makeupWorkdays: Set<LocalDate>,
)

data class HolidaySyncResult(
    val holidayCount: Int,
    val makeupWorkdayCount: Int,
    val errorMessage: String? = null,
)

/**
 * Fetches and caches China official statutory holidays & make-up workdays from free no-key public
 * APIs (`holiday-cn` JSON + `timor.tech` fallback) and feeds them into [CycleEngine].
 */
object ChinaHolidayService {
    private const val PREFS = "starroad_china_holidays_prefs"
    private const val KEY_HOLIDAYS = "holidays_iso"
    private const val KEY_MAKEUPS = "makeups_iso"
    private const val KEY_LAST_SYNC_MS = "last_sync_ms"
    private const val AUTO_SYNC_INTERVAL_MS = 7L * 86_400_000L
    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadCachedIntoEngine(ctx: Context) {
        val p = prefs(ctx)
        val holidays = parseIsoDates(p.getString(KEY_HOLIDAYS, null))
        val makeups = parseIsoDates(p.getString(KEY_MAKEUPS, null))
        if (holidays.isNotEmpty() || makeups.isNotEmpty()) {
            CycleEngine.updateDynamicHolidayCalendar(holidays, makeups)
        }
    }

    fun lastSyncMs(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST_SYNC_MS, 0L)

    fun exportPrefs(ctx: Context): Map<String, String> {
        val p = prefs(ctx)
        val out = LinkedHashMap<String, String>()
        p.getString(KEY_HOLIDAYS, null)?.let { out[KEY_HOLIDAYS] = it }
        p.getString(KEY_MAKEUPS, null)?.let { out[KEY_MAKEUPS] = it }
        out[KEY_LAST_SYNC_MS] = p.getLong(KEY_LAST_SYNC_MS, 0L).toString()
        return out
    }

    fun importPrefs(ctx: Context, values: Map<String, String>) {
        if (values.isEmpty()) return
        prefs(ctx).edit {
            values[KEY_HOLIDAYS]?.let { putString(KEY_HOLIDAYS, it) }
            values[KEY_MAKEUPS]?.let { putString(KEY_MAKEUPS, it) }
            values[KEY_LAST_SYNC_MS]?.toLongOrNull()?.let { putLong(KEY_LAST_SYNC_MS, it) }
        }
        loadCachedIntoEngine(ctx)
    }

    suspend fun syncIfNeeded(
        ctx: Context,
        force: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): HolidaySyncResult = withContext(Dispatchers.IO) {
        loadCachedIntoEngine(ctx)
        val last = lastSyncMs(ctx)
        if (!force && nowMs - last < AUTO_SYNC_INTERVAL_MS) {
            return@withContext HolidaySyncResult(0, 0)
        }
        val year = LocalDate.now(ZoneId.systemDefault()).year
        val years = listOf(year, year + 1)
        val mergedHolidays = LinkedHashSet<LocalDate>()
        val mergedMakeups = LinkedHashSet<LocalDate>()
        var lastErr: String? = null

        for (y in years) {
            val fetched = runCatching { fetchYear(y) }
                .onFailure { lastErr = it.message }
                .getOrNull()
            if (fetched != null) {
                mergedHolidays.addAll(fetched.holidays)
                mergedMakeups.addAll(fetched.makeupWorkdays)
            }
        }

        if (mergedHolidays.isEmpty() && mergedMakeups.isEmpty()) {
            return@withContext HolidaySyncResult(0, 0, lastErr ?: "网络请求失败")
        }

        prefs(ctx).edit {
            putString(KEY_HOLIDAYS, mergedHolidays.sorted().joinToString(",") { it.toString() })
            putString(KEY_MAKEUPS, mergedMakeups.sorted().joinToString(",") { it.toString() })
            putLong(KEY_LAST_SYNC_MS, nowMs)
        }
        CycleEngine.updateDynamicHolidayCalendar(mergedHolidays, mergedMakeups)
        HolidaySyncResult(mergedHolidays.size, mergedMakeups.size)
    }

    private fun fetchYear(year: Int): HolidayCalendarData {
        // 1. Primary: free no-key timor.tech public China holiday API (fast in mainland China)
        val timor = runCatching {
            val body = httpGet("https://timor.tech/api/holiday/year/$year")
            parseTimorJson(body)
        }.getOrNull()
        if (timor != null && (timor.holidays.isNotEmpty() || timor.makeupWorkdays.isNotEmpty())) {
            return timor
        }

        // 2. Fallback: NateScarlet/holiday-cn (State Council official notice JSON)
        val holidayCn = runCatching {
            val body = httpGet("https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/$year.json")
            parseHolidayCnJson(body)
        }.getOrNull()
        if (holidayCn != null && (holidayCn.holidays.isNotEmpty() || holidayCn.makeupWorkdays.isNotEmpty())) {
            return holidayCn
        }

        error("无法获取 $year 年法定节假日数据")
    }

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Starroad/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Parses `https://timor.tech/api/holiday/year/<YEAR>` JSON. */
    internal fun parseTimorJson(raw: String): HolidayCalendarData {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return HolidayCalendarData(emptySet(), emptySet())
        val map = root["holiday"] as? JsonObject ?: return HolidayCalendarData(emptySet(), emptySet())
        val holidays = LinkedHashSet<LocalDate>()
        val makeups = LinkedHashSet<LocalDate>()
        for ((_, value) in map) {
            val obj = value as? JsonObject ?: continue
            val dateStr = (obj["date"] as? JsonPrimitive)?.content ?: continue
            val isOff = (obj["holiday"] as? JsonPrimitive)?.booleanOrNull ?: continue
            val d = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            if (isOff) holidays += d else makeups += d
        }
        return HolidayCalendarData(holidays, makeups)
    }

    /** Parses `https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/<YEAR>.json`. */
    internal fun parseHolidayCnJson(raw: String): HolidayCalendarData {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return HolidayCalendarData(emptySet(), emptySet())
        val days = root["days"] as? JsonArray ?: return HolidayCalendarData(emptySet(), emptySet())
        val holidays = LinkedHashSet<LocalDate>()
        val makeups = LinkedHashSet<LocalDate>()
        for (el in days) {
            val obj = el as? JsonObject ?: continue
            val dateStr = (obj["date"] as? JsonPrimitive)?.content ?: continue
            val isOff = (obj["isOffDay"] as? JsonPrimitive)?.booleanOrNull ?: continue
            val d = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            if (isOff) holidays += d else makeups += d
        }
        return HolidayCalendarData(holidays, makeups)
    }

    private fun parseIsoDates(raw: String?): Set<LocalDate> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
            .toCollection(LinkedHashSet())
    }
}
