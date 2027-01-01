package com.kelsuita.starroad.auto

import com.kelsuita.starroad.domain.AccountAllocation
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Shared pure-Kotlin parsing primitives and normalized output model for Starroad's
 * multi-App accessibility parsers (Alipay, UnionPay, Douyin, JD, Meituan, Pinduoduo,
 * e-CNY, Taobao/Tmall).
 */
internal object AutoParserCommon {
    private val VALID_AMOUNT_REGEX = Regex("^[-+]?\\d+(?:\\.\\d+)?$")
    private val FIRST_NUMBER_REGEX = Regex("\\d+(?:\\.\\d+)?")
    private val PURE_ASCII_NOISE_REGEX =
        Regex("^[a-zA-Z0-9+/=\\-_.*~!@#\$%^&()\\[\\]{}|;:,<>?/\\\\\"'￥¥]+\$")
    private val TRAILING_AMOUNT_REGEX = Regex("\\d+(?:\\.\\d{1,2})?\$")

    data class ParsedBillModel(
        var amount: Double = 0.0,
        var hasAmount: Boolean = false,
        /** 0 = expense, 1 = income, 2 = transfer, 3 = borrow/lend */
        var detailType: Int = 0,
        var account: String? = null,
        var account2: String? = null,
        val multiAccountParts: MutableList<Pair<String, Long>> = mutableListOf(),
        var shop: String? = null,
        var remark: String? = null,
        var timeMillis: Long = 0L,
        var timeRaw: String = "",
        var preferentialYuan: Double = 0.0,
        var handlingFeeYuan: Double = 0.0,
        var outIncludeHandlingFee: Boolean = true,
        var interestYuan: Double = 0.0,
    ) {
        fun setAmount(raw: String) {
            val v = parseAmountDouble(raw)
            if (v > 0.0) {
                amount = v
                hasAmount = true
            }
        }

        fun toMatchResult(
            pkg: String,
            ruleId: String,
            ruleName: String,
            defaultRemark: String,
            cooldownSeconds: Int = 4,
        ): A11yRuleEngine.MatchResult {
            val txType = when (detailType) {
                1 -> A11yRule.TX_TYPE_INCOME
                2 -> A11yRule.TX_TYPE_TRANSFER
                3 -> A11yRule.TX_TYPE_BORROW
                else -> A11yRule.TX_TYPE_EXPENSE
            }
            val primaryAccount = account?.trim().orEmpty().ifBlank {
                multiAccountParts.maxByOrNull { it.second }?.first?.trim().orEmpty()
            }
            val finalRemark = remark?.trim().orEmpty()
                .ifBlank { shop?.trim().orEmpty() }
                .ifBlank { defaultRemark }
            val finalShop = shop?.trim().orEmpty()
            val prefCents = if (detailType == 0) roundCents(preferentialYuan).coerceAtLeast(0L) else 0L
            val feeCents = if (detailType == 2) roundCents(handlingFeeYuan) else 0L
            val intCents = if (detailType == 3) roundCents(interestYuan).coerceAtLeast(0L) else 0L
            return A11yRuleEngine.MatchResult(
                rule = A11yRule(
                    id = ruleId,
                    name = ruleName,
                    packageName = pkg,
                    cooldownSeconds = cooldownSeconds,
                ),
                amount = amount,
                txType = txType,
                remark = finalRemark,
                assetText = primaryAccount,
                targetAssetText = account2?.trim().orEmpty(),
                timeMillis = if (timeMillis > 0L) timeMillis else System.currentTimeMillis(),
                timeRaw = timeRaw,
                fixedCategory = "",
                shopName = finalShop,
                preferentialCents = prefCents,
                handlingFeeCents = feeCents,
                outIncludeHandlingFee = outIncludeHandlingFee,
                interestCents = intCents,
                multiAccountParts = multiAccountParts.toList(),
            )
        }
    }

    fun extractFirstNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return FIRST_NUMBER_REGEX.find(raw.replace(",", ""))?.value
    }

    fun extractTrailingAmount(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return TRAILING_AMOUNT_REGEX.find(raw.replace(",", "").trim())?.value
    }

    fun isValidAmount(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        if (!VALID_AMOUNT_REGEX.matches(trimmed)) return false
        val v = trimmed.toDoubleOrNull() ?: return false
        val absVal = abs(v)
        return absVal > 0.0 && absVal <= 9_999_999.0
    }

    fun isValidNonNegativeAmount(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        if (!VALID_AMOUNT_REGEX.matches(trimmed)) return false
        val v = trimmed.toDoubleOrNull() ?: return false
        val absVal = abs(v)
        return absVal >= 0.0 && absVal <= 9_999_999.0
    }

    fun parseAmountDouble(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        return abs(raw.replace(",", "").trim().toDoubleOrNull() ?: 0.0)
    }

    fun roundCents(yuan: Double): Long = (yuan * 100.0).roundToLong()

    /**
     * Returns true when [raw] looks like an empty string, currency glyph, or pure ASCII
     * code/symbol without spaces (matching `AutoParserBase.i()`).
     */
    fun isNoiseText(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s == "¥" || s == "￥") return true
        if (s.contains(' ')) return false
        return PURE_ASCII_NOISE_REGEX.matches(s)
    }

    fun parseDateTime(raw: String?, vararg patterns: String): Long {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return 0L
        for (p in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(p, Locale.CHINA).apply { isLenient = false }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    fun normalizeWalletToken(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return ""
        val dash = s.indexOf('-')
        return if (dash >= 0) {
            s.substring(0, dash).replace(" ", "")
        } else {
            s.replace(" ", "")
        }
    }

    /**
     * Resolves parsed `(accountName, cents)` multi-account parts into validated [AccountAllocation]s
     * matching Starroad's `DetailValidator` constraints (at least 2 distinct matched accounts whose
     * cents sum exactly to [totalAmountCents]). Returns empty list to fall back to single-account mode
     * if any account cannot be matched or the split does not sum to [totalAmountCents].
     */
    fun resolveMultiAccountAllocations(
        parts: List<Pair<String, Long>>,
        totalAmountCents: Long,
        resolveAccountId: (String) -> Long,
    ): List<AccountAllocation> {
        if (parts.size < 2 || totalAmountCents <= 0L) return emptyList()
        val merged = LinkedHashMap<Long, Long>()
        for ((name, cents) in parts) {
            if (cents <= 0L) return emptyList()
            val accId = resolveAccountId(name.trim())
            if (accId <= 0L) return emptyList()
            merged[accId] = (merged[accId] ?: 0L) + cents
        }
        if (merged.size < 2) return emptyList()
        if (merged.values.sum() != totalAmountCents) return emptyList()
        return merged.entries.map { (id, cents) -> AccountAllocation(accountId = id, amountCents = cents) }
    }

    fun List<String>.w(target: String): Boolean = any { it == target }
    fun List<String>.q(target: String): Boolean = any { it.contains(target) }
    fun List<String>.t(target: String): Boolean = any { it.startsWith(target) }
    fun List<String>.s(target: String): Boolean = any { it.endsWith(target) }
    fun List<String>.D(target: String): Boolean = none { it == target }
    fun List<String>.firstContaining(target: String): Int = indexOfFirst { it.contains(target) }
}
