package com.kelsuita.starroad.auto

import android.content.Context
import androidx.core.content.edit
import com.kelsuita.starroad.domain.AccountAllocation
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class AutoDraftEntry(
    val id: String = UUID.randomUUID().toString(),
    val bookId: Long,
    val detailType: Int,
    val amountCents: Long,
    val timeMs: Long,
    val bigId: Long,
    val smallId: Long,
    val accountId: Long,
    val account2Id: Long,
    val multiAccounts: List<AccountAllocation> = emptyList(),
    val tagId: Long = 0L,
    val tagIds: List<Long> = emptyList(),
    val shopId: Long,
    val memberId: Long,
    val bx: Int,
    val isNotInclude: Boolean,
    val isReimbursement: Boolean = false,
    val isPre: Boolean = false,
    val currencyId: Int = -1,
    val preferentialCents: Long = 0L,
    val handlingFeeCents: Long = 0L,
    val outIncludeHandlingFee: Boolean = true,
    val interestCents: Long = 0L,
    val borrowDateMs: Long = 0L,
    val remark: String,
    val ruleName: String,
    val img: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val effectiveTagIds: List<Long>
        get() = tagIds.filter { it > 0L }.distinct().ifEmpty {
            if (tagId > 0L) listOf(tagId) else emptyList()
        }
}

/**
 * Lightweight persistent draft box for auto-accounting overlay ("记为草稿").
 */
object AutoDraftManager {
    private const val PREFS = "starroad_auto_drafts"
    private const val KEY_DRAFTS = "drafts_json"
    private const val MAX_DRAFTS = 100
    private val lock = Any()

    fun loadAll(ctx: Context): List<AutoDraftEntry> = synchronized(lock) {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY_DRAFTS, "[]")) }.getOrDefault(JSONArray())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val legacyTagId = o.optLong("tagId", 0L)
                val parsedTagIds = buildList {
                    val tArr = o.optJSONArray("tagIds")
                    if (tArr != null) {
                        for (j in 0 until tArr.length()) {
                            val tid = tArr.optLong(j, 0L)
                            if (tid > 0L) add(tid)
                        }
                    }
                    if (isEmpty() && legacyTagId > 0L) add(legacyTagId)
                }.distinct()
                val parsedMultiAccounts = buildList {
                    val mArr = o.optJSONArray("multiAccounts")
                    if (mArr != null) {
                        for (j in 0 until mArr.length()) {
                            val mo = mArr.optJSONObject(j) ?: continue
                            val aid = mo.optLong("accountId", 0L)
                            val cents = mo.optLong("amountCents", 0L)
                            if (aid > 0L && cents > 0L) {
                                add(AccountAllocation(accountId = aid, amountCents = cents))
                            }
                        }
                    }
                }
                add(
                    AutoDraftEntry(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        bookId = o.optLong("bookId", 1L),
                        detailType = o.optInt("detailType", 0),
                        amountCents = o.optLong("amountCents", 0L),
                        timeMs = o.optLong("timeMs", System.currentTimeMillis()),
                        bigId = o.optLong("bigId", 0L),
                        smallId = o.optLong("smallId", 0L),
                        accountId = o.optLong("accountId", 0L),
                        account2Id = o.optLong("account2Id", 0L),
                        multiAccounts = parsedMultiAccounts,
                        tagId = parsedTagIds.firstOrNull() ?: legacyTagId,
                        tagIds = parsedTagIds,
                        shopId = o.optLong("shopId", 0L),
                        memberId = o.optLong("memberId", 0L),
                        bx = o.optInt("bx", 0),
                        isNotInclude = o.optBoolean("isNotInclude", false),
                        isReimbursement = o.optBoolean("isReimbursement", false),
                        isPre = o.optBoolean("isPre", false),
                        currencyId = o.optInt("currencyId", -1),
                        preferentialCents = o.optLong("preferentialCents", 0L),
                        handlingFeeCents = o.optLong("handlingFeeCents", 0L),
                        outIncludeHandlingFee = o.optBoolean("outIncludeHandlingFee", true),
                        interestCents = o.optLong("interestCents", 0L),
                        borrowDateMs = o.optLong("borrowDateMs", 0L),
                        remark = o.optString("remark"),
                        ruleName = o.optString("ruleName"),
                        img = o.optString("img"),
                        isRead = o.optBoolean("isRead", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    ),
                )
            }
        }
    }

    fun add(ctx: Context, entry: AutoDraftEntry) = synchronized(lock) {
        val list = loadAll(ctx).filterNot { it.id == entry.id }.toMutableList()
        list.add(0, entry)
        saveAllLocked(ctx, list.take(MAX_DRAFTS))
    }

    fun remove(ctx: Context, id: String) = synchronized(lock) {
        if (id.isBlank()) return@synchronized
        val list = loadAll(ctx).filterNot { it.id == id }
        saveAllLocked(ctx, list)
    }

    fun unreadCount(ctx: Context): Int = loadAll(ctx).count { !it.isRead }

    fun markRead(ctx: Context, id: String) = synchronized(lock) {
        if (id.isBlank()) return@synchronized
        val list = loadAll(ctx).map { if (it.id == id) it.copy(isRead = true) else it }
        saveAllLocked(ctx, list)
    }

    fun markAllRead(ctx: Context) = synchronized(lock) {
        val list = loadAll(ctx).map { it.copy(isRead = true) }
        saveAllLocked(ctx, list)
    }

    fun clear(ctx: Context) = synchronized(lock) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { remove(KEY_DRAFTS) }
    }

    private fun saveAllLocked(ctx: Context, list: List<AutoDraftEntry>) {
        val arr = JSONArray()
        for (d in list) {
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("bookId", d.bookId)
                    put("detailType", d.detailType)
                    put("amountCents", d.amountCents)
                    put("timeMs", d.timeMs)
                    put("bigId", d.bigId)
                    put("smallId", d.smallId)
                    put("accountId", d.accountId)
                    put("account2Id", d.account2Id)
                    if (d.multiAccounts.size >= 2) {
                        put(
                            "multiAccounts",
                            JSONArray().apply {
                                d.multiAccounts.forEach { alloc ->
                                    put(
                                        JSONObject().apply {
                                            put("accountId", alloc.accountId)
                                            put("amountCents", alloc.amountCents)
                                        },
                                    )
                                }
                            },
                        )
                    }
                    val effTags = d.effectiveTagIds
                    put("tagId", effTags.firstOrNull() ?: 0L)
                    put("tagIds", JSONArray().apply { effTags.forEach { put(it) } })
                    put("shopId", d.shopId)
                    put("memberId", d.memberId)
                    put("bx", d.bx)
                    put("isNotInclude", d.isNotInclude)
                    put("isReimbursement", d.isReimbursement)
                    put("isPre", d.isPre)
                    put("currencyId", d.currencyId)
                    put("preferentialCents", d.preferentialCents)
                    put("handlingFeeCents", d.handlingFeeCents)
                    put("outIncludeHandlingFee", d.outIncludeHandlingFee)
                    put("interestCents", d.interestCents)
                    put("borrowDateMs", d.borrowDateMs)
                    put("remark", d.remark)
                    put("ruleName", d.ruleName)
                    put("img", d.img)
                    put("isRead", d.isRead)
                    put("createdAt", d.createdAt)
                },
            )
        }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(KEY_DRAFTS, arr.toString()) }
    }
}
