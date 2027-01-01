package com.kelsuita.starroad.auto

import com.kelsuita.starroad.auto.AutoParserCommon.D
import com.kelsuita.starroad.auto.AutoParserCommon.ParsedBillModel
import com.kelsuita.starroad.auto.AutoParserCommon.extractFirstNumber
import com.kelsuita.starroad.auto.AutoParserCommon.isNoiseText
import com.kelsuita.starroad.auto.AutoParserCommon.isValidAmount
import com.kelsuita.starroad.auto.AutoParserCommon.parseAmountDouble
import com.kelsuita.starroad.auto.AutoParserCommon.parseDateTime
import com.kelsuita.starroad.auto.AutoParserCommon.q
import com.kelsuita.starroad.auto.AutoParserCommon.roundCents
import com.kelsuita.starroad.auto.AutoParserCommon.w
import kotlin.math.abs

/**
 * Stateful session for Alipay / MyBank accessibility parsing (flows 2 & 6),
 * caching `交易方式` / `付款方式` across frames until payment completes.
 */
internal class AlipayFlowSession {
    @Volatile
    var active: Boolean = false

    @Volatile
    var flow: Int = 0 // 0 none, 2 pay, 6 bill detail

    @Volatile
    var cachedPaymentMethod: String? = null

    fun reset() {
        active = false
        flow = 0
        cachedPaymentMethod = null
    }
}

/**
 * Branch-by-branch Alipay & MyBank accessibility parser covering:
 * - Flow 2: Alipay payment, NFC "碰一下", credit-card / Huabei repayment, transfer, red packet
 * - Flow 6: Alipay bill detail, YuLiBao (`I`), MyBank (`G`), XiaoHeBao (`H`), balance detail,
 *   medical insurance account, multi-account split, discounts & handling fees
 */
internal object AlipayFallbackParser {
    const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
    const val MYBANK_PACKAGE = "com.mybank.android.phone"

    const val RULE_ID_PAY = "alipay_flow2_pay"
    const val RULE_ID_BILL = "alipay_flow6_bill"
    const val RULE_ID_TRANSFER = "alipay_transfer"
    const val RULE_ID_RED_PACKET_SEND = "alipay_red_packet_send"
    const val RULE_ID_RED_PACKET_RECEIVE = "alipay_red_packet_receive"

    private val PAY_ACTIVITIES = setOf(
        "com.alipay.android.msp.ui.views.MspContainerActivity",
        "com.alipay.android.msp.ui.views.MspUniRenderActivity",
        "com.alipay.android.phone.discovery.o2ohome.SnsCouponDetailActivity",
    )

    private val EXIT_ACTIVITIES = setOf(
        "com.eg.android.AlipayGphone.AlipayLogin",
        "com.alipay.mobile.quinox.LauncherActivity",
        "com.alipay.mobile.bill.list.ui.BillMainListActivity",
    )

    private val STATUS_WORDS_EXACT = setOf(
        "交易成功", "支付成功", "免密支付成功", "自动续费成功", "交易成功(亲情卡付款成功)",
        "有退款", "放款成功", "自动扣款成功", "已全额退款", "退款成功",
        "还款成功", "亲情卡付款成功", "等待对方发货", "等待确认收货", "等待对方确认收货",
        "缴费中", "冻结成功", "充值成功", "赔付成功", "领取中", "收款成功", "提现成功",
        "代付成功", "等待发货", "转账成功", "已收齐", "已关闭，未收齐",
    )

    private val TIME_LABELS = setOf("创建时间", "支付时间", "交易时间", "收款时间", "时间", "时间:")
    private val ACCOUNT_LABELS = setOf("付款方式", "退款方式", "付款信息", "交易方式", "收款方式", "退款到", "冻结方式")
    private val REMARK_LABELS = setOf(
        "商品说明", "红包说明", "红包来自", "放款说明", "还款说明",
        "缴费说明", "转账说明", "交易说明", "订单备注", "备注:",
    )

    fun isSupportedPackage(pkg: String): Boolean = pkg == ALIPAY_PACKAGE || pkg == MYBANK_PACKAGE

    /**
     * Detects Alipay NFC "碰一下" / calculating intermediate screens (Xiaoxing `a4.a.z` when `A`
     * has not settled yet) so [SelectToSpeakService] can schedule a non-blocking delayed rescan.
     */
    fun needsTouchPayRescan(snapshot: A11yNodeSnapshot): Boolean {
        if (snapshot.packageName != ALIPAY_PACKAGE) return false
        val list = snapshot.effectiveLeafTexts()
        if (list.isEmpty()) return false
        val act = snapshot.activityName
        val isTouchActivity = act.endsWith("NResPageActivity") || act.endsWith("NfcPayActivity")
        val isTouchCue = (list.q("碰一下") && list.q("安全支付中")) ||
            (list.w("支付成功") && list.q("计算中")) ||
            (act.endsWith("MspContainerActivity") && list.q("计算中"))
        if (!isTouchActivity && !isTouchCue) return false
        val ready = list.w("支付成功") && !list.q("计算中") &&
            (list.w("交易方式") || list.w("付款方式") || list.q("碰一下立减") || list.w("完成"))
        return !ready
    }

