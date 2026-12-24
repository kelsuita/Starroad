package com.kelsuita.starroad.auto

import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated WeChat fallback parser ported from Tally's `SelectToSpeakService` handlers:
 * - Bill detail (`交易单号` / `商户单号`, signed amount, `商品` / `商户全称`, `支付方式`, `支付时间`)
 * - Payment success (`支付成功` + `¥` / `￥` amount + merchant)
 * - Transfer received (`你已收款` + `已存入零钱`, income, Chinese date)
 * - Transfer pending (`待...确认收款` + `¥` amount)
 * - Red packet received (`已存入零钱` + `的红包`, income)
 * - Payment confirm / QR transfer (`立即支付` / `向商家付款` / `转账金额`)
 */
internal object WeChatFallbackParser {
    private val SIGNED_2DEC_REGEX = Regex("^[-+]?\\d[\\d,]*\\.\\d{2}$")
    private val YEN_AMOUNT_REGEX = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val RED_PACKET_AMOUNT_REGEX = Regex("^([0-9][0-9,]*\\.[0-9]{2})\\s*元?$")

    fun parse(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        if (snapshot.packageName != "com.tencent.mm" || snapshot.nodes.isEmpty()) return null
        val texts = snapshot.nodes.map { it.displayText.trim() }.filter { it.isNotEmpty() }
        if (texts.isEmpty()) return null

        return parseBillDetail(snapshot.packageName, texts)
            ?: parseTransferReceived(snapshot.packageName, texts)
            ?: parseTransferPending(snapshot.packageName, texts)
            ?: parseRedPacket(snapshot.packageName, texts)
            ?: parsePaySuccess(snapshot.packageName, texts)
            ?: parsePayConfirm(snapshot.packageName, texts)
    }

