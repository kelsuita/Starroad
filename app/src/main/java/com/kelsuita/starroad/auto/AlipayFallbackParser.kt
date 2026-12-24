package com.kelsuita.starroad.auto

import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated Alipay fallback parser ported from Tally's battle-tested `handleAlipayBillDetailPage`
 * and `handleAlipayPaySuccessPage`. Used when declarative [A11yRuleEngine] rules miss variant
 * Alipay layouts (e.g. `支出XX元`, `收入XX元`, `商家订单号`, `交易详情`, `付款成功` without `¥`).
 */
internal object AlipayFallbackParser {
    private val AMOUNT_YUAN_REGEX = Regex("^[+-]?\\d[\\d,]*(?:\\.\\d{1,2})?元$")
    private val AMOUNT_NUM_REGEX = Regex("^[-+]?\\d[\\d,]*(?:\\.\\d{1,2})?$")
    private val PAY_SUCCESS_AMOUNT_REGEX = Regex("^\\d[\\d,]*(?:\\.\\d{1,2})?$")

    fun parse(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        if (snapshot.packageName != "com.eg.android.AlipayGphone" || snapshot.nodes.isEmpty()) {
            return null
        }
        return parseBillDetail(snapshot) ?: parsePaySuccess(snapshot)
    }

    private fun parseBillDetail(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        val texts = snapshot.nodes.map { it.displayText.trim() }.filter { it.isNotEmpty() }
        if (texts.isEmpty()) return null

        var isBillDetail = false
        var merchantInfo = ""
        var fallbackTitle = ""
        var timeString = ""
        var paymentMethod = ""
        var amount = -1.0
        var txType = A11yRule.TX_TYPE_EXPENSE

        for (i in texts.indices) {
            val content = texts[i]

            if (content == "账单详情" || content == "商家订单号" || content == "订单号" ||
                content == "交易详情" || content == "交易订单号" || content == "交易成功"
            ) {
                isBillDetail = true
            }

            var amountFoundThisTurn = false
            if (amount < 0) {
                when {
                    content.startsWith("支出") && content.endsWith("元") -> {
                        val cleaned = content.removePrefix("支出").removeSuffix("元").replace(",", "").trim()
                        cleaned.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                            amount = it
                            txType = A11yRule.TX_TYPE_EXPENSE
                            amountFoundThisTurn = true
                        }
                    }
                    content.startsWith("收入") && content.endsWith("元") -> {
                        val cleaned = content.removePrefix("收入").removeSuffix("元").replace(",", "").trim()
                        cleaned.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                            amount = it
                            txType = A11yRule.TX_TYPE_INCOME
                            amountFoundThisTurn = true
                        }
                    }
                    AMOUNT_YUAN_REGEX.matches(content) -> {
                        val cleaned = content.removeSuffix("元").replace("+", "").replace(",", "").trim()
                        cleaned.toDoubleOrNull()?.takeIf { abs(it) > 0 }?.let {
                            txType = if (content.startsWith("+")) A11yRule.TX_TYPE_INCOME else A11yRule.TX_TYPE_EXPENSE
                            amount = abs(it)
                            amountFoundThisTurn = true
                        }
                    }
                    AMOUNT_NUM_REGEX.matches(content) && content != "0" && content != "1" &&
                        (content.startsWith("+") || content.startsWith("-") || content.contains(".")) -> {
                        val cleaned = content.replace("+", "").replace("-", "").replace(",", "").trim()
                        cleaned.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                            txType = if (content.startsWith("+")) A11yRule.TX_TYPE_INCOME else A11yRule.TX_TYPE_EXPENSE
                            amount = it
                            amountFoundThisTurn = true
                        }
                    }
                }
            }

            if (amountFoundThisTurn && i > 0 && fallbackTitle.isEmpty()) {
                val prev = texts[i - 1]
                if (!prev.contains("账单详情") && !prev.contains("返回")) {
                    fallbackTitle = prev
                }
            }

            if ((content == "付款方式" || content == "支付方式") && paymentMethod.isEmpty()) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }

            if (content == "商品说明" || content == "收款方全称" || content == "管理自动扣款" ||
                content == "交易说明" || content == "交易详情" || content == "转账备注"
            ) {
                for (j in (i + 1) until minOf(texts.size, i + 5)) {
                    val next = texts[j]
                    if (next.contains("!!") || next.startsWith("O1CN")) continue
                    if (merchantInfo.isEmpty() || content == "商品说明" || content == "交易说明" ||
                        content == "交易详情" || content == "转账备注"
                    ) {
                        merchantInfo = next
                    }
                    break
                }
            }

            if ((content == "支付时间" || content == "创建时间" || content == "收款时间") && timeString.isEmpty()) {
                for (j in (i + 1) until minOf(texts.size, i + 4)) {
                    val next = texts[j]
                    if (next.contains("-") && next.contains(":")) {
                        timeString = next
                        break
                    }
                }
            }

            if (content.endsWith("免密支付") && merchantInfo.isEmpty()) {
                merchantInfo = content
            }
        }

        if (!isBillDetail || amount <= 0.0) return null

        val remark = merchantInfo.ifBlank { fallbackTitle }.ifBlank { "支付宝账单" }
        val timeMs = parseTime(timeString)
        val syntheticRule = A11yRule(
            id = "fallback_alipay_bill_detail",
            name = "支付宝 · 账单详情（智能适配）",
            packageName = snapshot.packageName,
            cooldownSeconds = 4,
        )
        return A11yRuleEngine.MatchResult(
            rule = syntheticRule,
            amount = amount,
            txType = txType,
            remark = remark,
            assetText = paymentMethod.ifBlank { "支付宝" },
            timeMillis = timeMs,
            timeRaw = timeString,
            fixedCategory = "",
        )
    }

    private fun parsePaySuccess(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        val texts = snapshot.nodes.map { it.displayText.trim() }.filter { it.isNotEmpty() }
        if (texts.isEmpty()) return null

        var isPaySuccess = false
        var payeeName = ""
        var paymentMethod = ""
        var amount = -1.0

        for (i in texts.indices) {
            val content = texts[i]
            if (content == "支付成功" || content.startsWith("支付成功")) {
                isPaySuccess = true
            }
            if (isPaySuccess && amount < 0 && PAY_SUCCESS_AMOUNT_REGEX.matches(content)) {
                val parsed = content.replace(",", "").toDoubleOrNull()
                if (parsed != null && parsed > 0) {
                    amount = parsed
                    for (j in (i + 1) until texts.size) {
                        val next = texts[j]
                        if (!next.contains("￥") && !next.contains("¥") && !next.startsWith("-")) {
                            payeeName = next
                            break
                        }
                    }
                }
            }
            if ((content == "付款方式" || content == "支付方式") && paymentMethod.isEmpty()) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if (content == "收款方" && payeeName.isEmpty()) {
                texts.getOrNull(i + 1)?.let { payeeName = it }
            }
        }

        if (!isPaySuccess || amount <= 0.0) return null

        val syntheticRule = A11yRule(
            id = "fallback_alipay_pay_success",
            name = "支付宝 · 支付成功（智能适配）",
            packageName = snapshot.packageName,
            cooldownSeconds = 4,
        )
        return A11yRuleEngine.MatchResult(
            rule = syntheticRule,
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = payeeName.ifBlank { "支付宝支付" },
            assetText = paymentMethod.ifBlank { "支付宝" },
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun parseTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).parse(raw)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