    fun parse(
        snapshot: A11yNodeSnapshot,
        session: AlipayFlowSession = AlipayFlowSession(),
    ): A11yRuleEngine.MatchResult? {
        val pkg = snapshot.packageName
        if (!isSupportedPackage(pkg)) return null
        val rawList = snapshot.effectiveLeafTexts()
        if (rawList.isEmpty()) return null
        val act = snapshot.activityName

        // 1. Flow detection (bill detail checked before pay so non-"账单详情" bills are never hijacked)
        when {
            isBillDetailScene(pkg, rawList) -> {
                session.active = true
                session.flow = 6
            }

            isPayScene(pkg, act, rawList) -> {
                session.active = true
                session.flow = 2
            }

            isExitScene(pkg, act, rawList) -> {
                session.reset()
                return null
            }
        }

        if (!session.active) return null

        // Invalid bill list guard on flow 6
        if (session.flow == 6 && (rawList.w("添加照片") || rawList.w("筛选"))) {
            session.reset()
            return null
        }

        // 2. Success gating & payment-method caching on flow 2
        var isSuccess = rawList.w("支付成功") || rawList.w("充值成功")
        if (session.flow == 2) {
            cacheFlow2PaymentMethod(rawList, session)
            if (!isSuccess) {
                isSuccess = rawList.w("代付成功") ||
                    rawList.w("还款成功") ||
                    rawList.w("银行处理中") ||
                    rawList.w("提现成功") ||
                    rawList.w("转出中，提现申请已提交") ||
                    (rawList.q("成功转入") && rawList.w("付款方式")) ||
                    (rawList.q("元还款成功") && rawList.q("花呗")) ||
                    rawList.w("交易成功") ||
                    rawList.w("退款成功") ||
                    rawList.w("自动扣款成功") ||
                    rawList.w("有退款") ||
                    rawList.w("已全额退款") ||
                    rawList.w("亲情卡付款成功") ||
                    rawList.q("付款成功")
            }
        } else if (session.flow == 6) {
            isSuccess = true
        }

        // 3. Dispatch
        val parsed: Pair<Pair<String, String>, ParsedBillModel>? = if (isSuccess) {
            val model = parseMain(rawList, session.cachedPaymentMethod)
            model?.let {
                val meta = if (session.flow == 2) {
                    RULE_ID_PAY to "支付宝 · 支付"
                } else {
                    RULE_ID_BILL to (if (pkg == MYBANK_PACKAGE) "网商银行 · 账单详情" else "支付宝 · 账单详情")
                }
                meta to it
            }
        } else {
            val isTransferSuccess = rawList.w("转账成功")
            val isReceiptFallback = rawList.q("你已收款") || rawList.w("已收款") || rawList.w("资金待入账")
            val isAliRedPacket = (rawList.w("支付宝红包") || (session.flow == 2 && rawList.q("红包编号"))) &&
                (rawList.q("红包金额") || rawList.q("个红包共") || rawList.q("个，共") ||
                    rawList.q("人已领取") || rawList.q("领取成功") || rawList.w("元"))

            when {
                isTransferSuccess -> parseTransfer(rawList)?.let {
                    (RULE_ID_TRANSFER to "支付宝 · 转账") to it
                }

                isReceiptFallback -> parseMain(rawList, session.cachedPaymentMethod)?.let {
                    (RULE_ID_PAY to "支付宝 · 收款") to it
                }

                isAliRedPacket -> {
                    parseAlipayRedPacketSend(rawList)?.let {
                        (RULE_ID_RED_PACKET_SEND to "支付宝 · 发出红包") to it
                    } ?: parseAlipayRedPacketReceive(rawList)?.let {
                        (RULE_ID_RED_PACKET_RECEIVE to "支付宝 · 领取红包") to it
                    }
                }

                else -> null
            }
        }

        if (parsed == null) return null

        val (meta, model) = parsed
        session.reset()
        return model.toMatchResult(
            pkg = pkg,
            ruleId = meta.first,
            ruleName = meta.second,
            defaultRemark = if (pkg == MYBANK_PACKAGE) "网商银行账单" else "支付宝订单",
        )
    }

    // ==================== Scene Detectors (§3.1) ====================

    private fun isPayScene(pkg: String, act: String, list: List<String>): Boolean {
        if (pkg != ALIPAY_PACKAGE) return false
        if (act.endsWith("MspContainerActivity") && list.q("计算中")) return false
        if (act in PAY_ACTIVITIES ||
            act.endsWith("MspContainerActivity") ||
            act.endsWith("MspUniRenderActivity") ||
            act.endsWith("SnsCouponDetailActivity") ||
            act.endsWith("NResPageActivity") ||
            act.endsWith("NfcPayActivity")
        ) {
            return true
        }
        if (list.q("碰一下") && list.q("安全支付中")) return true
        if (list.w("支付成功") && (list.w("交易方式") || list.w("付款方式") || list.q("碰一下立减")) && list.w("完成")) {
            return true
        }
        if (list.w("完成") &&
            (list.w("提现成功") || list.w("转出中，提现申请已提交")) &&
            list.w("提现金额")
        ) {
            return true
        }
        if ((list.w("向商家付钱") || list.w("向商家付款")) &&
            (list.w("点击可查看付款码数字") || list.w("二维码收款"))
        ) {
            return true
        }
        if (list.w("还款信用卡") && list.w("还款金额") && list.w("银行处理中")) return true
        // Direct transfer / red-packet / pay-success fallback when Activity wasn't captured
        if (list.w("转账成功") && (list.w("收款方") || list.any { it.endsWith("方式") })) return true
        if (list.w("支付宝红包") && (list.q("红包金额") || list.q("个红包共") || list.q("个，共") || list.q("人已领取") || list.q("领取成功") || list.w("元"))) {
            return true
        }
        if (list.w("支付成功") && !isBillDetailScene(pkg, list) && list.D("订单支付成功通知")) return true
        return false
    }

    private fun isBillDetailScene(pkg: String, list: List<String>): Boolean {
        if (!isSupportedPackage(pkg)) return false
        if (list.w("账单详情") || list.w("余额明细详情") || list.w("网商银行·账单详情")) return true
        if (isYuLiBaoScene(list)) return true
        if (list.w("收款详情") && list.w("当前状态")) return true
        if (list.w("账单管理") && list.w("对此订单有疑问")) return true
        if (list.w("收支详情") && list.w("流水号")) return true
        return false
    }

    private fun isExitScene(pkg: String, act: String, list: List<String>): Boolean {
        if (act in EXIT_ACTIVITIES) return true
        if (pkg == ALIPAY_PACKAGE) {
            if (list.w("扫一扫") && list.w("收付款")) return true
            if (list.w("发红包") && list.w("向TA转账")) return true
        }
        return false
    }

    private fun isMyBankScene(list: List<String>): Boolean = list.w("网商银行·账单详情")

    private fun isXiaoHeBaoScene(list: List<String>): Boolean =
        list.w("账单详情") && list.w("评论") && list.w("账单备注")

    private fun isYuLiBaoScene(list: List<String>): Boolean =
        (list.w("转入详情") && list.w("转入到：余利宝")) ||
            (list.w("转出详情") && list.w("从哪转出：余利宝")) ||
            (list.w("收益详情") && (list.w("收益发放： 余利宝") || list.w("收益发放：余利宝")))

    private fun cacheFlow2PaymentMethod(list: List<String>, session: AlipayFlowSession) {
        val tradeIdx = list.indexOf("交易方式")
        if (tradeIdx >= 0 && tradeIdx + 1 < list.size) {
            val cand = list[tradeIdx + 1].replace(" ", "")
            if (cand.isNotEmpty() && cand != "帮助") {
                session.cachedPaymentMethod = cand
                return
            }
        }
        val payIdx = list.indexOf("付款方式")
        if (payIdx >= 0 && payIdx + 1 < list.size) {
            val cand = list[payIdx + 1].replace(" ", "")
            if (cand.isNotEmpty() && cand != "帮助") {
                session.cachedPaymentMethod = cand
            }
        }
    }

