package com.kelsuita.starroad.auto

import com.kelsuita.starroad.auto.AutoParserCommon.ParsedBillModel
import com.kelsuita.starroad.auto.AutoParserCommon.extractFirstNumber
import com.kelsuita.starroad.auto.AutoParserCommon.isValidAmount
import com.kelsuita.starroad.auto.AutoParserCommon.parseAmountDouble
import com.kelsuita.starroad.auto.AutoParserCommon.parseDateTime
import com.kelsuita.starroad.auto.AutoParserCommon.q
import com.kelsuita.starroad.auto.AutoParserCommon.w

/**
 * Branch-by-branch UnionPay (`com.unionpay`) accessibility parser covering:
 * - Flow 4 (`U(L, 1)`): scan/QR payment result page (`U1..U5`, bracket-split account merge, `-¥` / `原价` discount)
 * - Flow 5 (`V(L, 0)`): bill/transaction/transfer/transit detail with `expandUnionPayLabels()`
 *   inline-text splitter and full aligned tag table.
 */
internal object UnionPayFallbackParser {
    const val UNIONPAY_PACKAGE = "com.unionpay"
    const val RULE_ID_PAY = "unionpay_flow4_pay"
    const val RULE_ID_BILL = "unionpay_flow5_bill"

    private val INLINE_SPLIT_LABELS = listOf(
        "云闪付交易详情", "实付金额（元）", "实收金额（元）", "实付金额(元)", "实收金额(元)",
        "商户订单号", "交易流水号", "付款凭证号", "信用卡卡号", "收款方附言",
        "付款卡号", "收款卡号", "对方卡号", "转入卡号", "信用卡号", "优惠抵扣", "优惠信息",
        "商户名称", "乘车线路", "乘车信息", "订单时间", "扣款时间", "交易时间", "创建时间",
        "交易类型", "交易类别", "支付方式", "付款方式", "收款方式", "退款方式",
        "订单金额", "支出金额", "收入金额", "转出金额", "订单编号", "订单状态",
        "订单信息", "订单详情", "交易详情", "账单详情", "银行名称", "手机号码",
        "付款卡", "收款卡", "收款方", "付款方", "收款人", "用户号", "来自于",
    ).sortedByDescending { it.length }

    fun parse(snapshot: A11yNodeSnapshot): A11yRuleEngine.MatchResult? {
        if (snapshot.packageName != UNIONPAY_PACKAGE) return null
        val list = snapshot.effectiveLeafTexts()
        if (list.isEmpty()) return null
        val act = snapshot.activityName

        return when {
            isPayScene(act, list) -> parsePayPage(list)?.toMatchResult(
                pkg = UNIONPAY_PACKAGE,
                ruleId = RULE_ID_PAY,
                ruleName = "云闪付 · 支付",
                defaultRemark = "云闪付消费",
            )

            isBillScene(list) -> parseBillPage(list)?.toMatchResult(
                pkg = UNIONPAY_PACKAGE,
                ruleId = RULE_ID_BILL,
                ruleName = "云闪付 · 账单详情",
                defaultRemark = "云闪付账单",
            )

            else -> null
        }
    }

    // ==================== Flow 4 / 5 Detectors (§3.3) ====================

    private fun isPayScene(act: String, list: List<String>): Boolean {
        if (act.endsWith("UPActivityScan") || act.endsWith("UPActivityPaymentQrCodeOut")) return true
        if (list.w("支付成功") && list.w("付款方式")) return true
        if (list.w("订单信息") && list.w("付款方式") && (list.q("¥") || list.q("￥"))) return true
        return false
    }

    private fun isBillScene(list: List<String>): Boolean {
        if (list.w("订单详情") || list.w("交易详情") || list.w("账单详情") ||
            list.w("云闪付交易详情") || list.w("银联交易详情")
        ) {
            return true
        }
        if (list.w("当前状态") && list.q("金额") && list.q("时间")) return true
        if (list.w("卡号") && list.w("交易时间") && list.w("交易类别")) return true
        if (list.w("商户名称") && list.w("卡号") && list.q("时间")) return true
        if (list.w("转出成功") && list.w("创建时间")) return true
        return false
    }

    // ==================== Flow 4: Pay Page U(L, 1) ====================

    private fun parsePayPage(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                // U1: first ¥ amount
                !model.hasAmount && (s.contains("¥") || s.contains("￥")) -> {
                    val cand = s.replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        if (i - 1 > 0 && list[i - 1] != "支付成功") {
                            model.remark = list[i - 1]
                        }
                    }
                }

