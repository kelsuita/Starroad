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
        when (level) {
            "ERROR" -> Log.e("StarroadAuto", "[$module] $message")
            "WARN" -> Log.w("StarroadAuto", "[$module] $message")
            else -> Log.d("StarroadAuto", "[$module] $message")
        }
        if (!AutoTrackConfig.isLogEnabled(ctx)) return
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

object AutoDedupEngine {
    suspend fun isDuplicate(
        ctx: Context,
        database: StarroadDatabase,
        detailType: Int,
        amountCents: Long,
        timeMs: Long,
    ): Boolean {
        if (!AutoTrackConfig.isDedupEnabled(ctx)) return false
        if (amountCents <= 0L) return false
        val windowMs = AutoTrackConfig.dedupWindowMinutes(ctx) * 60_000L
        val existing = database.detailDao().findPotentialDuplicates(
            detailType = detailType,
            amountCents = amountCents,
            startMs = timeMs - windowMs,
            endMs = timeMs + windowMs,
        )
        return existing.isNotEmpty()
    }
}