    // ==================== Preprocessing & Main Dispatch E(L, 0) ====================

    private fun deduplicateAdjacentPrefixes(raw: List<String>): List<String> {
        val out = raw.toMutableList()
        var i = 1
        while (i < out.size) {
            val prev = out[i - 1]
            val cur = out[i]
            if (prev.isNotEmpty() && cur.startsWith(prev) && cur.length > prev.length) {
                out[i] = cur.substring(prev.length)
                i += 2
            } else {
                i += 1
            }
        }
        return out
    }

    private fun parseMain(rawList: List<String>, cachedMethod: String?): ParsedBillModel? {
        val list = deduplicateAdjacentPrefixes(rawList)
        return when {
            isYuLiBaoScene(list) -> parseYuLiBao(list)
            isMyBankScene(list) -> parseWsBank(list)
            isXiaoHeBaoScene(list) -> parseXiaoHeBao(list)
            else -> parseMainLoop(list, cachedMethod)
        }
    }

    private fun parseMainLoop(list: List<String>, cachedMethod: String?): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        val isBill = list.w("账单详情") || list.w("账单管理")
        val hasOrderAmount = list.w("订单金额")
        if (list.w("收支详情")) {
            model.account = "支付宝"
        }
        var transferFlag = false
        var accountFromReceiveLabel = false

