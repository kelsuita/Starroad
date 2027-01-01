package com.kelsuita.starroad.auto

import com.kelsuita.starroad.auto.AutoParserCommon.D
import com.kelsuita.starroad.auto.AutoParserCommon.ParsedBillModel
import com.kelsuita.starroad.auto.AutoParserCommon.extractFirstNumber
import com.kelsuita.starroad.auto.AutoParserCommon.extractTrailingAmount
import com.kelsuita.starroad.auto.AutoParserCommon.isNoiseText
import com.kelsuita.starroad.auto.AutoParserCommon.isValidAmount
import com.kelsuita.starroad.auto.AutoParserCommon.normalizeWalletToken
import com.kelsuita.starroad.auto.AutoParserCommon.parseAmountDouble
import com.kelsuita.starroad.auto.AutoParserCommon.parseDateTime
import com.kelsuita.starroad.auto.AutoParserCommon.q
import com.kelsuita.starroad.auto.AutoParserCommon.roundCents
import com.kelsuita.starroad.auto.AutoParserCommon.t
import com.kelsuita.starroad.auto.AutoParserCommon.w

/**
 * Stateful session for Taobao / Tmall two-stage payment capture (Flow 16: `K` -> `J` -> `S`).
 */
internal class TaobaoFlowSession {
    @Volatile
    var cachedSnapshot: List<String>? = null

    @Volatile
    var cachedTotalAmount: String? = null

    @Volatile
    var cachedPackage: String? = null

    fun reset() {
        cachedSnapshot = null
        cachedTotalAmount = null
        cachedPackage = null
    }
}

/**
 * Branch-by-branch multi-App accessibility parser covering:
 * - Douyin family (flows 14 / 15): pay page `N(L,1)`, monthly-pay & general bill `N(L,0)`
 * - JD family (flows 8 / 9): pay page `O(L,1)`, bill detail `O(L,0)`
 * - Meituan family (flow 7): pay-result fast path & general bill `P(L,0)`
 * - Pinduoduo (flow 10): bill detail (`M` case 3) + order detail / pay-success fallback
 * - e-CNY (flows 17 / 18): pay page `Q(L,1)` & bill detail `Q(L,0)`
 * - Taobao / Tmall (flow 16): two-stage `K` -> `J` -> `S(pkg, snapshot)`
 * - Qwen (`com.aliyun.tongyi`): legacy simple fallback
 */
internal object OtherAppsFallbackParser {
    val DOUYIN_PACKAGES = setOf(
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.aweme.lite",
        "com.ss.android.ugc.live",
        "com.ss.android.ugc.livelite",
        "com.ss.android.ugc.lifeservices",
    )

    val JD_PACKAGES = setOf(
        "com.jingdong.app.mall",
        "com.jd.jrapp",
        "com.jd.waimai",
    )

    val MEITUAN_PACKAGES = setOf(
        "com.sankuai.meituan",
        "com.sankuai.meituan.takeoutnew",
        "com.sankuai.youxuan",
        "com.dianping.v1",
    )

    val TAOBAO_PACKAGES = setOf(
        "com.taobao.taobao",
        "com.tmall.wireless",
    )

    const val PDD_PACKAGE = "com.xunmeng.pinduoduo"
    const val ECNY_PACKAGE = "cn.gov.pbc.dcep"
    const val QWEN_PACKAGE = "com.aliyun.tongyi"

    private val DOUYIN_SPLIT_PREFIXES = listOf(
        "支付方式", "付款方式", "到账方式", "入账账户", "到账账户",
        "退款方式", "充值方式", "还款方式", "赔付方式", "赔付途径",
        "还款到", "手续费", "优惠金额", "商品说明", "商品订单",
    )

    private val DOUYIN_ACCOUNT_LABELS = setOf(
        "支付方式", "付款方式", "到账方式", "入账账户", "到账账户",
        "退款方式", "充值方式", "还款方式", "赔付方式", "赔付途径", "还款到",
    )

    private val JD_SUCCESS_WORDS_EXACT = setOf(
        "交易成功", "支付成功", "支付成功，处理中", "自动扣款成功", "买入成功",
        "银行处理中", "赎回成功", "充值成功", "退款成功", "还款成功",
        "交易完成", "投保成功", "查看订单状态", "运输中", "派送中",
        "预授权支付成功", "预授权冻结成功", "预授权解冻成功", "转出到账",
    )

    private val YEN_REGEX = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")

    fun parse(
        snapshot: A11yNodeSnapshot,
        taobaoSession: TaobaoFlowSession = TaobaoFlowSession(),
    ): A11yRuleEngine.MatchResult? {
        val pkg = snapshot.packageName
        val list = snapshot.effectiveLeafTexts()
        if (list.isEmpty()) return null
        val act = snapshot.activityName

        return when (pkg) {
            in DOUYIN_PACKAGES -> parseDouyin(pkg, list)
            in JD_PACKAGES -> parseJd(pkg, act, list)
            in MEITUAN_PACKAGES -> parseMeituan(pkg, list)
            PDD_PACKAGE -> parsePinduoduo(pkg, list)
            ECNY_PACKAGE -> parseEcny(pkg, list)
            in TAOBAO_PACKAGES -> parseTaobaoFlow(pkg, act, list, taobaoSession)
            QWEN_PACKAGE -> parseQwen(pkg, list)
            else -> null
        }
    }

    // ==================== 1. Douyin (Flows 14 & 15) ====================

    private fun parseDouyin(pkg: String, rawList: List<String>): A11yRuleEngine.MatchResult? {
        val list = rawList.map { it.replace("\u200b", "").trim() }.filter { it.isNotEmpty() }
        if (list.isEmpty()) return null

        return when {
            isDouyinPayScene(list) -> parseDouyinPay(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "douyin_flow15_pay",
                ruleName = "抖音 · 支付",
                defaultRemark = "抖音订单",
            )

            isDouyinBillScene(list) -> parseDouyinBill(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "douyin_flow14_bill",
                ruleName = "抖音 · 账单详情",
                defaultRemark = "抖音账单",
            )

            else -> null
        }
    }

    private fun isDouyinPayScene(list: List<String>): Boolean =
        list.size >= 3 &&
            (list.q("¥") || list.q("￥")) &&
            (list.q("支付成功") || list.q("购买成功")) &&
            (list.w("完成") || list.w("返回商户") || list.w("返回") || list.q("查看订单"))

    private fun isDouyinBillScene(list: List<String>): Boolean =
        list.w("消费详情") ||
            list.w("赔付详情") ||
            list.w("账单详情") ||
            list.w("申请电子交易凭证") ||
            list.t("对账单有疑问") ||
            isDouyinMonthPayBill(list) ||
            (list.w("充值详情") && !list.q("收益兑换"))

    private fun isDouyinMonthPayBill(list: List<String>): Boolean =
        (list.w("还款详情") && list.w("抖音月付")) ||
            (list.w("商品详情") && list.w("处理进度")) ||
            (list.w("退款详情") && list.w("退款时间"))