                // U2: 订单信息
                s == "订单信息" && hasNext -> {
                    model.remark = list[i + 1]
                    i += 2
                    continue
                }

                // U3: 付款方式 (merge split bracket tokens ending with ']')
                s == "付款方式" && hasNext -> {
                    val p1 = list[i + 1]
                    var acc = p1
                    var consumed = 2
                    val p2 = list.getOrNull(i + 2)
                    val p3 = list.getOrNull(i + 3)
                    when {
                        p2 != null && p2.endsWith("]") -> {
                            acc += p2
                            consumed = 3
                        }

                        p2 != null && p3 != null && p3.endsWith("]") -> {
                            acc += p2 + p3
                            consumed = 4
                        }
                    }
                    model.account = acc
                    if (model.hasAmount) {
                        return finalizeUnionPay(model)
                    }
                    i += consumed
                    continue
                }

                // U4: -¥ discount
                model.hasAmount && (s.startsWith("-¥") || s.startsWith("-￥")) &&
                    model.detailType == 0 && model.preferentialYuan == 0.0 -> {
                    val cand = s.removePrefix("-¥").removePrefix("-￥").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.preferentialYuan = parseAmountDouble(cand)
                    }
                }

                // U5: 原价 discount
                model.hasAmount && s == "原价" && hasNext && model.preferentialYuan == 0.0 -> {
                    val cand = list[i + 1].replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        val orig = parseAmountDouble(cand)
                        if (orig > model.amount) {
                            model.preferentialYuan = orig - model.amount
                        }
                    }
                    i += 2
                    continue
                }
            }
            i += 1
        }
        return finalizeUnionPay(model)
    }

    // ==================== Flow 5: Bill Detail V(L, 0) ====================

    internal fun expandUnionPayLabels(raw: List<String>): List<String> {
        val out = ArrayList<String>(raw.size + 8)
        for (item in raw) {
            val trimmed = item.trim()
            if (trimmed.isEmpty()) continue
            var matched = false
            // If item contains multiple inline labels (e.g. "订单时间2026-... 商户名称..."), split first
            var cursor = trimmed
            val segments = mutableListOf<String>()
            var hitCount = 0
            while (cursor.isNotEmpty()) {
                var bestIdx = Int.MAX_VALUE
                var bestLabel: String? = null
                for (label in INLINE_SPLIT_LABELS) {
                    val idx = cursor.indexOf(label)
                    if (idx >= 0 && (idx < bestIdx || (idx == bestIdx && label.length > (bestLabel?.length ?: 0)))) {
                        bestIdx = idx
                        bestLabel = label
                    }
                }
                if (bestLabel == null) {
                    if (hitCount > 0) {
                        val tail = cursor.trim()
                        if (tail.isNotEmpty()) segments.add(tail)
                    }
                    break
                }
                if (bestIdx > 0) {
                    val prefix = cursor.substring(0, bestIdx).trim()
                    if (prefix.isNotEmpty()) segments.add(prefix)
                }
                segments.add(bestLabel)
                cursor = cursor.substring(bestIdx + bestLabel.length).trimStart(' ', ':', '：')
                hitCount++
            }
            if (hitCount > 0 && segments.size > 1) {
                out.addAll(segments)
                matched = true
            }
            if (!matched) {
                out.add(trimmed)
            }
        }
        return out
    }

    private fun parseBillPage(rawList: List<String>): ParsedBillModel? {
        if (!rawList.q("时间")) return null
        val list = expandUnionPayLabels(rawList)
        val model = ParsedBillModel(detailType = 0)
        var prevText: String? = null
        var swappedIn = false

        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size

            when {
                // 3.2.1 Detail header + title + amount
                (s == "账单详情" || s == "云闪付交易详情") && i + 2 < list.size && list[i + 2].contains(".") -> {
                    val amtStr = list[i + 2]
                    val cand = amtStr.replace("¥", "").replace("￥", "").replace("-", "").replace("+", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        val title = list[i + 1]
                        model.remark = title
                        when {
                            title.startsWith("还款") || title.startsWith("转账") || title.startsWith("收到转账") -> {
                                model.detailType = 2
                            }

                            title == "转给本人" -> {
                                model.detailType = 2
                                model.remark = "云闪付转账"
                            }

                            amtStr.startsWith("+") -> {
                                model.detailType = 1
                            }
                        }
                        prevText = title
                        i += 3
                        continue
                    }
                }

                // 3.2.2 Amount tags
                (s == "支出金额" || s == "订单金额") && !model.hasAmount && hasNext -> {
                    val v = cleanAmount(list[i + 1])
                    if (isValidAmount(v)) model.setAmount(v)
                    i += 2
                    continue
                }

                (s == "实付金额（元）" || s == "实付金额(元)") && hasNext -> {
                    val v = cleanAmount(list[i + 1])
                    if (isValidAmount(v)) model.setAmount(v)
                    i += 2
                    continue
                }

                (s == "收入金额" || s == "实收金额（元）" || s == "实收金额(元)") && hasNext -> {
                    val v = cleanAmount(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 1
                    }
                    i += 2
                    continue
                }

                s == "转出金额" && !model.hasAmount && hasNext -> {
                    val v = cleanAmount(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 2
                    }
                    i += 2
                    continue
                }

                s == "转出成功" && i > 0 -> {
                    val prev = list[i - 1]
                    if (prev.contains("¥") || prev.contains("￥")) {
                        val v = extractFirstNumber(prev)
                        if (isValidAmount(v)) {
                            model.setAmount(v!!)
                            model.shop = "云闪付转账"
                        }
                    }
                }

                // Discount tags
                s == "优惠信息" && hasNext -> {
                    val cand = listOfNotNull(list.getOrNull(i + 2), list.getOrNull(i + 1))
                        .firstOrNull { it.contains("¥") || it.contains("￥") }
                        ?.let { extractFirstNumber(it.substringAfter("¥", it.substringAfter("￥", it))) }
                    if (isValidAmount(cand)) {
                        model.preferentialYuan = parseAmountDouble(cand)
                    }
                }

                s == "优惠抵扣" && hasNext -> {
                    val rawVal = list[i + 1]
                    val cleaned = rawVal.substringAfter("¥", rawVal.substringAfter("￥", rawVal))
                        .replace("元", "").replace("-", "").replace(",", "").trim()
                    val v = extractFirstNumber(cleaned)
                    if (isValidAmount(v)) {
                        model.preferentialYuan = parseAmountDouble(v)
                    }
                    i += 2
                    continue
                }

                s == "原价" && model.hasAmount && model.detailType == 0 && hasNext -> {
                    val v = cleanAmount(list[i + 1])
                    if (isValidAmount(v)) {
                        val orig = parseAmountDouble(v)
                        if (orig > model.amount) model.preferentialYuan = orig - model.amount
                    }
                    i += 2
                    continue
                }

                // 3.2.3 Account / card tags
                s == "卡号" && hasNext -> {
                    var acc = list[i + 1].replace("尾号", "").trim()
                    var consumed = 2
                    val next2 = list.getOrNull(i + 2)
                    if (next2 != null && next2.contains("****")) {
                        acc += next2
                        consumed = 3
                    }
                    model.account = acc
                    i += consumed
                    continue
                }

                (s == "对方卡号" || s == "转入卡号") && hasNext -> {
                    var acc2 = list[i + 1].replace("尾号", "").trim()
                    var consumed = 2
                    val next2 = list.getOrNull(i + 2)
                    if (next2 != null && next2.contains("****")) {
                        acc2 += next2
                        consumed = 3
                    }
                    model.detailType = 2
                    model.account2 = acc2
                    i += consumed
                    continue
                }

                (s == "付款方式" || s == "支付方式" || s == "付款卡" || s == "付款卡号" || s == "退款方式" || s == "来自于") && hasNext -> {
                    model.account = list[i + 1]
                    i += 2
                    continue
                }

                s == "银行名称" && model.account.isNullOrBlank() && hasNext -> {
                    model.account = list[i + 1]
                    i += 2
                    continue
                }

                (s == "信用卡号" || s == "信用卡卡号" || s == "收款方式" || s == "收款卡" || s == "收款卡号") && hasNext -> {
                    if (s == "收款卡" && model.detailType == 1) {
                        model.account = list[i + 1]
                    } else {
                        model.account2 = list[i + 1]
                        if (model.account == null) model.account = ""
                    }
                    i += 2
                    continue
                }

                s == "收款人" && model.account2.isNullOrBlank() && hasNext -> {
                    model.account2 = list[i + 1]
                    i += 2
                    continue
                }

                s == "入账" && !swappedIn && (!model.account.isNullOrBlank() || !model.account2.isNullOrBlank()) -> {
                    val tmp = model.account
                    model.account = model.account2
                    model.account2 = tmp
                    swappedIn = true
                }

                // 3.2.4 Merchant / counterparty / remark / transit
                s == "商户名称" && hasNext -> {
                    val v = list[i + 1]
                    model.shop = v
                    if (model.remark.isNullOrBlank()) model.remark = v
                    if (v.contains("信用卡还款")) model.detailType = 2
                    i += 2
                    continue
                }

                s == "收款方" && hasNext -> {
                    val v = list[i + 1]
                    if (model.detailType == 0) {
                        model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                    }
                    i += 2
                    continue
                }

                s == "付款方" && hasNext -> {
                    val v = list[i + 1]
                    if (prevText != null && prevText == v && model.detailType != 2) {
                        model.detailType = 2
                        model.remark = "云闪付转账"
                        model.shop = "云闪付转账"
                    }
                    i += 2
                    continue
                }

                (s == "附言" || s == "收款方附言") && hasNext -> {
                    val v = list[i + 1]
                    if (v != "无" && v.isNotBlank()) {
                        if (model.remark == "微信零钱提现") {
                            model.account = "微信钱包"
                        }
                        model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                    }
                    i += 2
                    continue
                }

                s == "乘车线路" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = v
                    model.shop = if (v.contains("地铁") || v.contains("轨道")) "地铁" else "公交"
                    i += 2
                    continue
                }

                s == "乘车信息" && hasNext -> {
                    val v = list[i + 1]
                    model.shop = if (v.contains("地铁") || v.contains("轨道")) "地铁" else "公交"
                    if (model.remark.isNullOrBlank()) model.remark = v
                    i += 2
                    continue
                }

                s == "交易类型" && hasNext -> {
                    val v = list[i + 1]
                    if (model.remark.isNullOrBlank()) model.remark = v
                    if (v == "信用卡还款") model.detailType = 2
                    i += 2
                    continue
                }

                (s == "订单信息" || s == "订单详情" || s == "交易详情" || s == "交易类别" || s == "分类" || s == "商品") && hasNext -> {
                    val v = list[i + 1]
                    if (v.isNotBlank() && v != "账单详情" && v != "交易详情") {
                        model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                    }
                    i += 2
                    continue
                }

                // 3.2.5 Time tags
                (s == "创建时间" || s == "交易时间" || s == "订单时间" || s == "扣款时间" || s == "时间") && hasNext -> {
                    val raw = list[i + 1].substringAfter("|").trim()
                    var parsed = parseDateTime(
                        raw,
                        "yyyy-MM-dd HH:mm:ss",
                        "yyyy年MM月dd日 HH:mm:ss",
                        "yyyy/MM/dd HH:mm:ss",
                        "yyyy-MM-dd HH:mm",
                    )
                    var consumed = 2
                    if (parsed <= 0L && i + 2 < list.size) {
                        val joined = "$raw ${list[i + 2].trim()}"
                        parsed = parseDateTime(joined, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                        if (parsed > 0L) consumed = 3
                    }
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += consumed
                    continue
                }

                // Fallback standalone signed/yen amount if no header/tag captured it yet
                !model.hasAmount && (s.startsWith("-") || s.startsWith("+") || s.startsWith("¥") || s.startsWith("￥")) && s.contains(".") -> {
                    val cand = cleanAmount(s)
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        if (s.startsWith("+")) model.detailType = 1
                    }
                }
            }

            if (s.contains("地铁") || s.contains("轨道")) {
                if (model.shop.isNullOrBlank()) model.shop = "地铁"
            } else if (s.contains("公交")) {
                if (model.shop.isNullOrBlank()) model.shop = "公交"
            }
            prevText = s
            i += 1
        }

        return finalizeUnionPay(model)
    }

    private fun finalizeUnionPay(model: ParsedBillModel): ParsedBillModel? {
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark
        }
        if (model.preferentialYuan > 0.0 && model.detailType == 2) {
            model.handlingFeeYuan = -model.preferentialYuan
            model.preferentialYuan = 0.0
        }
        return model
    }

    private fun cleanAmount(raw: String): String =
        raw.replace("¥", "").replace("￥", "").replace("元", "").replace("+", "").replace("-", "").replace(",", "").trim()
}
