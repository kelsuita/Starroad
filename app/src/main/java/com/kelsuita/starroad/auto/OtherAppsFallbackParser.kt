package com.kelsuita.starroad.auto

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Dedicated fallback parsers ported from Tally's `SelectToSpeakService` for:
 * - Pinduoduo (`com.xunmeng.pinduoduo`): payment success & order detail
 * - JD (`com.jingdong.app.mall`): payment success
 * - Meituan (`com.sankuai.meituan`): payment success
 * - Douyin (`com.ss.android.ugc.aweme`): payment success
 * - DouShengSheng (`com.ss.android.ugc.lifeservices`): payment success
 * - UnionPay (`com.unionpay`): payment success & bill detail
 * - Qwen (`com.aliyun.tongyi`): payment confirm
 */
internal object OtherAppsFallbackParser {
    private val YEN_AMOUNT_REGEX = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val PLAIN_AMOUNT_REGEX = Regex("^[-+]?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*元?$")

    fun parse(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        if (snapshot.nodes.isEmpty()) return null
        val texts = snapshot.nodes.map { it.displayText.trim() }.filter { it.isNotEmpty() }
        if (texts.isEmpty()) return null

        return when (snapshot.packageName) {
            "com.xunmeng.pinduoduo" -> parsePinduoduo(snapshot.packageName, texts)
            "com.jingdong.app.mall" -> parseSimplePaySuccess(
                pkg = snapshot.packageName,
                texts = texts,
                id = "fallback_jd_pay_success",
                ruleName = "京东 · 支付成功（智能适配）",
                triggers = listOf("支付成功", "付款成功"),
                defaultRemark = "京东购物",
                defaultAsset = "京东支付",
            )
            "com.sankuai.meituan" -> parseSimplePaySuccess(
                pkg = snapshot.packageName,
                texts = texts,
                id = "fallback_meituan_pay_success",
                ruleName = "美团 · 支付成功（智能适配）",
                triggers = listOf("支付成功", "付款成功"),
                defaultRemark = "美团消费",
                defaultAsset = "美团支付",
            )
            "com.ss.android.ugc.aweme" -> parseSimplePaySuccess(
                pkg = snapshot.packageName,
                texts = texts,
                id = "fallback_douyin_payment",
                ruleName = "抖音 · 支付成功（智能适配）",
                triggers = listOf("支付成功", "付款成功"),
                defaultRemark = "抖音支付",
                defaultAsset = "抖音支付",
            )
            "com.ss.android.ugc.lifeservices" -> parseSimplePaySuccess(
                pkg = snapshot.packageName,
                texts = texts,
                id = "fallback_doushengsheng_payment",
                ruleName = "抖省省 · 支付成功（智能适配）",
                triggers = listOf("支付成功", "付款成功"),
                defaultRemark = "抖省省支付",
                defaultAsset = "抖音支付",
            )
            "com.unionpay" -> parseUnionPay(snapshot.packageName, texts)
            "com.aliyun.tongyi" -> parseSimplePaySuccess(
                pkg = snapshot.packageName,
                texts = texts,
                id = "fallback_qwen_payment",
                ruleName = "通义千问 · 确认付款（智能适配）",
                triggers = listOf("确认付款", "支付成功"),
                defaultRemark = "通义千问",
                defaultAsset = "支付宝",
            )
            else -> null
        }
    }

    private fun parsePinduoduo(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        val hasOrderNo = texts.any { it.contains("订单编号") }
        if (hasOrderNo) {
            var amount = -1.0
            var remark = ""
            var paymentMethod = ""
            var timeRaw = ""
            for (i in texts.indices) {
                val c = texts[i]
                if (amount < 0 && (c.contains("实付") || c.contains("实付款"))) {
                    extractAmount(c)?.let { amount = it }
                        ?: texts.getOrNull(i + 1)?.let { next -> extractAmount(next)?.let { amount = it } }
                }
                if (paymentMethod.isEmpty() && (c == "支付方式" || c == "付款方式")) {
                    texts.getOrNull(i + 1)?.let { paymentMethod = it }
                }
                if (timeRaw.isEmpty() && (c == "下单时间" || c == "成交时间" || c == "支付时间")) {
                    texts.getOrNull(i + 1)?.let { timeRaw = it }
                }
                if (remark.isEmpty() && c.length in 4..40 &&
                    !c.contains("订单编号") && !c.contains("实付") && !c.contains("¥") && !c.contains("￥") &&
                    !c.contains("支付方式") && !c.contains("下单时间") && !c.contains("复制")
                ) {
                    remark = c
                }
            }
            if (amount > 0.0) {
                return A11yRuleEngine.MatchResult(
                    rule = A11yRule(id = "fallback_pdd_order_detail", name = "拼多多 · 订单详情（智能适配）", packageName = pkg, cooldownSeconds = 4),
                    amount = amount,
                    txType = A11yRule.TX_TYPE_EXPENSE,
                    remark = remark.ifBlank { "拼多多订单" },
                    assetText = paymentMethod.ifBlank { "拼多多" },
                    timeMillis = parseDateTime(timeRaw),
                    timeRaw = timeRaw,
                    fixedCategory = "",
                )
            }
        }
        return parseSimplePaySuccess(
            pkg = pkg,
            texts = texts,
            id = "fallback_pdd_payment",
            ruleName = "拼多多 · 支付成功（智能适配）",
            triggers = listOf("支付成功", "拼单成功"),
            defaultRemark = "拼多多购物",
            defaultAsset = "拼多多",
        )
    }