    private fun parseDouyinPay(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                !model.hasAmount && (s.startsWith("¥") || s.startsWith("￥")) && s.length > 2 -> {
                    val v = extractFirstNumber(s)
                    if (isValidAmount(v)) model.setAmount(v!!)
                }

                !model.hasAmount && s.startsWith("抖音月付，确认收货后付款¥") -> {
                    val v = extractFirstNumber(s)
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.account = "抖音月付"
                    }
                }

                s == "支付方式" && hasNext && list[i + 1] != "支付方式" -> {
                    model.account = list[i + 1]
                }

                s == "收款方" && hasNext && list[i + 1] != "收款方" -> {
                    model.remark = list[i + 1]
                }

                s == "支付时间" && hasNext && list[i + 1] != "支付时间" -> {
                    val raw = list[i + 1]
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm", "yyyy-MM-dd hh:mm", "yyyy-MM-dd HH:mm:ss")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.remark.isNullOrBlank()) model.remark = "抖音订单"
        if (model.account == "零钱") model.account = "抖音零钱"
        if (model.account2 == "零钱") model.account2 = "抖音零钱"
        model.shop = model.remark
        return model
    }

    private fun preprocessDouyinBill(raw: List<String>): List<String> {
        val step1 = ArrayList<String>(raw.size + 8)
        for (item in raw) {
            if (item.contains(' ')) {
                item.split(' ').filter { it.isNotEmpty() }.forEach { step1.add(it) }
            } else {
                step1.add(item)
            }
        }
        val step2 = ArrayList<String>(step1.size + 8)
        for (s in step1) {
            val prefix = DOUYIN_SPLIT_PREFIXES.firstOrNull { s.startsWith(it) && s.length > it.length }
            if (prefix != null) {
                step2.add(prefix)
                val rest = s.substring(prefix.length).trim()
                if (rest.isNotEmpty()) step2.add(rest)
            } else {
                step2.add(s)
            }
        }
        return step2
    }

    private fun parseDouyinBill(rawList: List<String>): ParsedBillModel? {
        val list = preprocessDouyinBill(rawList)
        return if (isDouyinMonthPayBill(list)) {
            parseDouyinMonthPayBill(list)
        } else {
            parseDouyinGeneralBill(list)
        }
    }

