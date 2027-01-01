package com.kelsuita.starroad.auto

import android.content.Context
import androidx.core.content.edit
import com.kelsuita.starroad.data.db.AccountEntity
import org.json.JSONArray
import org.json.JSONObject

data class AutoAssetRule(
    val packageName: String,
    val keyword: String,
    val accountId: Long,
)

object AutoAssetManager {
    private const val PREFS = "starroad_auto_asset_prefs"
    private const val KEY_RULES = "asset_rules_json"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getRules(ctx: Context): List<AutoAssetRule> {
        val raw = prefs(ctx).getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pkg = o.optString("pkg")
                    val kw = o.optString("kw")
                    val id = o.optLong("accountId", 0L)
                    if (kw.isNotBlank() && id > 0L) add(AutoAssetRule(pkg, kw, id))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveRules(ctx: Context, rules: List<AutoAssetRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("pkg", r.packageName)
                    put("kw", r.keyword)
                    put("accountId", r.accountId)
                },
            )
        }
        prefs(ctx).edit { putString(KEY_RULES, arr.toString()) }
    }

    fun addRule(ctx: Context, rule: AutoAssetRule) {
        val cur = getRules(ctx).filterNot { it.packageName == rule.packageName && it.keyword == rule.keyword }
        saveRules(ctx, cur + rule)
    }

    fun updateRule(ctx: Context, oldRule: AutoAssetRule, newRule: AutoAssetRule) {
        val cur = getRules(ctx)
            .filterNot { it == oldRule || (it.packageName == newRule.packageName && it.keyword == newRule.keyword) }
        saveRules(ctx, cur + newRule)
    }

    fun importFromXiaoxing(ctx: Context, pairs: List<Pair<String, Long>>): Int {
        if (pairs.isEmpty()) return 0
        val existing = getRules(ctx).toMutableList()
        var added = 0
        for ((kwRaw, accId) in pairs) {
            val kw = kwRaw.trim()
            if (kw.isEmpty() || accId <= 0L) continue
            if (existing.none { it.packageName.isBlank() && it.keyword.equals(kw, ignoreCase = true) }) {
                existing.add(AutoAssetRule(packageName = "", keyword = kw, accountId = accId))
                added++
            }
        }
        if (added > 0) saveRules(ctx, existing)
        return added
    }

    fun removeRule(ctx: Context, rule: AutoAssetRule) {
        val cur = getRules(ctx).filterNot { it == rule }
        saveRules(ctx, cur)
    }

    /**
     * Match Starroad account ID from package name + extracted asset/screen text.
     * Priority: 1. Custom exact/multi-keyword rule -> 2. Account name / card last-4 fuzzy match -> 3. 0L (fallback default).
     */
    fun matchAccountId(
        ctx: Context,
        packageName: String,
        text: String,
        accounts: List<AccountEntity>,
    ): Long {
        if (!AutoTrackConfig.isAutoAssetEnabled(ctx)) return 0L
        return testMatchAccountId(ctx, packageName, text, accounts)
    }

    fun testMatchAccountId(
        ctx: Context,
        packageName: String,
        text: String,
        accounts: List<AccountEntity>,
    ): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 0L

        val rules = getRules(ctx)
        for (r in rules) {
            val pkgOk = r.packageName.isBlank() || r.packageName == packageName
            if (!pkgOk) continue
            val keywords = r.keyword.split(',', '，', '、', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (keywords.any { clean.contains(it, ignoreCase = true) }) {
                if (accounts.any { it.id == r.accountId && it.isDeleted == 0 }) {
                    return r.accountId
                }
            }
        }

        val active = accounts.filter { it.isDeleted == 0 && it.isHidden == 0 }
        // Match by card number tail (4 digits) first
        for (acc in active) {
            val card = acc.cardNum?.trim().orEmpty()
            if (card.length >= 4 && clean.contains(card.takeLast(4))) return acc.id
        }
        // Match by account name (prefer longer exact name)
        val sortedByNameLen = active.sortedByDescending { it.name.length }
        for (acc in sortedByNameLen) {
            if (acc.name.length >= 2 && clean.contains(acc.name, ignoreCase = true)) return acc.id
        }
        // Wallet alias fallback (e.g. WeChat parser outputs "微信钱包", while Starroad account may be "微信零钱")
        val aliases = walletAliasesFor(clean)
        if (aliases.isNotEmpty()) {
            for (alias in aliases) {
                active.firstOrNull { it.name.equals(alias, ignoreCase = true) }?.let { return it.id }
            }
            for (acc in sortedByNameLen) {
                if (acc.name.length >= 2 && aliases.any { acc.name.contains(it, ignoreCase = true) }) {
                    return acc.id
                }
            }
        }
        return 0L
    }

    private fun walletAliasesFor(clean: String): List<String> = when (clean) {
        "微信钱包", "零钱", "微信零钱" -> listOf("微信钱包", "微信零钱", "零钱", "微信")
        "微信商家账户" -> listOf("微信商家账户", "微信商家", "微信收款", "微信钱包", "微信零钱")
        "零钱通" -> listOf("零钱通", "微信零钱通")
        "理财通" -> listOf("理财通", "腾讯理财通")
        "QQ钱包" -> listOf("QQ钱包", "QQ零钱")
        "支付宝", "账户余额", "余额" -> listOf("支付宝", "支付宝余额")
        "余额宝" -> listOf("余额宝", "支付宝余额宝")
        "余利宝" -> listOf("余利宝", "网商余利宝")
        "花呗" -> listOf("花呗", "蚂蚁花呗")
        "支付宝小荷包" -> listOf("支付宝小荷包", "小荷包")
        "网商银行" -> listOf("网商银行", "网商")
        "抖音零钱" -> listOf("抖音零钱", "抖音钱包", "抖音支付")
        "抖音月付" -> listOf("抖音月付", "抖音分期")
        "抖音支付" -> listOf("抖音支付", "抖音零钱", "抖音钱包")
        "美团零钱" -> listOf("美团零钱", "美团钱包")
        "美团月付" -> listOf("美团月付")
        "京东白条" -> listOf("京东白条", "白条")
        "京东小金库" -> listOf("京东小金库", "小金库")
        "京东钱包" -> listOf("京东钱包", "京东余额")
        "京东金融" -> listOf("京东金融", "京东小金库")
        "多多钱包" -> listOf("多多钱包", "拼多多钱包", "多多支付")
        "云闪付" -> listOf("云闪付", "银联云闪付")
        "数字人民币" -> listOf("数字人民币", "数币")
        else -> emptyList()
    }
}