        var i = 0
        while (i < list.size) {
            val s = list[i]
            val hasNext = i + 1 < list.size

            // 1.1 转账备注 / 收款方
            if (s == "转账备注" && hasNext) {
                val v = list[i + 1]
                when {
                    v.contains("支付宝小荷包") -> {
                        model.remark = v
                        model.detailType = 2
                    }

                    v != "转账" -> {
                        model.remark = "转账-$v"
                    }

                    else -> {
                        transferFlag = true
                    }
                }
                i += 2
                continue
            }
            if (s == "收款方" && hasNext) {
                model.remark = list[i + 1]
                i += 2
                continue
            }

            // 1.2 信用卡还款成功
            if ((s == "还款成功" || s == "银行处理中") &&
                list.w("还款信用卡") &&
                (list.w("实付金额") || list.w("还款金额"))
            ) {
                val baseIdx = list.indexOf("实付金额").takeIf { it >= 0 } ?: list.indexOf("还款金额")
                val amtIdx = baseIdx + 2
                val amtCandidate = list.getOrNull(amtIdx)?.let { cleanYuan(it) }
                if (isValidAmount(amtCandidate)) {
                    model.setAmount(amtCandidate!!)
                    model.detailType = 2
                    val cardIdx = list.indexOf("还款信用卡") + 1
                    list.getOrNull(cardIdx)?.let { model.account2 = it }
                    model.account = cachedMethod
                    model.shop = "信用卡还款"
                    break
                }
            }

            // 1.3 无账单标记的支付成功页 (isBill == false)
            if (!isBill && !model.hasAmount && (s == "支付成功" || s == "代付成功" || s == "提现成功") && hasNext) {
                val next1 = list[i + 1]
                if (next1.startsWith("预计")) {
                    break
                }
                var amtPos = i + 1
                if (next1 == "¥" || next1 == "￥") {
                    amtPos = i + 2
                }
                val cand1 = list.getOrNull(amtPos)?.let { cleanYuan(it) }
                if (isValidAmount(cand1)) {
                    model.setAmount(cand1!!)
                    if (s == "代付成功") {
                        model.remark = "支付宝代付"
                    }
                }
                if (cand1 != "优惠" && !list.w("查看往来记录")) {
                    val cand2Raw = list.getOrNull(amtPos + 1)
                    val cand2 = cand2Raw?.let { cleanYuan(it) }
                    if (!model.hasAmount && isValidAmount(cand2)) {
                        model.setAmount(cand2!!)
                    } else if (!cand2Raw.isNullOrBlank() &&
                        !cand2Raw.endsWith("方式") &&
                        !cand2Raw.endsWith("金额") &&
                        model.remark.isNullOrBlank()
                    ) {
                        var found: String? = null
                        for (k in (amtPos + 2) until list.size) {
                            if (list[k].startsWith("¥") || list[k].startsWith("￥")) {
                                val prevK = list[k - 1]
                                if (!prevK.endsWith("方式") && !prevK.endsWith("金额")) {
                                    found = prevK
                                }
                                break
                            }
                        }
                        model.remark = found ?: cand2Raw
                    }
                }
                if (!model.hasAmount && i > 0 && list[i - 1].endsWith("元")) {
                    val prevAmt = extractFirstNumber(list[i - 1])
                    if (isValidAmount(prevAmt)) {
                        model.setAmount(prevAmt!!)
                    }
                }
                i += 1
                continue
            }

            // 1.4 状态行 + 上一项金额
            if (!model.hasAmount && i > 0 && isStatusWord(s, isBill)) {
                val prev = list[i - 1]
                if (prev == "支出NaN元") {
                    return null
                }
                val num = extractFirstNumber(prev)
                if (isValidAmount(num)) {
                    model.setAmount(num!!)
                    when {
                        s == "还款成功" && i > 1 -> {
                            model.account2 = list[i - 2]
                            if (model.account2 == "备用金") {
                                model.account = "支付宝"
                                model.detailType = 3
                                if (model.amount > 500.0 && model.amount < 510.0) {
                                    model.interestYuan = model.amount - 500.0
                                }
                                model.shop = "备用金还款"
                            } else {
                                model.detailType = 2
                                model.shop = "信用还款"
                            }
                        }

                        s == "放款成功" && i > 1 -> {
                            model.detailType = 3
                            model.account = list[i - 2]
                            model.account2 = "支付宝"
                        }

                        s == "退款成功" -> {
                            model.detailType = 1
                            val r = if (i > 1) "${list[i - 2]}-退款" else "退款"
                            model.remark = r
                            model.shop = r
                        }

                        prev.contains("+") -> {
                            model.detailType = 1
                            model.remark = "支付宝收款"
                        }

                        i > 1 -> {
                            model.shop = list[i - 2]
                            if (model.remark.isNullOrBlank()) {
                                model.remark = list[i - 2]
                            }
                        }

                        else -> {
                            model.remark = "支付宝付款"
                        }
                    }
                    if (model.detailType == 0 &&
                        prev.endsWith("元") &&
                        prev != "0元" &&
                        !prev.startsWith("支出") &&
                        !list.w("亲情卡")
                    ) {
                        model.detailType = 1
                    }
                    if (model.detailType == 1 && model.shop?.contains("***") == true) {
                        model.shop = "支付宝收款"
                    }
                }
                i += 1
                continue
            }

            // 1.5 行内金额 (!hasAmount && contains ¥/￥ or startsWith -/+)
            val isPrefixDiscountToken = (s.startsWith("-￥") || s.startsWith("-¥")) && i > 1 && model.detailType == 0
            if (!model.hasAmount &&
                !isPrefixDiscountToken &&
                (s.contains("￥") || s.contains("¥") || s.startsWith("-") || s.startsWith("+"))
            ) {
                var raw = s
                var clean = s.replace("￥", "").replace("¥", "").replace(",", "").replace("+", "").trim()
                var consumedNext = false
                if (!isValidAmount(clean) && hasNext) {
                    val nextClean = list[i + 1].replace("￥", "").replace("¥", "").replace(",", "").replace("+", "").trim()
                    if (isValidAmount(nextClean)) {
                        raw = list[i + 1]
                        clean = nextClean
                        consumedNext = true
                    }
                }
                val skipInline = list.w("使用密码") || list.q("本服务由") || list.q("正在付款中") || list.w("付款成功")
                if (isValidAmount(clean) && !skipInline) {
                    model.setAmount(clean)
                    val prev = list.getOrNull(i - 1)
                    if (prev != null) {
                        when {
                            prev == "收款金额" -> {
                                model.detailType = 1
                                clean = "收款"
                            }

                            prev.contains(".") && prev.contains(":") -> {
                                val t = parseDateTime(prev, "yyyy.MM.dd HH:mm:ss")
                                if (t > 0L) {
                                    model.timeMillis = t
                                    model.timeRaw = prev
                                    val r = list.getOrNull(i - 2).orEmpty()
                                    if (r.isNotEmpty()) {
                                        model.remark = r
                                        if (r.contains("-")) {
                                            model.shop = r.substringBefore("-")
                                        }
                                        when {
                                            r.contains("买入-") -> {
                                                model.detailType = 2
                                                model.account = "余额宝"
                                                model.account2 = r.substringAfter("买入-")
                                            }

                                            r.contains("还款-") -> {
                                                model.detailType = 2
                                                model.account = "余额宝"
                                                model.account2 = r.substringAfter("还款-")
                                            }

                                            r.contains("支付") -> {
                                                model.account = "余额宝"
                                            }
                                        }
                                    }
                                }
                            }

                            prev.contains("-") && prev.contains(":") -> {
                                val t = parseDateTime(prev, "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss")
                                if (t > 0L) {
                                    model.timeMillis = t
                                    model.timeRaw = prev
                                    val prev3 = list.getOrNull(i - 3).orEmpty()
                                    val prev2 = list.getOrNull(i - 2).orEmpty()
                                    when {
                                        prev3.contains("转入") || prev3.contains("收款到") || prev3.contains("基金卖出") -> {
                                            model.detailType = 2
                                            model.account2 = prev2
                                            model.shop = "转账"
                                        }

                                        prev3.contains("转出") -> {
                                            model.detailType = 2
                                            model.account = prev2
                                            model.shop = "转账"
                                        }

                                        prev3.isNotEmpty() -> {
                                            model.shop = prev3
                                            model.remark = prev3
                                            model.account = "余额宝"
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // '+' sign / remark epilogue
                    if (raw.contains("+")) {
                        if ((model.remark == "充值" || prev == "余额充值") && list.q("本服务由")) {
                            model.detailType = 2
                            model.account2 = "支付宝"
                            model.account = ""
                        } else {
                            if (model.remark.isNullOrBlank()) {
                                val counterparty = prev?.takeIf {
                                    it != "账单详情" && it != "返回" && it != "收款金额" && !it.contains(":")
                                }
                                model.remark = counterparty ?: "支付宝收款"
                                if (counterparty != null && model.shop.isNullOrBlank()) {
                                    model.shop = counterparty
                                }
                            }
                            model.detailType = 1
                        }
                    } else if (model.remark.isNullOrBlank()) {
                        val fallbackTitle = prev?.takeIf {
                            it != "账单详情" && it != "返回" && !it.contains(":")
                        } ?: clean
                        model.shop = fallbackTitle
                        model.remark = fallbackTitle
                        if ((fallbackTitle == "提现" || fallbackTitle == "余额提现" || fallbackTitle.startsWith("信用卡还款-")) &&
                            list.q("本服务由")
                        ) {
                            model.detailType = 2
                            if (fallbackTitle.startsWith("信用卡还款-")) {
                                model.account2 = fallbackTitle.removePrefix("信用卡还款-")
                            }
                        }
                    }
                    i += if (consumedNext) 2 else 1
                    continue
                }
            }

            // 1.6 转入余额宝 / 支出: / 收入: / 账户方式
            if (s.startsWith("成功转入") && s.endsWith("元") && !model.hasAmount) {
                val v = extractFirstNumber(s)
                if (isValidAmount(v)) {
                    model.setAmount(v!!)
                    model.detailType = 2
                    model.account2 = "余额宝"
                    model.shop = "转入余额宝"
                }
                i += 1
                continue
            }
            if ((s == "支出:" || s == "收入:") && !model.hasAmount && hasNext) {
                val v = list[i + 1].replace("元", "").replace(",", "").trim()
                if (isValidAmount(v)) {
                    model.setAmount(v)
                    model.detailType = if (s == "支出:") 0 else 1
                }
                i += 2
                continue
            }
            if ((s.startsWith("支出") || s.startsWith("收入")) && s.endsWith("元") && !model.hasAmount) {
                val v = extractFirstNumber(s)
                if (isValidAmount(v)) {
                    model.setAmount(v!!)
                    model.detailType = if (s.startsWith("收入")) 1 else 0
                    val prev = list.getOrNull(i - 1)
                    if (!prev.isNullOrBlank() && prev != "账单详情" && prev != "返回") {
                        model.shop = prev
                        if (model.remark.isNullOrBlank()) model.remark = prev
                    }
                }
                i += 1
                continue
            }
            if (s in ACCOUNT_LABELS && hasNext) {
                var idx = i + 1
                if (list[idx] == "帮助" && idx + 1 < list.size) {
                    idx += 1
                }
                if (s == "交易方式" && idx + 3 < list.size &&
                    (list[idx + 1].startsWith("¥") || list[idx + 1].startsWith("￥")) &&
                    (list[idx + 3].startsWith("¥") || list[idx + 3].startsWith("￥"))
                ) {
                    val a1 = cleanYuan(list[idx + 1])
                    val a2 = cleanYuan(list[idx + 3])
                    if (isValidAmount(a1) && isValidAmount(a2)) {
                        model.multiAccountParts.clear()
                        model.multiAccountParts.add(list[idx].trim() to roundCents(parseAmountDouble(a1)))
                        model.multiAccountParts.add(list[idx + 2].trim() to roundCents(parseAmountDouble(a2)))
                        model.account = null
                        i = idx + 4
                        continue
                    }
                } else if (idx + 1 < list.size &&
                    list[idx].contains(".") && list[idx].contains(" ") &&
                    list[idx + 1].contains(".") && list[idx + 1].contains(" ")
                ) {
                    val p1 = splitSpaceAccountAmount(list[idx])
                    val p2 = splitSpaceAccountAmount(list[idx + 1])
                    if (p1 != null && p2 != null) {
                        model.multiAccountParts.clear()
                        model.multiAccountParts.add(p1)
                        model.multiAccountParts.add(p2)
                        model.account = null
                        i = idx + 2
                        continue
                    }
                }
                val accVal = list[idx].trim()
                if (s == "收款方式") {
                    if (model.detailType == 1) {
                        model.account = accVal
                        accountFromReceiveLabel = true
                    } else if (model.account != null || model.detailType == 2) {
                        model.account2 = accVal
                    } else {
                        model.account = accVal
                        accountFromReceiveLabel = true
                    }
                } else {
                    if (accountFromReceiveLabel && !model.account.isNullOrBlank() && model.account2.isNullOrBlank()) {
                        model.account2 = model.account
                        accountFromReceiveLabel = false
                    }
                    model.account = accVal
                }
                if (s.contains("付款") && model.detailType == 1) {
                    model.detailType = 0
                }
                i = idx + 1
                continue
            }

            // 1.7 时间类
            if (s in TIME_LABELS && hasNext) {
                if (!(s == "创建时间" && model.timeMillis > 0L)) {
                    val raw = list[i + 1]
                    val parsed = parseDateTime(raw, "yyyy-MM-dd HH:mm:ss", "yyyy.MM.dd HH:mm", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = raw
                    }
                }
                i += 2
                continue
            }

            // 1.8 说明/备注类
            if (s in REMARK_LABELS && hasNext) {
                var v = list[i + 1]
                when {
                    s == "红包说明" && (model.shop == null || !model.shop!!.endsWith("退款")) -> {
                        if (model.remark == "支付宝收款") {
                            model.remark = model.shop ?: "支付宝红包"
                        }
                        model.shop = "红包"
                    }

                    s == "商品说明" -> {
                        if (!v.startsWith("商户单号")) {
                            if (v.contains("-美团App-")) {
                                v = v.substringBefore("-美团App-")
                            }
                            model.remark = if (!model.remark.isNullOrBlank()) "$v-${model.remark}" else v
                            applyProductDescTransferRules(v, list, model)
                        }
                    }

                    else -> {
                        if (model.remark?.endsWith("-退款") != true) {
                            model.remark = if (model.remark.isNullOrBlank() ||
                                model.remark!!.startsWith("支付宝收款") ||
                                s == "备注:"
                            ) {
                                v
                            } else {
                                "$v-${model.remark}"
                            }
                        }
                    }
                }
                i += 2
                continue
            }

            // 1.9 账户/到账/提现/转出类
            when {
                (s == "还款到" || s == "提现到" || s == "转入账户" || s == "到账银行卡") && hasNext -> {
                    model.detailType = 2
                    model.account2 = list[i + 1]
                    i += 2
                    continue
                }

                s == "提交转出申请" && hasNext -> {
                    model.detailType = 2
                    model.account2 = list[i + 1].substringBefore('\n')
                    i += 2
                    continue
                }

                s == "提现说明" -> {
                    model.account = "支付宝"
                    model.shop = "提现"
                    i += 1
                    continue
                }

                s == "转出说明" && hasNext -> {
                    val v = list[i + 1]
                    if (v.contains("-转出到")) {
                        model.account = v.substringBefore("-转出到")
                    }
                    i += 2
                    continue
                }

                s == "付款账户" && i + 2 < list.size -> {
                    model.account = list[i + 1] + list[i + 2]
                    i += 3
                    continue
                }

                s == "收款账户" && i + 2 < list.size -> {
                    model.account2 = list[i + 1] + list[i + 2]
                    i += 3
                    continue
                }

                s == "对方账户" && hasNext -> {
                    model.account2 = list[i + 1]
                    i += 2
                    continue
                }

                s == "从哪转出：余利宝" -> {
                    model.account = "余利宝"
                    i += 1
                    continue
                }
            }

            // 1.10 充值/手续费/提现
            when {
                s == "充值成功" && hasNext -> {
                    val v = cleanYuan(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        if (list.q("话费")) {
                            model.detailType = 0
                            model.shop = "话费"
                            model.remark = "话费充值"
                        } else {
                            model.detailType = 2
                            model.account2 = "支付宝"
                        }
                    }
                    i += 2
                    continue
                }

                s == "服务费" && hasNext -> {
                    var v = cleanYuan(list[i + 1])
                    var consumed = 2
                    if (v.isEmpty() && i + 2 < list.size) {
                        v = cleanYuan(list[i + 2])
                        consumed = 3
                    }
                    if (isValidAmount(v)) {
                        model.handlingFeeYuan = parseAmountDouble(v)
                        model.outIncludeHandlingFee = false
                    }
                    i += consumed
                    continue
                }

                s == "提现金额" && hasNext -> {
                    val v = cleanYuan(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 2
                        model.account = "支付宝"
                    }
                    i += 2
                    continue
                }

                s == "充值说明" && hasNext -> {
                    model.remark = list[i + 1]
                    i += 2
                    continue
                }
            }

            // 1.11 留言 / 服务详情 / 订单详情 / 交易详情
            if ((s == "付款方留言" || s == "付款备注" || s == "服务详情" || s == "订单详情" || s == "交易详情") && hasNext) {
                var nextIdx = i + 2
                if (s == "服务详情" || s == "订单详情" || s == "交易详情") {
                    val v1 = list[i + 1]
                    if (v1 != "代付成功" && v1 != "商品图片" && !isNoiseText(v1) && i + 2 < list.size) {
                        val v2 = list[i + 2]
                        if (v2 != "更多") {
                            model.remark = v2
                            nextIdx = i + 3
                            if (s == "交易详情" && i + 4 < list.size &&
                                list.subList(i + 4, list.size).any {
                                    (it.startsWith("共") && it.endsWith("件")) || it == "退票改签"
                                }
                            ) {
                                val sb = StringBuilder()
                                var k = i + 4
                                while (k < list.size) {
                                    val tk = list[k]
                                    if ((tk.startsWith("共") && tk.endsWith("件")) || tk == "更多" || tk == "退票改签") {
                                        k++
                                        continue
                                    }
                                    if (!isNoiseText(tk)) sb.append(tk)
                                    k++
                                }
                                if (sb.isNotEmpty()) model.remark = sb.toString()
                            } else if (i + 3 < list.size && list[i + 3].contains("支付场景")) {
                                model.remark = "${model.remark}-${list[i + 3]}"
                                nextIdx = i + 4
                            }
                        }
                    }
                } else {
                    val v = list[i + 1]
                    if (v != "更多") {
                        model.remark = if (!model.remark.isNullOrBlank()) "${model.remark}-$v" else v
                    }
                }
                val r = model.remark.orEmpty()
                if (r.contains("小猪攒钱")) {
                    model.detailType = 2
                    model.account2 = "余额宝"
                } else if (r.contains("买入") && r.contains("蚂蚁财富")) {
                    model.detailType = 2
                    model.account2 = "蚂蚁财富"
                }
                i = nextIdx
                continue
            }

            // 1.12 交易类型 / 医保 / 订单金额 / 优惠 / 还款
            when {
                s == "交易类型" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = v
                    model.shop = v
                    if (v == "信用卡还款") model.detailType = 2
                    i += 2
                    continue
                }

                s.startsWith("还款成功，") -> {
                    model.detailType = 2
                    model.account = ""
                    model.account2 = s.removePrefix("还款成功，").trim()
                    model.remark = "支付宝信用卡还款"
                }

                s.startsWith("支付成功，银行处理中") && list.q("信用卡还款") -> {
                    model.detailType = 2
                    model.remark = "支付宝信用卡还款"
                }

                s.startsWith("银行处理中") && list.q("还款信用卡") -> {
                    model.detailType = 2
                    model.remark = "支付宝信用卡还款"
                }

                s.endsWith("元还款成功") && list.q("花呗") -> {
                    val v = s.removeSuffix("元还款成功").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.setAmount(v)
                        model.detailType = 2
                        model.remark = "花呗还款"
                        model.account2 = "花呗"
                    }
                }

                s == "医保个人账户支付金额" && hasNext -> {
                    val v = cleanYuan(list[i + 1])
                    if (isValidAmount(v) && (!model.hasAmount || model.amount <= 0.0)) {
                        model.setAmount(v)
                        model.account = "医保个人账户"
                    }
                    i += 2
                    continue
                }

                s == "订单金额" && model.hasAmount && model.detailType == 0 && hasNext -> {
                    val v = cleanYuan(list[i + 1])
                    if (isValidAmount(v)) {
                        val orig = parseAmountDouble(v)
                        if (orig > model.amount) {
                            model.preferentialYuan = orig - model.amount
                        }
                    }
                    i += 2
                    continue
                }

                // Ele.me helper x(L, s, i) -> AutoParserBase.a(entity, L[i + 4])
                s == "饿了么" && i + 4 < list.size && list[i + 1] == "右箭头" -> {
                    val target = list[i + 4].trim()
                    if (target.isNotEmpty()) {
                        model.remark = if (model.remark.isNullOrBlank()) target else "$target-${model.remark}"
                    }
                    i += 2
                    continue
                }

                // Standalone earnings / redemption semantics (block157 edge alignment)
                (s == "收益发放" || s == "奖励发放" || s == "余额收益") -> {
                    if (model.detailType == 0) model.detailType = 1
                    if (model.shop.isNullOrBlank()) model.shop = s
                }

                (s.contains("理财赎回") || s.contains("卖出至")) && model.detailType == 0 -> {
                    model.detailType = 2
                }

                !model.hasAmount && (s.startsWith("-￥") || s.startsWith("-¥")) && i > 1 && model.detailType == 0 -> {
                    val v = s.removePrefix("-￥").removePrefix("-¥").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.preferentialYuan += parseAmountDouble(v)
                    }
                }

                isBill && model.hasAmount && model.detailType == 0 && !hasOrderAmount &&
                    s.startsWith("-") && s.contains(".") -> {
                    val v = s.removePrefix("-").replace(",", "").trim()
                    if (isValidAmount(v)) {
                        model.preferentialYuan += parseAmountDouble(v)
                    }
                }
            }

            i += 1
        }

        // 1.13 Epilogue
        if (!model.hasAmount || model.amount <= 0.0) return null
        model.account = normalizeAlipayAccount(model.account)
        model.account2 = normalizeAlipayAccount(model.account2)
        if (model.multiAccountParts.isNotEmpty()) {
            val normalized = model.multiAccountParts.map { (name, cents) ->
                (normalizeAlipayAccount(name) ?: name) to cents
            }
            model.multiAccountParts.clear()
            model.multiAccountParts.addAll(normalized)
        }
        if (transferFlag && model.detailType != 1 && !model.remark.isNullOrBlank()) {
            model.remark = "转账给${model.remark}"
        }
        when {
            model.detailType == 2 -> {
                if (model.shop.isNullOrBlank()) model.shop = "转账"
            }

            model.detailType == 1 && model.account.isNullOrBlank() -> {
                model.account = if (model.remark?.contains("余额宝") == true) "余额宝" else "支付宝"
                model.account2 = null
            }
        }
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark?.takeIf(String::isNotBlank) ?: "支付宝订单"
        }
        model.shop = normalizeAlipayShop(model.shop, model.remark)
        return model
    }

    private fun applyProductDescTransferRules(v: String, list: List<String>, model: ParsedBillModel) {
        when {
            v.contains("-转出到") -> {
                model.detailType = 2
                model.account = v.substringBefore("-转出到")
                model.account2 = v.substringAfter("-转出到")
            }

            v == "转账收款到余额宝" || v.startsWith("余额宝-笔笔攒") -> {
                model.detailType = 2
                model.account2 = "余额宝"
            }

            v == "余利宝转入" -> {
                model.detailType = 2
                model.account2 = "余利宝"
            }

            v.contains("-买入") -> {
                model.detailType = 2
                if (model.account == null) model.account = ""
                model.account2 = v.replace("-买入", "")
            }

            v.contains("买入-") -> {
                model.detailType = 2
                if (model.account == null) model.account = ""
                model.account2 = v.substringAfter("买入-")
            }

            v.contains("-卖出至") -> {
                model.detailType = 2
                model.account = v.substringBefore("-卖出至")
                model.account2 = v.substringAfter("-卖出至", "")
            }

            v.contains("理财赎回-") -> {
                model.detailType = 2
                model.account = v.replace("理财赎回-", "")
                if (model.account2 == null) model.account2 = ""
            }

            v.endsWith("转入") -> {
                model.detailType = 2
                if (model.account == null) model.account = ""
                model.account2 = if (v.contains("-")) v.substringBefore("-") else ""
                if (model.hasAmount) {
                    val idx = list.indexOf("转入金额")
                    val transferAmtStr = if (idx >= 0 && idx + 1 < list.size) extractFirstNumber(list[idx + 1]) else null
                    if (isValidAmount(transferAmtStr)) {
                        val tAmt = parseAmountDouble(transferAmtStr!!)
                        if (tAmt > model.amount) {
                            model.handlingFeeYuan = abs(model.amount - tAmt)
                        }
                    }
                }
            }

            v.startsWith("支付宝转入到") -> {
                model.detailType = 2
                model.account = "支付宝"
                model.account2 = v.substringAfter("转入到")
            }

            v == "支付宝小荷包-转出" -> {
                model.detailType = 2
                model.account = "支付宝小荷包"
                model.account2 = "支付宝"
            }
        }
    }

    // ==================== Sub-parsers F / G / H / I (§3) ====================

    /** F(L): Alipay transfer success. */
    private fun parseTransfer(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                s == "收款方" && hasNext -> {
                    model.remark = "转账给${list[i + 1]}"
                }

                s == "转账成功" && i < list.size - 2 -> {
                    val c1 = cleanYuan(list[i + 1])
                    if (isValidAmount(c1)) {
                        model.setAmount(c1)
                    } else {
                        val c2 = cleanYuan(list[i + 2])
                        if (isValidAmount(c2)) model.setAmount(c2)
                    }
                }

                model.account == null && s.length == 4 && s.endsWith("方式") && hasNext -> {
                    var acc = list[i + 1]
                    val next2 = list.getOrNull(i + 2)
                    if (next2 != null && next2.startsWith("(") && next2.endsWith(")")) {
                        acc += next2
                    }
                    model.account = acc
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (!model.account.isNullOrBlank() && model.remark.isNullOrBlank()) {
            model.remark = "支付宝转账"
        }
        model.account = normalizeAlipayAccount(model.account)
        model.shop = model.remark
        return model
    }

    /** G(L): MyBank (`网商银行·账单详情`). */
    private fun parseWsBank(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                !model.hasAmount && (s == "¥" || s == "￥") && i + 2 < list.size -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        var nameIdx = i - 2
                        if (nameIdx >= 0) {
                            var name = list[nameIdx]
                            if (name == "icon" && nameIdx - 1 >= 0) {
                                name = list[nameIdx - 1]
                            }
                            when (list[i + 2]) {
                                "退款成功" -> {
                                    model.detailType = 1
                                    model.shop = "退款"
                                    model.remark = name
                                }

                                "转入成功" -> {
                                    model.detailType = 2
                                    if (name == "余利宝") model.account2 = "余利宝"
                                }

                                "转出成功" -> {
                                    model.detailType = 2
                                    if (name == "余利宝") model.account = "余利宝"
                                }

                                else -> {
                                    model.shop = name
                                    model.remark = name
                                }
                            }
                        }
                    }
                }

                s == "交易类型" && hasNext -> {
                    val v = list[i + 1]
                    model.shop = v
                    when (v) {
                        "还信用卡", "还款" -> {
                            model.detailType = 2
                            model.remark = ""
                            model.shop = "信用卡还款"
                            val a2 = model.account2
                            if (!a2.isNullOrBlank() && !a2.endsWith("信用卡")) {
                                model.account2 = "${a2}信用卡"
                            }
                        }

                        "结息" -> {
                            model.detailType = 1
                            model.shop = "利息"
                        }

                        "存入" -> {
                            model.detailType = 1
                        }
                    }
                }

                (s == "付款账户" || s == "付款机构") && hasNext -> model.account = list[i + 1]
                (s == "收款账户" || s == "收款机构") && hasNext -> model.account2 = list[i + 1]
                s in TIME_LABELS && hasNext -> {
                    val parsed = parseDateTime(list[i + 1], "yyyy-MM-dd HH:mm:ss", "yyyy.MM.dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = list[i + 1]
                    }
                }

                s == "备注" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = if (model.detailType == 2 && v.contains("余利宝")) "" else v
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.detailType != 2 && model.account.isNullOrBlank()) {
            model.account = "网商银行"
        }
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark?.takeIf(String::isNotBlank) ?: "网商银行账单"
        }
        model.shop = normalizeAlipayShop(model.shop, model.remark)
        return model
    }

    /** H(L): Alipay XiaoHeBao (`账单详情` + `评论` + `账单备注`). */
    private fun parseXiaoHeBao(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i + 1 < list.size
            when {
                !model.hasAmount && i > 0 && hasNext &&
                    (s == "交易成功" || s.contains("提现成功") || s.contains("付款成功") || s == "退款成功") -> {
                    val prev = list[i - 1]
                    val v = extractFirstNumber(prev)
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        if (s == "退款成功") {
                            model.detailType = 1
                            model.shop = "退款"
                        } else if (prev.startsWith("+")) {
                            model.detailType = 1
                        }
                    }
                }

                s == "转账说明" && hasNext -> {
                    val v = list[i + 1]
                    model.remark = v
                    when {
                        v.endsWith("收益") -> model.detailType = 1
                        v.startsWith("转出到") -> {
                            model.detailType = 2
                            model.account = "支付宝小荷包"
                            model.account2 = normalizeAlipayAccount(v.removePrefix("转出到"))
                        }

                        v.contains("转入") -> {
                            model.detailType = 2
                            model.account2 = "支付宝小荷包"
                        }

                        v.contains("转出") -> {
                            model.detailType = 2
                            model.account = "支付宝小荷包"
                        }
                    }
                }

                s == "账单分类" && hasNext && model.shop.isNullOrBlank() -> {
                    model.shop = list[i + 1]
                }

                s in TIME_LABELS && hasNext -> {
                    val parsed = parseDateTime(list[i + 1], "yyyy-MM-dd HH:mm:ss", "yyyy.MM.dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = list[i + 1]
                    }
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.detailType != 2 && model.account.isNullOrBlank()) {
            model.account = "支付宝小荷包"
        }
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark?.takeIf(String::isNotBlank) ?: "小荷包账单"
        }
        model.shop = normalizeAlipayShop(model.shop, model.remark)
        return model
    }

    /** I(L): YuLiBao transfer-in / transfer-out / earnings. */
    private fun parseYuLiBao(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        var n = 0
        while (n < list.size) {
            val s = list[n]
            when {
                s == "转入" && n + 2 < list.size -> {
                    val v = extractFirstNumber(list[n + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.timeMillis = parseDateTime(list[n + 1], "yyyy.MM.dd HH:mm", "yyyy-MM-dd HH:mm:ss")
                        model.timeRaw = list[n + 1]
                        model.detailType = 2
                        model.account2 = "余利宝"
                        model.shop = "转入余利宝"
                        n += 3
                        continue
                    }
                }

                s.startsWith("付款账号：") -> {
                    model.account = s.removePrefix("付款账号：").trim()
                }

                s.startsWith("转出到") && n + 2 < list.size -> {
                    val v = extractFirstNumber(list[n + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.timeMillis = parseDateTime(list[n + 1], "yyyy.MM.dd HH:mm", "yyyy-MM-dd HH:mm:ss")
                        model.timeRaw = list[n + 1]
                        model.detailType = 2
                        model.account = "余利宝"
                        model.account2 = s.removePrefix("转出到").trim()
                        model.shop = "余利宝转出"
                        n += 3
                        continue
                    }
                }

                s.startsWith("收款账号：") -> {
                    model.account2 = s.removePrefix("收款账号：").trim()
                }

                (s == "收益" || s.endsWith("奖励发放") || s.endsWith("收益发放")) && n + 2 < list.size -> {
                    val v = extractFirstNumber(list[n + 2])
                    if (isValidAmount(v)) {
                        model.setAmount(v!!)
                        model.timeMillis = parseDateTime(list[n + 1], "yyyy.MM.dd HH:mm", "yyyy-MM-dd HH:mm:ss")
                        model.timeRaw = list[n + 1]
                        model.detailType = 1
                        model.account = "余利宝"
                        model.remark = "余利宝收益"
                        model.shop = "余利宝收益"
                        n += 3
                        continue
                    }
                }
            }
            n += 1
        }
        return model.takeIf { it.hasAmount && it.amount > 0.0 }
    }

    // ==================== Alipay Red Packet h.u / h.v (§9) ====================

    private fun parseAlipayRedPacketSend(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            when {
                // H1: 已领取...个，共.../X元
                s.contains("已领取") && s.contains("个，共") && s.contains("/") -> {
                    val idx = s.indexOf('元')
                    val slash = s.lastIndexOf('/')
                    if (idx > 4 && slash in 0 until idx) {
                        val cand = s.substring(slash + 1, idx).replace(",", "").trim()
                        if (isValidAmount(cand)) model.setAmount(cand)
                        model.remark = if (i < 1 || list[i - 1].startsWith("恭喜发财")) {
                            "支付宝红包"
                        } else {
                            "支付宝红包-${list[i - 1]}"
                        }
                        break
                    }
                }

                // H2: 红包金额X元
                s.contains("红包金额") -> {
                    val idx = s.indexOf('元')
                    if (idx > 4) {
                        val cand = s.substring(0, idx).replace("红包金额", "").replace(",", "").trim()
                        if (isValidAmount(cand)) model.setAmount(cand)
                        model.remark = "支付宝红包"
                        break
                    }
                }

                // H4: 人已领取...X元
                s.contains("人已领取") -> {
                    val idx = s.indexOf('元')
                    val start = s.indexOf("人已领取") + 6
                    if (idx > 4 && start < idx) {
                        val cand = s.substring(start, idx).replace(",", "").trim()
                        if (isValidAmount(cand)) model.setAmount(cand)
                        model.remark = if (i < 1 || list[i - 1].startsWith("恭喜发财")) {
                            "支付宝红包"
                        } else {
                            "支付宝红包-${list[i - 1]}"
                        }
                        break
                    }
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        model.shop = "红包"
        return model
    }

    private fun parseAlipayRedPacketReceive(list: List<String>): ParsedBillModel? {
        val model = ParsedBillModel(detailType = 1)
        for (i in 3 until list.size) {
            if (list[i] == "元") {
                val cand = list[i - 1].replace(",", "").trim()
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    model.remark = "${list[i - 3]}的红包"
                    break
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        model.account = "支付宝"
        model.shop = "红包"
        return model
    }

    // ==================== Normalization Helpers ====================

    private fun isStatusWord(s: String, isBill: Boolean): Boolean =
        s in STATUS_WORDS_EXACT ||
            s.startsWith("已退款(¥") ||
            s.startsWith("已退款(￥") ||
            s.contains("转入成功") ||
            s.contains("转出成功") ||
            (!isBill && s.contains("付款成功"))

    private fun normalizeAlipayAccount(raw: String?): String? {
        val s = raw?.trim() ?: return null
        if (s.isEmpty()) return s
        return when {
            s == "账户余额" || s == "余额" -> "支付宝"
            s.contains("邮储银行信用购") -> "花呗"
            else -> s
        }
    }

    private fun normalizeAlipayShop(shop: String?, remark: String?): String? {
        if (shop == "滴滴出行" && remark != null &&
            (remark.contains("单车") || remark.contains("自行车") || remark.contains("电动车"))
        ) {
            return "自行车"
        }
        return shop
    }

    private fun cleanYuan(s: String): String =
        s.replace("￥", "").replace("¥", "").replace("元", "").replace(",", "").trim()

    private fun splitSpaceAccountAmount(raw: String): Pair<String, Long>? {
        val idx = raw.lastIndexOf(' ')
        if (idx <= 0 || idx >= raw.lastIndex) return null
        val name = raw.substring(0, idx).trim()
        val amt = cleanYuan(raw.substring(idx + 1))
        if (name.isEmpty() || !isValidAmount(amt)) return null
        return name to roundCents(parseAmountDouble(amt))
    }
}