    private fun parseDouyinMonthPayBill(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        val isRepayDetail = list.w("还款详情")
        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                !model.hasAmount && s.contains(".") -> {
                    val cand = s.replace("-", "").replace("+", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        if (isRepayDetail) {
                            model.account2 = "抖音月付"
                            model.shop = "信用还款"
                            model.detailType = 2
                        } else {
                            model.account = "抖音月付"
                            if (i > 0) model.shop = list[i - 1]
                        }
                    }
                }

                s == "商品订单" && i + 3 < list.size -> {
                    val cand = list[i + 3]
                    if (!isNoiseText(cand)) model.remark = cand
                }

                isRepayDetail && s == "付款方式" && hasNext -> {
                    model.account = list[i + 1]
                    i += 2
                    continue
                }

                s == "退款成功" -> model.detailType = 1
                s == "商品说明" && hasNext -> {
                    model.remark = list[i + 1]
                    i += 2
                    continue
                }

                s == "退款时间" && i + 2 < list.size -> {
                    val raw = "${list[i + 1]} ${list[i + 2]}"
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    model.shop = "退款"
                    i += 3
                    continue
                }

                model.timeMillis <= 0L &&
                    ((s.length == 4 && s.endsWith("时间")) || s.endsWith("下单成功")) &&
                    i + 2 < list.size -> {
                    val raw = "${list[i + 1]} ${list[i + 2]}"
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += 3
                    continue
                }
            }
            i += 1
        }
        return model.takeIf { it.hasAmount && it.amount > 0.0 }
    }

    private fun parseDouyinGeneralBill(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var targetAccountMode = false
        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size

            when {
                // Amount line
                !model.hasAmount && s.contains(".") -> {
                    val cand = s.replace("-", "").replace("+", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        var prev = list.getOrNull(i - 1)
                        if (isNoiseText(prev) && i >= 2) prev = list[i - 2]
                        if (!prev.isNullOrBlank()) {
                            model.shop = prev
                            model.remark = prev
                        }
                        if (s.contains("+")) model.detailType = 1
                        val shop = model.shop.orEmpty()
                        when {
                            shop.startsWith("抖音零钱充值") || shop == "充值-抖音零钱" -> {
                                model.detailType = 2
                                model.account2 = "抖音"
                            }

                            shop.startsWith("抖音零钱提现到") || shop.startsWith("活动红包提现到") -> {
                                model.detailType = 2
                                model.account = "抖音"
                                targetAccountMode = true
                            }

                            shop.startsWith("退款") -> model.shop = "抖音订单退款"
                            shop == "抖音月付还款" -> {
                                model.detailType = 2
                                model.account2 = "抖音月付"
                            }

                            shop.startsWith("信用卡还款-") -> model.detailType = 2
                        }
                    }
                }

                // Time tags
                s == "支付时间" && i + 2 < list.size -> {
                    val raw = "${list[i + 1]} ${list[i + 2]}"
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += 3
                    continue
                }

                s.startsWith("支付时间") && s.length > 4 -> {
                    var v = s.removePrefix("支付时间").trim()
                    var consumed = 1
                    if (!v.contains(":") && hasNext && list[i + 1].contains(":")) {
                        v = "$v ${list[i + 1]}"
                        consumed = 2
                    }
                    val parsed = parseDateTime(v, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = v
                    }
                    i += consumed
                    continue
                }

                (s == "提现申请" || s == "申请手机充值") && hasNext -> {
                    val single = list[i + 1]
                    var parsed = parseDateTime(single, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    var consumed = 2
                    var raw = single
                    if (parsed <= 0L && i + 2 < list.size) {
                        val joined = list[i + 1] + list[i + 2]
                        val spaced = "${list[i + 1]} ${list[i + 2]}"
                        parsed = parseDateTime(spaced, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                            .takeIf { it > 0L }
                            ?: parseDateTime(joined, "yyyy-MM-dd HH:mm", "yyyy-MM-ddHH:mm", "yyyy-MM-dd HH:mm:ss")
                        if (parsed > 0L) {
                            raw = spaced
                            consumed = 3
                        }
                    }
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += consumed
                    continue
                }

                model.timeMillis <= 0L && hasNext && (
                    (s.length == 4 && s.endsWith("时间")) ||
                        s.endsWith("下单成功") ||
                        s == "发起话费充值" ||
                        s.endsWith("退款处理中") ||
                        s == "提交银行处理"
                    ) -> {
                    val single = list[i + 1]
                    var parsed = parseDateTime(single, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    var consumed = 2
                    var raw = single
                    if (parsed <= 0L && i + 2 < list.size) {
                        val spaced = "${list[i + 1]} ${list[i + 2]}"
                        parsed = parseDateTime(spaced, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                        if (parsed > 0L) {
                            raw = spaced
                            consumed = 3
                        }
                    }
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += consumed
                    continue
                }

                // Account / method labels
                s in DOUYIN_ACCOUNT_LABELS && hasNext -> {
                    if (s == "还款到") {
                        model.detailType = 2
                        model.account2 = list[i + 1]
                        i += 2
                        continue
                    }
                    var idx = i + 1
                    val next = list[idx]
                    if (next == "是什么") {
                        i = idx + 1
                        continue
                    }
                    if (isNoiseText(next) && idx + 1 < list.size) {
                        idx += 1
                    }
                    var cand = list[idx]
                    if (cand.length == 1) {
                        val sb = StringBuilder(cand)
                        while (idx + 1 < list.size && list[idx + 1].length == 1) {
                            idx += 1
                            sb.append(list[idx])
                        }
                        cand = sb.toString()
                    }
                    val nextParen = list.getOrNull(idx + 1)
                    if (nextParen != null &&
                        ((nextParen.startsWith("(") && nextParen.endsWith(")")) ||
                            (nextParen.startsWith("（") && nextParen.endsWith("）")))
                    ) {
                        cand = "$cand $nextParen"
                        idx += 1
                    }
                    val normalized = normalizeDouyinAccount(cand)
                    if (!normalized.isNullOrBlank()) {
                        if (targetAccountMode) {
                            model.account2 = normalized
                        } else {
                            model.account = normalized
                        }
                    }
                    if (s == "还款方式") {
                        model.detailType = 2
                        if (model.shop == "抖音月付还款") {
                            model.account2 = "抖音月付"
                            model.remark = model.shop
                        }
                    } else if (s == "退款方式" || s == "赔付方式" || s == "赔付途径") {
                        model.detailType = 1
                    }
                    i = idx + 1
                    continue
                }

                s.startsWith("充值方式") && s.length > 4 -> {
                    val body = s.removePrefix("充值方式")
                    model.account = if (body.contains("¥")) body.substringBefore("¥").trim() else body.trim()
                }

                s == "手续费" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (isValidAmount(v)) {
                        model.handlingFeeYuan = parseAmountDouble(v)
                    }
                    i += 2
                    continue
                }

                s == "优惠金额" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (isValidAmount(v)) {
                        val d = parseAmountDouble(v)
                        if (model.detailType == 0) {
                            model.preferentialYuan = d
                        } else if (model.detailType == 2) {
                            model.handlingFeeYuan = -d
                        }
                    }
                    i += 2
                    continue
                }

                (s == "商品订单" || s == "商品说明") && hasNext -> {
                    var idx = i + 1
                    if (list[idx].startsWith("共") && list[idx].endsWith("件") && idx + 1 < list.size) {
                        idx += 1
                    }
                    var cand = list[idx]
                    if (isNoiseText(cand) && idx + 1 < list.size) {
                        idx += 1
                        cand = list[idx]
                    }
                    model.remark = if (isNoiseText(cand)) model.shop else cand
                    i = idx + 1
                    continue
                }
            }
            i += 1
        }

        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        if (model.account == "零钱") model.account = "抖音零钱"
        if (model.account2 == "零钱") model.account2 = "抖音零钱"
        return model
    }

    private fun normalizeDouyinAccount(raw: String?): String? {
        val s = raw?.trim() ?: return null
        if (s.isEmpty() || s.startsWith("查看")) return null
        val clipped = if (s.contains("￥")) s.substringBefore("￥").trim() else s
        return when {
            clipped.startsWith("抖音支付 (") && clipped.endsWith(")") && clipped.length > 7 ->
                clipped.substring(6, clipped.length - 1).trim()

            clipped.startsWith("抖音支付 （") && clipped.endsWith("）") && clipped.length > 7 ->
                clipped.substring(6, clipped.length - 1).trim()

            clipped.startsWith("抖音支付(") && clipped.endsWith(")") && clipped.length > 6 ->
                clipped.substring(5, clipped.length - 1).trim()

            clipped.startsWith("抖音支付（") && clipped.endsWith("）") && clipped.length > 6 ->
                clipped.substring(5, clipped.length - 1).trim()

            clipped.startsWith("抖音支付-") -> clipped.removePrefix("抖音支付-").trim()
            else -> clipped.replace("抖音支付", "").trim().ifEmpty { "抖音支付" }
        }
    }

    // ==================== 2. JD (Flows 8 & 9) ====================

    private fun parseJd(pkg: String, act: String, list: List<String>): A11yRuleEngine.MatchResult? =
        when {
            isJdPayScene(pkg, act, list) -> parseJdPay(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "jd_flow9_pay",
                ruleName = "京东 · 支付",
                defaultRemark = "京东订单",
            )

            isJdBillScene(list) -> parseJdBill(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "jd_flow8_bill",
                ruleName = "京东 · 账单详情",
                defaultRemark = "京东账单",
            )

            else -> null
        }

    private fun isJdPayScene(pkg: String, act: String, list: List<String>): Boolean {
        if (pkg != "com.jingdong.app.mall" && pkg != "com.jd.waimai") return false
        if (list.size < 3) return false
        val isCompleteAct = act.endsWith("CashierCompleteActivity") || act.endsWith("CashierUserContentCompleteActivity")
        if (isCompleteAct) return true
        if (isJdBillScene(list) ||
            list.w("订单详情") || list.w("订单跟踪") ||
            list.q("实付款") || list.q("应付款") ||
            list.q("对此订单有疑问") || list.q("对此账单有疑问")
        ) {
            return false
        }
        return list.q("付款成功") || list.q("支付成功") || list.q("下单成功")
    }

    private fun isJdBillScene(list: List<String>): Boolean {
        if (list.w("账单详情")) return true
        val hasMeta = (list.q("创建时间") && list.q("订单编号")) ||
            list.q("对此订单有疑问") || list.q("对此账单有疑问")
        val excluded = list.w("订单详情") || list.w("实付款：") || list.w("实付款") || list.w("应付款：") || list.w("应付款")
        return hasMeta && !excluded
    }

    private fun parseJdPay(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        val idxViewOrder = list.indexOf("查看订单")
        for (i in list.indices) {
            var s = list[i]
            val isAmountCand = !model.hasAmount &&
                (s.endsWith("元") || s.contains("￥") || s.contains("¥")) &&
                (idxViewOrder <= 0 || i <= idxViewOrder)

            if (!isAmountCand) {
                when {
                    s.contains("白条付款") || s.contains("白条支付") -> model.account = "京东白条"
                    s.contains("云闪付") -> model.account = "云闪付"
                    s.contains("充值面值") -> model.remark = s
                    s.contains("京东小金库") -> model.account = "京东小金库"
                    s.contains("数字人民币") -> model.account = "数字人民币"
                    s.contains("微信支付") -> model.account = "微信支付"
                }
            } else {
                when {
                    s.contains("白条") -> model.account = "京东白条"
                    s.contains("云闪付") -> model.account = "云闪付"
                }
                if (s.contains("，共优惠¥") || s.contains("，共优惠￥")) {
                    val after = s.substringAfter("，共优惠")
                    val v = extractFirstNumber(after)
                    if (isValidAmount(v)) model.preferentialYuan = parseAmountDouble(v)
                }
                if (s.contains("充值¥") || s.contains("充值￥")) {
                    val idx = s.indexOf("充值")
                    model.remark = s.substring(0, idx) + "充值"
                    model.shop = "话费"
                    s = s.substring(idx)
                }
                if (s.contains("天后") && s.contains("扣款")) {
                    if (s.contains("天后从")) {
                        val start = s.indexOf("天后从") + 3
                        val end = if (s.contains("自动扣款")) s.indexOf("自动扣款") else s.indexOf("扣款")
                        if (end > start) {
                            model.account = s.substring(start, end).trim()
                        }
                    }
                    s = s.substring(s.indexOf("扣款") + 2)
                }
                val v = extractFirstNumber(s)
                if (isValidAmount(v)) model.setAmount(v!!)
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.account.isNullOrBlank()) model.account = "京东支付"
        if (model.remark.isNullOrBlank()) model.remark = "京东订单"
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        return model
    }

    private fun parseJdBill(rawList: List<String>): ParsedBillModel? {
        if (!rawList.w("账单详情") && !rawList.q("时间") && !rawList.q("对此账单有疑问") && !rawList.q("对此订单有疑问")) {
            return null
        }
        val list = if ((!rawList.w("服务详情") && rawList.q("服务详情")) || (!rawList.w("退款说明") && rawList.q("退款说明"))) {
            buildList {
                for (item in rawList) {
                    if (item.contains(' ')) {
                        item.split(' ').filter { it.isNotEmpty() }.forEach { add(it) }
                        if (item.contains("服务详情") && (item.endsWith("笔订单") || item.endsWith("dancing"))) {
                            add(" ")
                        }
                    } else {
                        add(item)
                    }
                }
            }
        } else {
            rawList
        }

        val model = ParsedBillModel(detailType = 0)
        var i = 0
        while (i < list.size) {
            val s = list[i].trim()
            val hasNext = i + 1 < list.size
            val isSuccessWord = s in JD_SUCCESS_WORDS_EXACT || s.startsWith("已退款") || s.startsWith("已全额退款")

            if (!model.hasAmount && isSuccessWord && i > 0) {
                var j = i - 1
                while (j > 0 && (list[j].isBlank() || !list[j].contains("."))) {
                    j--
                }
                val candRaw = list[j]
                val v = extractFirstNumber(candRaw)
                if (isValidAmount(v)) {
                    model.setAmount(v!!)
                    if (j - 1 >= 0) {
                        val title = list[j - 1].replace("订单详情", "").trim()
                        if (model.remark.isNullOrBlank()) model.remark = title
                        if (model.remark == "账单详情") return null
                        if (model.shop.isNullOrBlank()) model.shop = model.remark
                    }
                    if (candRaw.contains("+")) model.detailType = 1
                }
                i += 1
                continue
            }

            when {
                // J1: time
                (s == "创建时间" || s == "交易时间：") && hasNext -> {
                    val v = list[i + 1]
                    val (raw, consumed) = if (v.contains(' ')) {
                        v to 2
                    } else if (i + 2 < list.size) {
                        "$v ${list[i + 2]}" to 3
                    } else {
                        v to 2
                    }
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                    i += consumed
                    continue
                }

                // J2: payment / refund method
                (s == "支付方式" || s == "付款方式" || s == "退款至" || s == "收益转入" ||
                    s == "支付方式：" || s == "冻结方式" || s == "解冻方式") && hasNext -> {
                    var v = list[i + 1].replace("微信-", "").trim()
                    var consumed = 2
                    if (v == "京东理财黑卡" && i + 2 < list.size) {
                        v = list[i + 2].replace("微信-", "").trim()
                        consumed = 3
                    }
                    model.account = v
                    if (s == "退款至" || s == "解冻方式") {
                        model.shop = "退款"
                        model.detailType = 1
                    }
                    if (v.contains("先享后付")) {
                        val num = extractFirstNumber(v)
                        if (isValidAmount(num)) model.setAmount(num!!)
                        model.account = "先享后付"
                    }
                    i += consumed
                    continue
                }

                // J3: *说明 / 产品名称：
                (s.endsWith("说明") || s == "产品名称：") && hasNext -> {
                    val v = list[i + 1]
                    if (!isNoiseText(v)) {
                        model.remark = v
                        when {
                            v == "京东钱包余额充值" -> {
                                model.detailType = 2
                                model.account2 = "京东钱包"
                            }

                            v == "京东钱包余额提现" -> {
                                model.detailType = 2
                                model.account = "京东钱包"
                            }

                            v == "京东小金库-转入" -> {
                                model.detailType = 2
                                model.account2 = "京东小金库"
                            }

                            v.contains("京东小金库") && v.contains("转出") -> {
                                model.detailType = 2
                                model.account = "京东小金库"
                            }

                            v.startsWith("买入-") -> {
                                model.detailType = 2
                                model.account2 = "京东金融"
                            }

                            v.startsWith("赎回-") -> {
                                model.detailType = 2
                                model.account = "京东金融"
                            }
                        }
                    }
                    i += 2
                    continue
                }

                // J4: 还款详情
                s == "还款详情" -> {
                    model.detailType = 2
                    if (model.remark?.contains("白条") == true) {
                        model.account2 = "京东白条"
                    }
                }

                // J5: 商品
                s == "商品" && hasNext -> {
                    val v = list[i + 1]
                    if (!isNoiseText(v)) {
                        model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                    }
                    i += 2
                    continue
                }

                // J6: 提现至 / 转出至 / 赎回账户：
                (s == "提现至" || s == "转出至" || s == "赎回账户：") && hasNext -> {
                    model.detailType = 2
                    model.account2 = list[i + 1]
                    i += 2
                    continue
                }

                // J7: 赎回至
                s == "赎回至" && hasNext -> {
                    model.detailType = 2
                    model.account = "京东金融"
                    model.account2 = list[i + 1]
                    i += 2
                    continue
                }

                // J8: 买入类型
                (s == "买入类型" || s == "买入类型：") && hasNext -> {
                    if (list[i + 1] == "红包") {
                        model.detailType = 1
                        model.shop = "理财红包"
                    } else {
                        model.detailType = 2
                        model.account2 = "京东金融"
                    }
                    i += 2
                    continue
                }

                // J9: 确认金额：
                !model.hasAmount && s == "确认金额：" && hasNext -> {
                    val v = list[i + 1].replace("元", "").replace(",", "").trim()
                    if (isValidAmount(v)) model.setAmount(v)
                    i += 2
                    continue
                }

                // J10: 服务详情
                s == "服务详情" && i + 4 < list.size -> {
                    val v2 = list[i + 2]
                    if (!isNoiseText(v2) && v2 != "其他服务" && v2 != " ") {
                        val sb = StringBuilder(v2)
                        var k = i + 3
                        while (k < list.size) {
                            val tk = list[k]
                            if (tk.contains("共") && tk.contains("件")) break
                            if (tk.isNotBlank()) sb.append(' ').append(tk)
                            k++
                        }
                        model.remark = sb.toString().trim()
                    }
                }

                // J11: 先享后付专享
                s == "先享后付专享" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (isValidAmount(v)) model.setAmount(v!!)
                    i += 2
                    continue
                }

                // J12: 支付立减
                s == "支付立减" && hasNext -> {
                    val v = list[i + 1].replace("-", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) model.preferentialYuan = parseAmountDouble(v)
                    i += 2
                    continue
                }
            }
            i += 1
        }

        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.account?.contains("白条") == true) model.account = "京东白条"
        if (model.account2?.contains("白条") == true) model.account2 = "京东白条"
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        return model
    }

    // ==================== 3. Meituan Family (Flow 7) ====================

    private fun parseMeituan(pkg: String, list: List<String>): A11yRuleEngine.MatchResult? {
        if (!isMeituanScene(list)) return null
        val isFastPayResult = list.D("账单详情") && !list.q("单号") && list.D("交易详情") &&
            (list.q("支付成功") || list.q("交易成功") || list.w("还款成功"))
        val model = if (isFastPayResult) parseMeituanPayResult(list) else parseMeituanBill(list)
        return model?.toMatchResult(
            pkg = pkg,
            ruleId = if (isFastPayResult) "meituan_flow7_pay" else "meituan_flow7_bill",
            ruleName = if (isFastPayResult) "美团 · 支付成功" else "美团 · 账单详情",
            defaultRemark = "美团订单",
        )
    }

    private fun isMeituanScene(list: List<String>): Boolean {
        if (list.size < 3 || list[0] == "美团钱包" || list.q("钱包小秘书")) return false
        if (list.w("账单详情") || list.w("交易详情")) return true
        if (list.w("交易类型") && list.q("单号") && list.q("时间")) return true
        if ((list.q("支付成功") || list.q("交易成功")) &&
            !list.q("订单跟踪") && !list.q("消费详情") && !list.q("还款详情")
        ) {
            return true
        }
        if (list.w("支付方式") && list.w("交易成功") && list.q("单号") && list.q("时间")) return true
        if (list.w("还款成功")) return true
        return false
    }

    private fun parseMeituanPayResult(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var i = 0
        while (i < list.size) {
            val s = list[i].trim()
            val hasNext = i + 1 < list.size
            when {
                (s == "支付成功" || s == "交易成功") && hasNext -> {
                    val next = list[i + 1]
                    if (next.contains(".")) {
                        val v = extractFirstNumber(next)
                        if (isValidAmount(v)) model.setAmount(v!!)
                        if (i + 2 < list.size) {
                            var acc = list[i + 2]
                            if (acc.contains("已优惠") && i + 3 < list.size) acc = list[i + 3]
                            if (acc.length < 3 && i + 4 < list.size) acc = list[i + 4]
                            if (acc.contains("美团月付")) acc = "美团月付"
                            if (acc != "支付方式" && acc != "支付优惠" && acc != "支付渠道" && acc != "完成") {
                                model.account = acc
                            }
                        }
                    }
                }

                s == "还款成功" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.detailType = 2
                        model.account = ""
                        model.account2 = "美团月付"
                        model.remark = "美团月付还款"
                    }
                }

                (s.startsWith("支付成功 ¥") || s.startsWith("交易成功 ¥") ||
                    s.startsWith("支付成功 ￥") || s.startsWith("交易成功 ￥")) && hasNext -> {
                    val v = extractFirstNumber(s)
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        var acc = list[i + 1]
                        if (acc != "支付方式" && acc != "支付优惠" && acc != "支付渠道") {
                            if (acc.contains("已优惠") && i + 2 < list.size) acc = list[i + 2]
                            if (acc.length < 2 && i + 3 < list.size) acc = list[i + 3]
                            if (acc.contains("美团月付")) acc = "美团月付"
                            model.account = acc
                        }
                    }
                }

                (s == "支付方式" || s == "付款方式" || s == "支付渠道") && hasNext -> {
                    var v = list[i + 1]
                    if (isNoiseText(v) && i + 2 < list.size) v = list[i + 2]
                    model.account = if (v.contains("美团月付")) "美团月付" else v
                    i += 2
                    continue
                }

                s == "支付优惠" && hasNext && model.detailType == 0 -> {
                    val v = list[i + 1].replace("¥", "").replace("￥", "").replace("-", "").replace(",", "").trim()
                    if (isValidAmount(v)) model.preferentialYuan = parseAmountDouble(v)
                    i += 2
                    continue
                }
            }
            i += 1
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.remark.isNullOrBlank()) model.remark = "美团订单"
        model.shop = model.remark
        return model
    }

    private fun parseMeituanBill(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var i = 0
        while (i < list.size) {
            val s = list[i].trim()
            val hasNext = i + 1 < list.size
            when {
                s == "入账金额" && hasNext -> {
                    val v = list[i + 1].replace("+", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 1
                    }
                    i += 2
                    continue
                }

                s == "出账金额" && hasNext -> {
                    val v = list[i + 1].replace("-", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) model.setAmount(v)
                    i += 2
                    continue
                }

                s == "交易类型" && i >= 2 && !model.hasAmount -> {
                    val prev2 = list[i - 2]
                    val v = prev2.replace("-", "").replace("+", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        if (prev2.contains("+")) {
                            model.detailType = 1
                            if (model.account.isNullOrBlank()) model.account = "美团零钱"
                        } else {
                            if (model.account.isNullOrBlank()) model.account = "美团零钱"
                        }
                    }
                }

                !model.hasAmount && i > 0 && (
                    s == "交易成功" || s == "支付成功" || s == "退款成功" || s == "全部退款" ||
                        s == "已全额退款" || s == "先用后付自动扣款成功" || s == "亲友支付成功" || s == "已退款"
                    ) -> {
                    val prev = list[i - 1]
                    val v = prev.replace("+", "").replace("-", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        if (i >= 2) {
                            val title = list[i - 2].replace("订单详情", "").trim()
                            model.remark = title
                            model.shop = title
                            when (title) {
                                "美团月付" -> {
                                    model.detailType = 2
                                    model.account2 = title
                                    model.shop = "${title}还款"
                                    model.remark = model.shop
                                }

                                "信用卡还款" -> model.detailType = 2
                            }
                        }
                        if (prev.contains("+") || s.contains("退款")) {
                            model.detailType = 1
                            if (s.contains("退款")) model.shop = "退款"
                        } else if (s == "先用后付自动扣款成功" && model.account.isNullOrBlank()) {
                            model.account = "先用后付"
                        }
                    }
                }

                (s == "支付时间" || (model.timeMillis <= 0L && s.endsWith("时间"))) -> {
                    val inline = s.replace("交易时间", "").replace("支付时间", "").trim()
                    var parsed = parseDateTime(inline, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = inline
                    } else if (hasNext) {
                        parsed = parseDateTime(list[i + 1], "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                        if (parsed > 0L) {
                            model.timeMillis = parsed
                            model.timeRaw = list[i + 1]
                        }
                        i += 2
                        continue
                    }
                }

                (s == "支付方式" || s == "付款方式") && hasNext -> {
                    val v1 = list[i + 1]
                    val v2 = list.getOrNull(i + 2)
                    val t1 = extractTrailingAmount(v1)
                    val t2 = extractTrailingAmount(v2)
                    if (t1 != null && t2 != null && v2 != null && isValidAmount(t1) && isValidAmount(t2)) {
                        model.multiAccountParts.clear()
                        model.multiAccountParts.add(v1.removeSuffix(t1).trim() to roundCents(parseAmountDouble(t1)))
                        model.multiAccountParts.add(v2.removeSuffix(t2).trim() to roundCents(parseAmountDouble(t2)))
                        model.account = null
                        i += 3
                        continue
                    } else {
                        model.account = v1
                        i += 2
                        continue
                    }
                }

                s == "支付渠道" && hasNext -> {
                    model.account = list[i + 1]
                    i += 2
                    continue
                }

                s == "还款详情" && hasNext -> {
                    model.detailType = 2
                    model.account2 = model.remark
                    model.shop = "${model.remark.orEmpty()}还款"
                    model.remark = "${model.remark.orEmpty()}${list[i + 1]}"
                    i += 2
                    continue
                }

                s == "备注" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = v
                    when {
                        v == "充值" -> {
                            model.detailType = 2
                            model.account2 = "美团零钱"
                            model.remark = "美团零钱充值"
                        }

                        v == "提现" || v.startsWith("提现至") -> {
                            model.detailType = 2
                            model.account = "美团零钱"
                            if (v.startsWith("提现至")) model.account2 = v.removePrefix("提现至").trim()
                            model.remark = "美团零钱$v"
                        }

                        v == "信用卡还款" -> {
                            model.detailType = 2
                            model.shop = "信用卡还款"
                        }
                    }
                    i += 2
                    continue
                }

                s == "退款至" && hasNext -> {
                    model.detailType = 1
                    model.account = list[i + 1]
                    i += 2
                    continue
                }

                s == "订单详情" && i + 2 < list.size -> {
                    val v = list[i + 2].replace("订单详情", "").trim()
                    if (v.isNotEmpty()) {
                        model.remark = v
                        if (v.contains("美团月付") && v.contains("还款")) {
                            model.detailType = 2
                            model.account2 = "美团月付"
                            model.shop = "还款"
                        }
                    }
                }

                s == "支付优惠" && hasNext && model.hasAmount && model.detailType == 0 -> {
                    val v = extractFirstNumber(list[i + 1].replace("-", ""))
                    if (isValidAmount(v)) model.preferentialYuan = parseAmountDouble(v)
                    i += 2
                    continue
                }
            }
            i += 1
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        return model
    }

    // ==================== 4. Pinduoduo (Flow 10 + Order Fallback) ====================

    private fun parsePinduoduo(pkg: String, list: List<String>): A11yRuleEngine.MatchResult? {
        val isFlow10 = list.w("账单详情") || list.w("充值成功") || list.w("提现发起成功")
        if (isFlow10) {
            return parsePddFlow10(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "pdd_flow10_bill",
                ruleName = "拼多多 · 账单详情",
                defaultRemark = "拼多多账单",
            )
        }
        // Preserve order-detail ("订单编号" + "实付") & pay-success fallback
        if (list.any { it.contains("订单编号") }) {
            return parsePddOrderDetailFallback(pkg, list)
        }
        if (list.any { it == "支付成功" || it == "拼单成功" }) {
            return parseSimplePayFallback(
                pkg = pkg,
                texts = list,
                id = "pdd_pay_success",
                ruleName = "拼多多 · 支付成功",
                triggers = listOf("支付成功", "拼单成功"),
                defaultRemark = "拼多多购物",
                defaultAsset = "拼多多",
            )
        }
        return null
    }

    private fun parsePddFlow10(list: List<String>): ParsedBillModel? {
        val gateOk = (list.q("时间") && list.q("单号")) || list.w("提现金额") || list.w("充值金额")
        if (!gateOk) return null

        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i + 1 < list.size

            // Amount line: first '.' followed by exactly 2 characters
            val dotIdx = s.indexOf('.')
            if (!model.hasAmount && dotIdx >= 0 && s.length - dotIdx == 3) {
                val cand = s.replace("+", "").replace("-", "").replace("¥", "").replace("￥", "").replace(",", "").trim()
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    if (s.contains("+")) {
                        model.detailType = 1
                        model.account = "多多钱包"
                    }
                    val prev = list.getOrNull(i - 1)
                    if (!prev.isNullOrBlank()) {
                        model.remark = prev
                        when (prev) {
                            "余额提现" -> {
                                model.detailType = 2
                                model.account = "多多钱包"
                                model.remark = "拼多多余额提现"
                            }

                            "余额充值" -> {
                                model.detailType = 2
                                model.account2 = "多多钱包"
                                model.remark = "拼多多余额充值"
                            }
                        }
                    }
                }
            }

            if (!hasNext) continue
            val next = list[i + 1]
            when {
                // P1
                s == "商品详情" || s == "关联商品" || s == "退款商品" -> {
                    model.remark = if (model.remark.isNullOrBlank()) next else "${model.remark}-$next"
                }

                // P2 & P3
                s == "支付时间" || (model.timeMillis <= 0L && s.endsWith("时间")) -> {
                    val parsed = parseDateTime(next, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = next
                    }
                }

                // P4 / P8 / P9: R() helper
                s == "支付方式" || s == "充值方式" || s == "退款至" -> {
                    applyPddPaymentMethod(model, list, i)
                    if (s == "退款至") {
                        model.remark = if (model.remark.isNullOrBlank()) "退款" else "退款-${model.remark}"
                    }
                }

                // P5
                s == "提现至" -> model.account2 = next

                // P6
                s == "充值金额" -> {
                    val v = next.replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 2
                        model.account2 = "多多钱包"
                        model.remark = "拼多多余额充值"
                    }
                }

                // P7
                s == "提现金额" -> {
                    val v = next.replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 2
                        model.account = "多多钱包"
                        model.remark = "拼多多余额提现"
                    }
                }

                // P10
                s == "原金额" && model.hasAmount && model.detailType == 0 -> {
                    val v = next.replace("¥", "").replace("￥", "").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        val orig = parseAmountDouble(v)
                        if (orig > model.amount) model.preferentialYuan = orig - model.amount
                    }
                }
            }
        }

        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.account == "多多钱包余额") model.account = "多多钱包"
        model.shop = model.remark
        return model
    }

    private fun applyPddPaymentMethod(model: ParsedBillModel, list: List<String>, labelIdx: Int) {
        val next1 = list.getOrNull(labelIdx + 1) ?: return
        val parts = mutableListOf<Pair<String, Long>>()
        fun tryParseEntry(entry: String): Boolean {
            val sep = when {
                entry.contains("：¥") -> "：¥"
                entry.contains(":¥") -> ":¥"
                entry.contains("：￥") -> "：￥"
                entry.contains(":￥") -> ":￥"
                else -> return false
            }
            val nameRaw = entry.substringBefore(sep).trim()
            val amtRaw = extractFirstNumber(entry.substringAfter(sep))
            if (nameRaw.isNotEmpty() && isValidAmount(amtRaw)) {
                val name = if (nameRaw == "多多钱包余额") "多多钱包" else nameRaw
                parts.add(name to roundCents(parseAmountDouble(amtRaw)))
                return true
            }
            return false
        }
        if (tryParseEntry(next1)) {
            list.getOrNull(labelIdx + 2)?.let { tryParseEntry(it) }
            model.multiAccountParts.clear()
            model.multiAccountParts.addAll(parts)
            model.account = null
        } else {
            model.account = if (next1 == "多多钱包余额") "多多钱包" else next1
        }
    }

    private fun parsePddOrderDetailFallback(pkg: String, texts: List<String>): A11yRuleEngine.MatchResult? {
        var amount = -1.0
        var remark = ""
        var paymentMethod = ""
        var timeRaw = ""
        for (i in texts.indices) {
            val c = texts[i]
            if (amount < 0 && (c.contains("实付") || c.contains("实付款"))) {
                extractYenOrPlainAmount(c)?.let { amount = it }
                    ?: texts.getOrNull(i + 1)?.let { extractYenOrPlainAmount(it)?.let { a -> amount = a } }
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
        if (amount <= 0.0) return null
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(id = "pdd_order_detail", name = "拼多多 · 订单详情", packageName = pkg, cooldownSeconds = 4),
            amount = amount,
            txType = A11yRule.TX_TYPE_EXPENSE,
            remark = remark.ifBlank { "拼多多订单" },
            assetText = paymentMethod.ifBlank { "拼多多" },
            timeMillis = parseDateTime(timeRaw, "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss"),
            timeRaw = timeRaw,
            fixedCategory = "",
        )
    }

    // ==================== 5. e-CNY (Flows 17 & 18) ====================

    private fun parseEcny(pkg: String, list: List<String>): A11yRuleEngine.MatchResult? =
        when {
            isEcnyPayScene(list) -> parseEcnyPay(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "ecny_flow17_pay",
                ruleName = "数字人民币 · 支付",
                defaultRemark = "数字人民币",
            )

            list.w("交易详情") -> parseEcnyBill(list)?.toMatchResult(
                pkg = pkg,
                ruleId = "ecny_flow18_bill",
                ruleName = "数字人民币 · 账单详情",
                defaultRemark = "数字人民币账单",
            )

            else -> null
        }

    private fun isEcnyPayScene(list: List<String>): Boolean =
        list.size >= 3 &&
            (list[0] == "对此订单有疑问" || list.w("对此订单有疑问")) &&
            (list.w("转钱成功") || list.w("存银行成功") || list.w("充钱包成功"))

    private fun parseEcnyPay(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            when {
                s == "转钱成功" && i + 2 < list.size -> {
                    val v = extractFirstNumber(list[i + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        list.getOrNull(i + 3)?.let { model.remark = it }
                        model.account = "数字人民币"
                    }
                }

                s == "存银行成功" && i + 2 < list.size -> {
                    val v = extractFirstNumber(list[i + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.detailType = 2
                        model.account = "数字人民币"
                        list.getOrNull(i + 3)?.let { next3 ->
                            model.remark = next3
                            model.account2 = next3.replace("存钱到 ", "").trim()
                        }
                        model.shop = "存银行"
                    }
                }

                s == "充钱包成功" && i + 2 < list.size -> {
                    val v = extractFirstNumber(list[i + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.detailType = 2
                        model.account2 = "数字人民币"
                        model.shop = "充钱包"
                    }
                }

                s == "充钱到" && i + 1 < list.size -> {
                    model.account2 = list[i + 1]
                    model.remark = "充钱到 ${list[i + 1]}"
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        return model
    }

    private fun parseEcnyBill(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size

            // Stage A: amount line
            if (!model.hasAmount) {
                if ((s.startsWith("支出") || s.startsWith("收入")) && s.endsWith("元")) {
                    val v = extractFirstNumber(s.replace("点", ".").replace(" ", ""))
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        var prev = list.getOrNull(i - 1)
                        if (prev != null && prev.startsWith("未实名") && i - 2 > 0) {
                            prev = list[i - 2]
                        }
                        if (!prev.isNullOrBlank()) {
                            model.shop = prev
                            model.remark = prev
                        }
                        if (s.startsWith("收入")) model.detailType = 1
                        val shop = model.shop.orEmpty()
                        when {
                            shop.startsWith("充钱包") -> {
                                model.detailType = 2
                                model.account = normalizeWalletToken(shop.removePrefix("充钱包-"))
                                model.account2 = "数字人民币"
                                model.shop = "充钱包"
                            }

                            shop.startsWith("存银行") -> {
                                model.detailType = 2
                                model.account = "数字人民币"
                                model.account2 = normalizeWalletToken(shop.removePrefix("存银行-"))
                                model.shop = "存银行"
                            }
                        }
                    }
                }
                i += 1
                continue
            }

            // Stage B: post-amount labels S1..S6
            when {
                // S1: 交易时间
                s.startsWith("交易时间") -> {
                    if (s == "交易时间" && hasNext) {
                        val raw = list[i + 1]
                        val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy年MM月dd日 HH:mm:ss")
                        if (parsed > 0L) {
                            model.timeMillis = parsed
                            model.timeRaw = raw
                        }
                        i += 2
                        continue
                    } else {
                        val raw = s.removePrefix("交易时间").trim()
                        val parsed = parseDateTime(raw, "yyyy年MM月dd日 HH:mm:ss", "yyyy-MM-dd HH:mm:ss")
                        if (parsed > 0L) {
                            model.timeMillis = parsed
                            model.timeRaw = raw
                        }
                    }
                }

                // S2: 付款钱包
                s.startsWith("付款钱包") -> {
                    if (s == "付款钱包" && hasNext) {
                        model.account = normalizeWalletToken(list[i + 1])
                        i += 2
                        continue
                    } else {
                        model.account = normalizeWalletToken(s.removePrefix("付款钱包").trim())
                    }
                }

                // S3: 收款钱包
                s.startsWith("收款钱包") -> {
                    val v = if (s == "收款钱包" && hasNext) {
                        normalizeWalletToken(list[i + 1])
                    } else {
                        normalizeWalletToken(s.removePrefix("收款钱包").trim())
                    }
                    if (model.detailType == 1) model.account = v else model.account2 = v
                    if (s == "收款钱包" && hasNext) {
                        i += 2
                        continue
                    }
                }

                // S4.1: 退款去向
                s.startsWith("退款去向") -> {
                    var v: String
                    var consumed = 1
                    if (s == "退款去向" && hasNext) {
                        v = normalizeWalletToken(list[i + 1])
                        consumed = 2
                    } else {
                        v = s.removePrefix("退款去向").trim()
                    }
                    if (!v.endsWith("元") && v.contains(' ')) {
                        v = v.substringBefore(' ')
                    }
                    model.detailType = 1
                    model.account = v
                    i += consumed
                    continue
                }

                // S4.2: 转钱附言
                s.startsWith("转钱附言") -> {
                    val rest = s.removePrefix("转钱附言").trim()
                    if (rest.isNotEmpty()) {
                        model.remark = if (model.remark.isNullOrBlank()) rest else "${model.remark}-$rest"
                    } else if (hasNext) {
                        val v = list[i + 1]
                        model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                        i += 2
                        continue
                    }
                }

                // S5: 收款方式
                s.startsWith("收款方式") -> {
                    val v = if (s == "收款方式" && hasNext) {
                        normalizeWalletToken(list[i + 1])
                    } else {
                        normalizeWalletToken(s.removePrefix("收款方式").trim())
                    }
                    if (model.detailType == 1) model.account = v else model.account2 = v
                    if (s == "收款方式" && hasNext) {
                        i += 2
                        continue
                    }
                }

                // S6: 付款方式
                s.startsWith("付款方式") -> {
                    if (s == "付款方式" && hasNext) {
                        model.account = normalizeWalletToken(list[i + 1])
                        i += 2
                        continue
                    } else {
                        model.account = normalizeWalletToken(s.removePrefix("付款方式").trim())
                    }
                }

                // S4.3: 优惠 / ...元
                s.startsWith("优惠") && model.detailType == 0 -> {
                    val v = extractFirstNumber(s) ?: if (hasNext) extractFirstNumber(list[i + 1]) else null
                    if (isValidAmount(v)) model.preferentialYuan = parseAmountDouble(v)
                }

                s == "商品" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = if (model.remark.isNullOrBlank()) v else "${model.remark}-$v"
                    i += 2
                    continue
                }
            }
            i += 1
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) model.shop = model.remark
        return model
    }

    // ==================== 6. Taobao / Tmall Two-Stage (Flow 16) ====================

    private fun parseTaobaoFlow(
        pkg: String,
        act: String,
        list: List<String>,
        session: TaobaoFlowSession,
    ): A11yRuleEngine.MatchResult? {
        if (isTaobaoStartK(list)) {
            session.cachedSnapshot = list
            session.cachedPackage = pkg
            session.cachedTotalAmount = extractTaobaoTotalT(list)
            return null
        }
        if (session.cachedSnapshot != null && session.cachedPackage == pkg && isTaobaoEndJ(list)) {
            val snap = session.cachedSnapshot!!
            val total = session.cachedTotalAmount
            session.reset()
            return parseTaobaoS(pkg, snap, total)?.toMatchResult(
                pkg = pkg,
                ruleId = "taobao_flow16_pay",
                ruleName = if (pkg == "com.tmall.wireless") "天猫 · 支付" else "淘宝 · 支付",
                defaultRemark = if (pkg == "com.tmall.wireless") "天猫购物" else "淘宝购物",
            )
        }
        if (act == "com.taobao.tao.TBMainActivity" ||
            (act == "com.tmall.wireless.maintab.module.TMMainTabActivity" && list[0] != "购物车")
        ) {
            session.reset()
        }
        return null
    }

    private fun isTaobaoStartK(list: List<String>): Boolean {
        if (list.size < 3) return false
        val hasConfirm = list.w("确认交易") || list.w("确认付款")
        if (!hasConfirm) return false
        val cond1 = list.w("账号") && (list.w("交易方式") || list.w("付款方式"))
        val cond2 = (list[0].contains(".") || list[0] == "¥" || list[0] == "￥") &&
            (list.w("支付宝账号") || list.w("云闪付"))
        return cond1 || cond2
    }

    private fun isTaobaoEndJ(list: List<String>): Boolean {
        if (list.isEmpty()) return false
        if (list.w("支付成功") && (list.w("查看订单") || list.w("返回首页"))) return true
        if (list.q("正在校验") || list.q("人脸检测中") || list.q("请输入支付密码")) return true
        if (list.q("正在加载中") && list.q("请稍后...") && list.size <= 8) return true
        if ((list[0].contains(".") || list[0] == "¥" || list[0] == "￥") &&
            (list.w("支付宝账号") || list.w("云闪付")) &&
            (list.w("付款成功") || list.q("正在付款..."))
        ) {
            return true
        }
        return false
    }

    private fun extractTaobaoTotalT(list: List<String>): String? {
        for (i in list.indices) {
            val s = list[i]
            if (s.startsWith("合计:") || s.startsWith("合计：") || s == "需付款") {
                extractFirstNumber(s)?.takeIf { isValidAmount(it) }?.let { return it }
                list.getOrNull(i + 1)?.let { next ->
                    extractFirstNumber(next)?.takeIf { isValidAmount(it) }?.let { return it }
                }
            }
        }
        return null
    }

    private fun parseTaobaoS(pkg: String, list: List<String>, cachedTotal: String?): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val dotIdx = s.indexOf('.')
            when {
                !model.hasAmount && dotIdx >= 0 && s.length - dotIdx == 3 -> {
                    val cand = s.replace("￥", "").replace("¥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) model.setAmount(cand)
                }

                s == "支付宝账号" && i + 2 < list.size -> {
                    model.account = list[i + 2]
                }

                s == "云闪付" -> {
                    model.account = "云闪付"
                }

                (s == "交易方式" || s == "付款方式") && i + 1 < list.size -> {
                    model.account = list[i + 1]
                }
            }
        }
        if (!model.hasAmount && isValidAmount(cachedTotal)) {
            model.setAmount(cachedTotal!!)
        }
        if (!model.hasAmount || model.amount <= 0.0) return null

        val acc = model.account?.trim()
        model.account = when {
            acc == "账户余额" || acc == "余额" -> "支付宝"
            acc != null && acc.contains("花呗") -> "花呗"
            else -> acc
        }
        val shop = if (pkg == "com.tmall.wireless") "天猫" else "淘宝"
        model.shop = shop
        model.remark = "${shop}购物"
        return model
    }

    // ==================== 7. Qwen Legacy Fallback ====================

    private fun parseQwen(pkg: String, list: List<String>): A11yRuleEngine.MatchResult? =
        parseSimplePayFallback(
            pkg = pkg,
            texts = list,
            id = "fallback_qwen_payment",
            ruleName = "通义千问 · 确认付款（智能适配）",
            triggers = listOf("确认付款", "支付成功"),
            defaultRemark = "通义千问",
            defaultAsset = "支付宝",
        )

    private fun parseSimplePayFallback(
        pkg: String,
        texts: List<String>,
        id: String,
        ruleName: String,
        triggers: List<String>,
        defaultRemark: String,
        defaultAsset: String,
    ): A11yRuleEngine.MatchResult? {
        val triggerIdx = texts.indexOfFirst { text -> triggers.any { text == it || text.startsWith(it) } }
        if (triggerIdx < 0) return null
        var amount = -1.0
        var merchant = ""
        var paymentMethod = ""
        for (i in texts.indices) {
            val c = texts[i]
            if (amount < 0) {
                YEN_REGEX.find(c)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it > 0.0 }?.let { amount = it }
            }
            if (paymentMethod.isEmpty() && (c == "付款方式" || c == "支付方式")) {
                texts.getOrNull(i + 1)?.let { paymentMethod = it }
            }
            if (merchant.isEmpty() && (c == "收款方" || c == "商户" || c == "商家")) {
                texts.getOrNull(i + 1)?.let { merchant = it }
            }
        }
        if (amount <= 0.0) {
            for (i in (triggerIdx + 1) until texts.size) {
                extractYenOrPlainAmount(texts[i])?.let {
                    amount = it
                    break
                }
            }
        }
        if (amount <= 0.0) return null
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

    private fun extractYenOrPlainAmount(text: String): Double? {
        YEN_REGEX.find(text)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }?.let { return it }
        val cleaned = text.replace("元", "").replace("+", "").replace("-", "").replace(",", "").trim()
        return if (isValidAmount(cleaned)) parseAmountDouble(cleaned) else null
    }
}