    private fun parseBillDetail(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var isBillDetail = false
        var fallbackNote = ""
        var directBelowNote = ""
        var productNote = ""
        var merchantNote = ""
        var timeString = ""
        var paymentMethod = ""
        var amount = -1.0
        var txType = A11yRule.TX_TYPE_EXPENSE

        for (i in texts.indices) {
            val content = texts[i]
            if (content == "交易单号" || content == "商户单号" || content == "转账单号") {
                isBillDetail = true
            }
            if (amount < 0 && SIGNED_2DEC_REGEX.matches(content)) {
                val parsed = content.replace(",", "").toDoubleOrNull()
                if (parsed != null && abs(parsed) > 0) {
                    txType = if (content.startsWith("+") || parsed > 0 && !content.startsWith("-")) {
                        if (content.startsWith("-")) A11yRule.TX_TYPE_EXPENSE else A11yRule.TX_TYPE_INCOME
                    } else {
                        A11yRule.TX_TYPE_EXPENSE
                    }
                    if (content.startsWith("-")) txType = A11yRule.TX_TYPE_EXPENSE
                    amount = abs(parsed)

                    for (j in (i - 1) downTo 0) {
                        val prev = texts[j]
                        if (!prev.contains("支出") && !prev.contains("收入") && prev != "账单详情" && prev != "返回") {
                            fallbackNote = prev
                            break
                        }
                    }
                    texts.getOrNull(i + 1)?.let { next ->
                        if (!next.contains("原价") && !next.contains("优惠") && !next.contains("￥") && !next.contains("¥")) {
                            directBelowNote = next
                        }
                    }
                }
            }
            if ((content == "商品" || content == "商品名称" || content == "转账说明") && productNote.isEmpty()) {
                texts.getOrNull(i + 1)?.let { productNote = it }
            }
            if ((content == "商户全称" || content == "收款方") && merchantNote.isEmpty()) {
                texts.getOrNull(i + 1)?.let { merchantNote = it }
            }
            if ((content == "支付方式" || content == "付款方式" || content == "收款方式" || content == "退款方式") && paymentMethod.isEmpty()) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if ((content == "支付时间" || content == "交易时间" || content == "转账时间" || content == "收款时间" || content == "退款时间") && timeString.isEmpty()) {
                texts.getOrNull(i + 1)?.let { timeString = it }
            }
        }

        if (!isBillDetail || amount <= 0.0) return null

        val remark = listOf(productNote, merchantNote, fallbackNote, directBelowNote)
            .firstOrNull { it.isNotBlank() && it != "已支付" && it != "支付成功" && it != "已收钱" }
            ?: "微信账单"
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_bill_detail", name = "微信 · 账单详情（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = txType,
            remark = remark,
            assetText = paymentMethod.ifBlank { "微信" },
            timeMillis = parseWeChatTime(timeString),
            timeRaw = timeString,
            fixedCategory = "",
        )
    }

    private fun parseTransferReceived(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var isReceived = false
        var amount = -1.0
        var timeString = ""
        var note = ""

        for (i in texts.indices) {
            val content = texts[i]
            if (content.contains("你已收款") || (content.contains("已收款") && texts.any { it.contains("已存入零钱") })) {
                isReceived = true
            }
            if (amount < 0) {
                extractYenAmount(content)?.let { amount = it }
            }
            if ((content == "转账说明" || content == "收款备注") && note.isEmpty()) {
                texts.getOrNull(i + 1)?.let { note = it }
            }
            if ((content == "收款时间" || content == "转账时间") && timeString.isEmpty()) {
                texts.getOrNull(i + 1)?.takeIf { it.contains("年") || it.contains("-") }?.let { timeString = it }
            }
        }

        if (!isReceived || amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_transfer_received", name = "微信 · 转账收款（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_INCOME,
            remark = note.ifBlank { "微信转账收款" },
            assetText = "零钱",
            timeMillis = parseWeChatTime(timeString),
            timeRaw = timeString,
            fixedCategory = "",
        )
    }

    private fun parseTransferPending(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var pendingInfo = ""
        var amount = -1.0
        for (content in texts) {
            if (content.contains("待") && content.contains("确认收款") && pendingInfo.isEmpty()) {
                pendingInfo = content
            }
            if (amount < 0) {
                extractYenAmount(content)?.let { amount = it }
            }
        }
        if (pendingInfo.isEmpty() || amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_transfer_pending", name = "微信 · 转账待收款（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = pendingInfo,
            assetText = "微信",
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun parseRedPacket(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var hasStored = false
        var sender = ""
        var amount = -1.0
        for (content in texts) {
            if (content.contains("已存入零钱")) hasStored = true
            if (content.contains("的红包") && sender.isEmpty()) sender = content
            if (amount < 0) {
                RED_PACKET_AMOUNT_REGEX.matchEntire(content)?.groupValues?.getOrNull(1)
                    ?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { amount = it }
            }
        }
        if (!hasStored || sender.isEmpty() || amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_red_packet", name = "微信 · 红包收款（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_INCOME,
            remark = sender,
            assetText = "零钱",
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun parsePaySuccess(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var isPaySuccess = false
        var merchant = ""
        var paymentMethod = ""
        var amount = -1.0
        for (i in texts.indices) {
            val content = texts[i]
            if (content == "支付成功") {
                isPaySuccess = true
                if (merchant.isEmpty()) {
                    for (j in (i + 1) until texts.size) {
                        val next = texts[j]
                        if (next != "支付成功" && next != "完成" && !next.contains("¥") && !next.contains("￥")) {
                            merchant = next
                            break
                        }
                    }
                }
            }
            if ((content == "付款方式" || content == "支付方式") && paymentMethod.isEmpty()) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if (amount < 0) {
                extractYenAmount(content)?.let { amount = it }
            }
        }
        if (!isPaySuccess || amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_pay_success", name = "微信 · 支付成功（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = merchant.ifBlank { "微信支付" },
            assetText = paymentMethod.ifBlank { "微信" },
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun parsePayConfirm(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var triggerLabel = ""
        var merchant = ""
        var paymentMethod = ""
        var amount = -1.0
        for (i in texts.indices) {
            val content = texts[i]
            if ((content == "立即支付" || content == "向商家付款" || content == "转账金额") && triggerLabel.isEmpty()) {
                triggerLabel = content
            }
            if ((content == "付款给" || content == "转账给" || content == "向商家付款") && merchant.isEmpty()) {
                texts.getOrNull(i + 1)?.takeIf { !it.contains("¥") && !it.contains("￥") }?.let { merchant = it }
            }
            if ((content == "付款方式" || content == "支付方式") && paymentMethod.isEmpty()) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if (amount < 0) {
                extractYenAmount(content)?.let { amount = it }
            }
        }
        if (triggerLabel.isEmpty() || amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "fallback_wechat_pay_confirm", name = "微信 · 付款确认（智能适配）", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = merchant.ifBlank { "微信付款" },
            assetText = paymentMethod.ifBlank { "微信" },
            timeMillis = System.currentTimeMillis(),
            timeRaw = "",
            fixedCategory = "",
        )
    }

    private fun extractYenAmount(text: String): Double? {
        val m = YEN_AMOUNT_REGEX.find(text) ?: return null
        return m.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }
    }

    private fun parseWeChatTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf("yyyy年MM月dd日 HH:mm:ss", "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss")
        for (p in patterns) {
            val parsed = runCatching { SimpleDateFormat(p, Locale.CHINA).parse(raw)?.time }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