    private fun parseUnionPay(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        val isBillDetail = texts.any { it == "账单详情" || it == "交易详情" || it == "商户名称" || it == "交易时间" }
        if (isBillDetail) {
            var amount = -1.0
            var txType = A11yRule.TX_TYPE_EXPENSE
            var merchant = ""
            var paymentMethod = ""
            var timeRaw = ""
            for (i in texts.indices) {
                val c = texts[i]
                if (amount < 0) {
                    extractAmount(c)?.let {
                        amount = it
                        txType = if (c.trimStart().startsWith("+")) A11yRule.TX_TYPE_INCOME else A11yRule.TX_TYPE_EXPENSE
                    }
                }
                if (merchant.isEmpty() && (c == "商户名称" || c == "收款方" || c == "交易对象")) {
                    texts.getOrNull(i + 1)?.let { merchant = it }
                }
                if (paymentMethod.isEmpty() && (c == "付款方式" || c == "支付方式" || c == "支付卡")) {
                    texts.getOrNull(i + 1)?.let { paymentMethod = it }
                }
                if (timeRaw.isEmpty() && (c == "交易时间" || c == "支付时间")) {
                    texts.getOrNull(i + 1)?.let { timeRaw = it }
                }
            }
            if (amount > 0.0) {
                return A11yRuleEngine.MatchResult(
                    rule = A11yRule(id = "fallback_unionpay_bill_detail", name = "云闪付 · 账单详情（智能适配）", packageName = pkg, cooldownSeconds = 4),
                    amount = amount,
                    txType = txType,
                    remark = merchant.ifBlank { "云闪付账单" },
                    assetText = paymentMethod.ifBlank { "云闪付" },
                    timeMillis = parseDateTime(timeRaw),
                    timeRaw = timeRaw,
                    fixedCategory = "",
                )
            }
        }
        return parseSimplePaySuccess(
            pkg = pkg,
            texts = texts,
            id = "fallback_unionpay_pay_success",
            ruleName = "云闪付 · 付款成功（智能适配）",
            triggers = listOf("付款成功", "支付成功"),
            defaultRemark = "云闪付消费",
            defaultAsset = "云闪付",
        )
    }

    private fun parseSimplePaySuccess(
        pkg: String,
        texts: List<String>,
        id: String,
        ruleName: String,
        triggers: List<String>,
        defaultRemark: String,
        defaultAsset: String,
    ): A11yRuleEngine.MatchResult? {
        val triggerIdx = texts.indexOfFirst { t -> triggers.any { t == it || t.startsWith(it) } }
        if (triggerIdx < 0) return null

        var amount = -1.0
        var merchant = ""
        var paymentMethod = ""

        for (i in texts.indices) {
            val c = texts[i]
            if (amount < 0) {
                extractYenAmount(c)?.let { amount = it }
            }
            if (paymentMethod.isEmpty() && (c == "付款方式" || c == "支付方式")) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if (merchant.isEmpty() && (c == "收款方" || c == "商户" || c == "商家")) {
                texts.getOrNull(i + 1)?.let { merchant = it }
            }
        }
        if (amount < 0) {
            for (i in (triggerIdx + 1) until texts.size) {
                extractAmount(texts[i])?.let {
                    amount = it
                    break
                }
            }
        }
        if (amount <= 0.0) return null

        if (merchant.isEmpty()) {
            for (i in (triggerIdx + 1) until minOf(texts.size, triggerIdx + 5)) {
                val c = texts[i]
                if (triggers.none { c.startsWith(it) } && !c.contains("¥") && !c.contains("￥") &&
                    !PLAIN_AMOUNT_REGEX.matches(c) && c != "完成" && c != "查看订单"
                ) {
                    merchant = c
                    break
                }
            }
        }

        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = id, name = ruleName, packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = merchant.ifBlank { defaultRemark },
            assetText = paymentMethod.ifBlank { defaultAsset },
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun extractYenAmount(text: String): Double? {
        val m = YEN_AMOUNT_REGEX.find(text) ?: return null
        return m.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }
    }

    private fun extractAmount(text: String): Double? {
        extractYenAmount(text)?.let { return it }
        val m = PLAIN_AMOUNT_REGEX.matchEntire(text.trim()) ?: return null
        return m.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }
    }

    private fun parseDateTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss", "yyyy年MM月dd日 HH:mm:ss")
        for (p in patterns) {
            val parsed = runCatching { SimpleDateFormat(p, Locale.CHINA).parse(raw)?.time }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
