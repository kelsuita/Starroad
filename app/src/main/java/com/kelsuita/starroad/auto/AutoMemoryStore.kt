package com.kelsuita.starroad.auto

import android.content.Context
import androidx.core.content.edit
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.TextNormalizer
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import org.json.JSONArray
import org.json.JSONObject

data class AutoMemoryRecord(
    val key: String,
    val rawText: String,
    val detailType: Int,
    val bookId: Long = 0L,
    val bigId: Long = 0L,
    val smallId: Long = 0L,
    val bigName: String = "",
    val smallName: String = "",
    val accountId: Long = 0L,
    val shopId: Long = 0L,
    val memberId: Long = 0L,
    val tagId: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Persistent Xiaoxing-style merchant/text memory mapping for auto-accounting
 * (book / category / account / shop / member / tag / history remarks),
 * with bidirectional synchronization into [CategoryVectorEngine] so the BGE vector model
 * also generalizes from every remembered category mapping.
 */
object AutoMemoryStore {
    private const val PREFS = "starroad_auto_memory_prefs"
    private const val KEY_RECORDS = "memory_records_json"
    private const val KEY_HISTORY_REMARKS = "history_remarks_json"
    private const val MAX_RECORDS = 500
    private const val MAX_REMARKS = 30
    private val lock = Any()

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun normalizeKey(rawText: String): String {
        val cleaned = TextNormalizer.clean(rawText).trim()
        val base = if (cleaned.length >= 2) cleaned else rawText.trim()
        return base.lowercase().take(64)
    }

    fun loadAll(ctx: Context): List<AutoMemoryRecord> = synchronized(lock) {
        val arr = runCatching { JSONArray(prefs(ctx).getString(KEY_RECORDS, "[]")) }.getOrDefault(JSONArray())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key").trim()
                if (key.isEmpty()) continue
                add(
                    AutoMemoryRecord(
                        key = key,
                        rawText = o.optString("rawText").ifBlank { key },
                        detailType = o.optInt("detailType", 0),
                        bookId = o.optLong("bookId", 0L),
                        bigId = o.optLong("bigId", 0L),
                        smallId = o.optLong("smallId", 0L),
                        bigName = o.optString("bigName"),
                        smallName = o.optString("smallName"),
                        accountId = o.optLong("accountId", 0L),
                        shopId = o.optLong("shopId", 0L),
                        memberId = o.optLong("memberId", 0L),
                        tagId = o.optLong("tagId", 0L),
                        updatedAt = o.optLong("updatedAt", 0L),
                    ),
                )
            }
        }
    }

    fun find(ctx: Context, rawText: String, detailType: Int): AutoMemoryRecord? {
        val key = normalizeKey(rawText)
        if (key.length < 2) return null
        return loadAll(ctx).firstOrNull { it.key == key && it.detailType == detailType }
    }

    /**
     * Records user-confirmed auto-accounting selections into memory and feeds the category mapping
     * into [CategoryVectorEngine] (with strong manual-fix weight when the user changed category)
     * so unseen but semantically similar merchants also benefit.
     */
    suspend fun recordAndSyncVector(
        ctx: Context,
        database: StarroadDatabase,
        rawText: String,
        detailType: Int,
        bookId: Long,
        bigId: Long,
        smallId: Long,
        bigName: String,
        smallName: String,
        accountId: Long,
        shopId: Long,
        memberId: Long,
        tagId: Long,
        userChangedCategory: Boolean,
        detailId: Long = 0L,
    ) {
        val key = normalizeKey(rawText)
        if (key.length >= 2) {
            synchronized(lock) {
                val list = loadAll(ctx)
                    .filterNot { it.key == key && it.detailType == detailType }
                    .toMutableList()
                list.add(
                    0,
                    AutoMemoryRecord(
                        key = key,
                        rawText = rawText.trim().take(128),
                        detailType = detailType,
                        bookId = bookId,
                        bigId = bigId,
                        smallId = smallId,
                        bigName = bigName,
                        smallName = smallName,
                        accountId = accountId,
                        shopId = shopId,
                        memberId = memberId,
                        tagId = tagId,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                saveAllLocked(ctx, list.take(MAX_RECORDS))
            }
        }
        if (rawText.isNotBlank()) {
            recordHistoryRemark(ctx, rawText)
        }
        if (detailType in 0..1 && bigName.isNotBlank() && rawText.isNotBlank()) {
            CategoryVectorEngine.learnSample(
                context = ctx,
                database = database,
                rawText = rawText,
                detailType = detailType,
                bigName = bigName,
                smallName = smallName,
                source = if (userChangedCategory) {
                    CategoryVectorEntity.SOURCE_MANUAL_FIX
                } else {
                    CategoryVectorEntity.SOURCE_A11Y_WEAK
                },
                detailId = detailId,
            )
        }
    }

    suspend fun removeAndSyncVector(
        ctx: Context,
        database: StarroadDatabase,
        key: String,
        detailType: Int,
    ) {
        val removed = synchronized(lock) {
            val all = loadAll(ctx)
            val target = all.firstOrNull { it.key == key && it.detailType == detailType }
            saveAllLocked(ctx, all.filterNot { it.key == key && it.detailType == detailType })
            target
        }
        if (removed != null && detailType in 0..1) {
            val core = TextNormalizer.clean(removed.rawText)
            if (TextNormalizer.isUsable(core)) {
                val hash = TextNormalizer.sha1(core)
                runCatching {
                    database.categoryVectorDao().deleteByHashAndType(
                        hash = hash,
                        type = detailType,
                        modelVersion = VectorConfig.MODEL_VERSION,
                    )
                }
            }
        }
    }

    fun clearAll(ctx: Context) = synchronized(lock) {
        prefs(ctx).edit { remove(KEY_RECORDS) }
    }

    fun loadHistoryRemarks(ctx: Context): List<String> = synchronized(lock) {
        val arr = runCatching { JSONArray(prefs(ctx).getString(KEY_HISTORY_REMARKS, "[]")) }.getOrDefault(JSONArray())
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }

    fun recordHistoryRemark(ctx: Context, remark: String) {
        val clean = remark.trim()
        if (clean.length < 2) return
        synchronized(lock) {
            val list = loadHistoryRemarks(ctx).filterNot { it == clean }.toMutableList()
            list.add(0, clean.take(64))
            val arr = JSONArray()
            list.take(MAX_REMARKS).forEach { arr.put(it) }
            prefs(ctx).edit { putString(KEY_HISTORY_REMARKS, arr.toString()) }
        }
    }

    private fun saveAllLocked(ctx: Context, list: List<AutoMemoryRecord>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().apply {
                    put("key", r.key)
                    put("rawText", r.rawText)
                    put("detailType", r.detailType)
                    put("bookId", r.bookId)
                    put("bigId", r.bigId)
                    put("smallId", r.smallId)
                    put("bigName", r.bigName)
                    put("smallName", r.smallName)
                    put("accountId", r.accountId)
                    put("shopId", r.shopId)
                    put("memberId", r.memberId)
                    put("tagId", r.tagId)
                    put("updatedAt", r.updatedAt)
                },
            )
        }
        prefs(ctx).edit { putString(KEY_RECORDS, arr.toString()) }
    }
}
