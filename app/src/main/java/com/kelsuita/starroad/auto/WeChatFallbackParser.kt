package com.kelsuita.starroad.auto

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Stateful WeChat accessibility rule engine implementing Starroad's branch-by-branch WeChat
 * specification across flows 1 / 3 / 11 / 12, cross-screen payment-method caching, LQT
 * (零钱通), 14+ bill-detail types, merchant receipt details, transfer received/pending pages,
 * and WeChat red-packet send/receive parsing.
 *
 * Key behavior:
 * - On payment-confirmation sheets (`付款方式` + `使用密码`/`使用指纹`/`更改`) and LQT transfer-in
 *   (`WalletLqtSaveFetchUI`), silently caches the selected payment method in [WeChatFlowSession]
 *   without popping up a confirm overlay.
 * - Emits a [A11yRuleEngine.MatchResult] only once a completion/bill/receipt/red-packet screen
 *   is reached, attaching the cached payment method, merchant (`shopName`), transfer counterparty
 *   (`targetAssetText`), discount (`preferentialCents`), and fee (`handlingFeeCents` /
 *   `outIncludeHandlingFee`).
 */
internal class WeChatFlowSession {
    @Volatile
    var active: Boolean = false

    @Volatile
    var flow: Int = 0

    @Volatile
    var cachedPaymentMethod: String? = null

    @Volatile
    var isLqt: Boolean = false

    fun reset() {
        active = false
        flow = 0
        cachedPaymentMethod = null
        isLqt = false
    }
}

internal object WeChatFallbackParser {
    const val RULE_ID_PAY = "wechat_flow1_pay"
    const val RULE_ID_BILL = "wechat_flow_bill"
    const val RULE_ID_TRANSFER_SENT = "wechat_flow1_transfer_sent"
    const val RULE_ID_TRANSFER_RECEIVED = "wechat_flow1_transfer_received"
    const val RULE_ID_MERCHANT_RECEIPT = "wechat_flow12_merchant_receipt"
    const val RULE_ID_RED_PACKET_SEND = "wechat_red_packet_send"
    const val RULE_ID_RED_PACKET_RECEIVE = "wechat_red_packet_receive"

    private const val ACT_LQT_FINISH =
        "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchFinishUI"
    private const val ACT_LQT_PROGRESS =
        "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchFinishProgressNewUI"
    private const val ACT_LQT_SAVE_FETCH =
        "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchUI"
    private const val ACT_LAUNCHER = "com.tencent.mm.ui.LauncherUI"

    private val PAY_ACTIVITIES = setOf(
        "com.tencent.mm.plugin.remittance.ui.RemittanceBusiUI",
        "com.tencent.mm.plugin.remittance.ui.RemittanceUI",
        "com.tencent.mm.plugin.offline.ui.WalletOfflineCoinPurseUI",
        "com.tencent.mm.plugin.wallet_index.ui.WalletBrandUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyDetailUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyNewReceiveUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyNotHookReceiveUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyBeforeDetailUI",
        "com.tencent.mm.plugin.wallet_index.ui.OrderHandlerUI",
        "com.tencent.mm.plugin.remittance.ui.RemittanceDetailUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyBusiReceiveUI",
        "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyBusiDetailUI",
        "com.tencent.mm.plugin.aa.ui.PaylistAAUI",
        "com.tencent.mm.plugin.wallet.balance.ui.WalletBalanceResultUI",
    )

    private val VALID_AMOUNT_REGEX = Regex("^[-+]?\\d+(?:\\.\\d+)?$")
    private val FIRST_NUMBER_REGEX = Regex("\\d+(?:\\.\\d+)?")

    private data class ParsedModel(
        var amount: Double = 0.0,
        var hasAmount: Boolean = false,
        var detailType: Int = 0, // 0 expense, 1 income, 2 transfer
        var account: String? = null,
        var account2: String? = null,
        var shop: String? = null,
        var remark: String? = null,
        var timeMillis: Long = 0L,
        var timeRaw: String = "",
        var preferentialYuan: Double = 0.0,
        var handlingFeeYuan: Double = 0.0,
        var outIncludeHandlingFee: Boolean = false,
    )

    /**
     * Evaluates a single WeChat [snapshot] against [session].
     * Returns a [A11yRuleEngine.MatchResult] when a recordable screen is matched, or `null`
     * when the screen is ignored or only updates cached session state (e.g. payment confirm).
     */
    fun parse(
        snapshot: A11yNodeSnapshot,
        session: WeChatFlowSession = WeChatFlowSession(),
    ): A11yRuleEngine.MatchResult? {
        if (snapshot.packageName != AutoPackageBridge.WECHAT_PACKAGE) return null
        val list = snapshot.effectiveLeafTexts()
        if (list.isEmpty()) return null
        val act = snapshot.activityName

        // 1. Flow detection in exact precedence order
        when {
            act == ACT_LQT_FINISH -> {
                session.active = true
                session.isLqt = true
                session.flow = 1
            }

            act == ACT_LQT_PROGRESS -> {
                session.active = true
                session.isLqt = true
                session.flow = 3
            }

            isMerchantReceiptScene(list) -> {
                session.active = true
                session.isLqt = false
                session.flow = 12
            }

            session.flow != 12 && isNewBillDetailScene(list) -> {
                session.active = true
                session.isLqt = false
                session.flow = 11
            }

            isPayScene(act, list) -> {
                session.active = true
                session.isLqt = false
                session.flow = 1
            }

            isWithdrawArrivedScene(list) -> {
                session.active = true
                session.isLqt = false
                session.flow = 3
            }

            isLqtTransferInScene(act, list) -> {
                extractNextAfter(list, "转入方式")?.let { session.cachedPaymentMethod = it }
                return null
            }

            isExitScene(act, list) -> {
                session.reset()
                return null
            }
        }

        if (!session.active) return null

        // 2. Success gating & payment-method caching on flow 1
        var isSuccess = (list.w("支付成功") || list.w("充值成功")) &&
            list.D("订单支付成功通知") &&
            list.D("查看账单详情")

        if (session.flow == 1) {
            if (session.isLqt) {
                isSuccess = true
            } else {
                extractPaymentMethod(list)?.let { method ->
                    session.cachedPaymentMethod = method
                }
                if (list.s("发起的群收款") && !list.q("已收到") && !list.w("你需支付")) {
                    isSuccess = true
                }
            }
        }

        if (!isSuccess) {
            when (session.flow) {
                3, 11, 12 -> isSuccess = true
                1 -> if (list.q("已退还")) isSuccess = true
            }
        }

        // 3. Dispatch to primary or fallback parser
        val parsed: Pair<Pair<String, String>, ParsedModel>? = if (isSuccess) {
            when (session.flow) {
                1 -> parsePayPage(list, session.cachedPaymentMethod, session.isLqt)?.let {
                    (RULE_ID_PAY to "微信 · 支付/零钱通") to it
                }

                3, 11 -> parseBillPage(list, session.isLqt)?.let {
                    (RULE_ID_BILL to "微信 · 账单详情") to it
                }

                12 -> parseMerchantReceiptPage(list)?.let {
                    (RULE_ID_MERCHANT_RECEIPT to "微信 · 商家收款详情") to it
                }

                else -> null
            }
        } else {
            val receiptKind = when {
                list.q("你已收款") || list.w("已收款") || list.w("资金待入账") -> 1
                session.flow == 1 && (list.q("已收款") || list.q("提醒对方收款")) -> 3
                else -> 0
            }
            when {
                receiptKind == 1 -> parseTransferReceivedPage(list)?.let {
                    (RULE_ID_TRANSFER_RECEIVED to "微信 · 转账收款") to it
                }

                receiptKind == 3 -> parseTransferSentPage(list)?.let {
                    (RULE_ID_TRANSFER_SENT to "微信 · 转账发出") to it
                }

                list.q("的红包") -> {
                    if (session.flow == 1 && list.q("已存入零钱")) {
                        parseRedPacketIncome(list)?.let {
                            (RULE_ID_RED_PACKET_RECEIVE to "微信 · 领取红包") to it
                        }
                    } else {
                        parseRedPacketSendOrList(list)?.let {
                            (RULE_ID_RED_PACKET_SEND to "微信 · 发出红包") to it
                        } ?: parseRedPacketIncome(list)?.let {
                            (RULE_ID_RED_PACKET_RECEIVE to "微信 · 领取红包") to it
                        }
                    }
                }

                else -> null
            }
        }

        if (parsed == null) return null

        val (ruleMeta, model) = parsed
        session.reset()
        return model.toMatchResult(
            pkg = snapshot.packageName,
            ruleId = ruleMeta.first,
            ruleName = ruleMeta.second,
        )
    }

    // ==================== Scene Detectors (§2.2) ====================

    private fun isWithdrawArrivedScene(list: List<String>): Boolean =
        list.w("零钱提现") && list.w("到账成功")

    private fun isMerchantReceiptScene(list: List<String>): Boolean =
        list.w("收款详情") && !list.q("群收款")

    private fun isLqtTransferInScene(act: String, list: List<String>): Boolean =
        act == ACT_LQT_SAVE_FETCH && list.w("转入方式")

    private fun isNewBillDetailScene(list: List<String>): Boolean {
        if (list.size < 4) return false
        if (list.w("支付金额") || list.w("退款金额")) return false
        if (list.w("账单") && list.w("常见问题")) return false
        if (list.w("零钱通明细")) return false

        val hasOrderNo = list.q("单号")
        if (!hasOrderNo) return false

        // W1: standard bill
        if ((list.q("状态") || list.w("本服务由财付通提供")) &&
            (list.q("本服务由财付通提供") || list.w("提现单号") || list.w("账单服务") || list.w("商户单号"))
        ) {
            return true
        }
        // W2: LQT detail
        if (list.w("交易单号") && list.w("零钱通余额")) return true
        // W3: wallet balance detail
        if (list.q("时间") && (list.w("余额") || list.w("零钱余额") || list.w("退款单号"))) return true
        // W4: QR receipt
        if (list.w("当前状态") && (list.w("已收钱") || list.w("已存入经营账户"))) return true
        // W5: credit card repayment
        if (list.q("还款成功") && list.q("还款金额")) return true
        // W6: scrolled-top bill/merchant-transfer detail before footer "本服务由财付通提供" is visible
        if ((list.w("交易单号") || list.w("商户单号") || list.w("转账单号") || list.w("付款单号") || list.w("商家单号")) &&
            (list.q("时间") || list.q("状态"))
        ) {
            return true
        }
        return false
    }

    private fun isPayScene(act: String, list: List<String>): Boolean {
        // 1. Exact Activity allowlist (14 activities)
        if (act in PAY_ACTIVITIES) return true

        // 2. Payment-method label + password/fingerprint/change cue (caches method silently!)
        val hasPaymentMethodLabel =
            list.w("支付方式") || list.w("付款方式") || list.w("支付工具") || list.w("资金渠道") ||
                list.t("付款方式，") || list.t("支付方式，") || list.t("支付工具，") || list.t("资金渠道，") ||
                list.t("支付方式,") || list.t("付款方式,")
        val hasConfirmCue =
            list.w("使用密码") || list.w("使用指纹") || list.w("更改") || list.w("请输入支付密码") ||
                list.any { it.contains("付款方式,已选择") || it.contains("付款方式，已选择") }
        if (hasPaymentMethodLabel && hasConfirmCue) return true

        // 3. Red packet detail / receive page
        if (list.s("的红包") && (
                (list.w("返回") && (
                    list.w("未领取的红包，将于24小时后发起退款") ||
                        (list.q("个红包共") && list.s("元")) ||
                        list.t("已存入零钱")
                    )) ||
                    list.q("已存入零钱")
                )
        ) {
            return true
        }

        // 4. Receive/pay code page
        if ((list.w("收付款") || list.w("付款码")) && (list.w("向商家付款") || list.w("二维码收款"))) {
            return true
        }

        // 5. Pay success result page (excluding bill/notification cards)
        if (list.w("支付成功") &&
            (list.w("完成") || list.w("返回商家")) &&
            !list.q("状态") &&
            !list.q("单号") &&
            list.D("浮窗") &&
            list.D("查看账单详情") &&
            list.D("订单支付成功通知")
        ) {
            return true
        }

        // 6. Group pay initiated page
        if (list.size > 3 && list[0].endsWith("发起的群收款") && (list.q("¥") || list.q("￥"))) {
            return true
        }

        // 7. Transfer received / sent detail when Activity wasn't captured
        if (list.q("你已收款") ||
            (list.w("已收款") && list.q("已存入零钱")) ||
            (list.q("提醒对方收款") && list.q("转账时间"))
        ) {
            return true
        }

        return false
    }

    private fun isExitScene(act: String, list: List<String>): Boolean {
        if (list.q("浮窗") && list.q("搜索")) return true
        if (act == ACT_LAUNCHER && !hasFlow1CompletionCue(list)) return true
        return false
    }

    private fun hasFlow1CompletionCue(list: List<String>): Boolean =
        list.w("支付成功") ||
            list.w("充值成功") ||
            list.q("你已收款") ||
            list.w("已收款") ||
            list.w("资金待入账") ||
            list.q("提醒对方收款") ||
            list.q("的红包") ||
            list.q("已存入零钱") ||
            list.q("已退还")

    // ==================== Payment Method Extractor E(L) (§3) ====================

    internal fun extractPaymentMethod(list: List<String>): String? {
        // E1: combined string with Chinese comma (or ASCII comma with "已选择")
        val e1Prefixes = listOf("付款方式，", "支付方式，", "支付工具，", "资金渠道，")
        for (prefix in e1Prefixes) {
            val idx = list.firstContaining(prefix)
            if (idx >= 0) {
                val parts = list[idx].split('，')
                if (parts.size > 1) {
                    val extracted = parts[1].replace("已选择", "").trim()
                    if (extracted.isNotEmpty()) return extracted
                }
            }
        }
        val asciiSelectedIdx = list.indexOfFirst {
            (it.contains("付款方式,") || it.contains("支付方式,") || it.contains("支付工具,") || it.contains("资金渠道,")) &&
                it.contains("已选择")
        }
        if (asciiSelectedIdx >= 0) {
            val parts = list[asciiSelectedIdx].split(',', '，')
            for (part in parts) {
                val trimmed = part.trim()
                if (trimmed.startsWith("已选择")) {
                    val extracted = trimmed.removePrefix("已选择").trim()
                    if (extracted.isNotEmpty()) return extracted
                }
            }
        }

        // E2..E10
        var result: String? = null
        val payMethodIdx = list.indexOf("支付方式")
        if (payMethodIdx >= 0 && payMethodIdx + 1 < list.size) {
            result = list[payMethodIdx + 1].replace(" ", "")
        } else {
            val prefPayIdx = list.indexOf("优先使用此支付方式付款")
            if (prefPayIdx > 0) {
                result = list[prefPayIdx - 1].replace(" ", "")
            } else {
                val prefPay2Idx = list.indexOf("优先使用此付款方式")
                if (prefPay2Idx > 0) {
                    result = list[prefPay2Idx - 1].replace(" ", "")
                } else {
                    val commaPayIdx = list.firstContaining("支付方式,")
                    if (commaPayIdx >= 0) {
                        result = list[commaPayIdx]
                            .replace("支付方式,", "")
                            .replace(",按钮", "")
                            .replace(" ", "")
                    } else {
                        val commaPay2Idx = list.firstContaining("付款方式,")
                        if (commaPay2Idx >= 0) {
                            result = list[commaPay2Idx]
                                .replace("付款方式,", "")
                                .replace(",按钮", "")
                                .replace(" ", "")
                        } else {
                            val fkIdx = list.indexOf("付款方式")
                            val zjIdx = list.indexOf("资金渠道")
                            val zfIdx = list.indexOf("支付工具")
                            result = when {
                                fkIdx >= 0 && fkIdx + 1 < list.size -> list[fkIdx + 1].replace(" ", "")
                                zjIdx >= 0 && zjIdx + 1 < list.size -> list[zjIdx + 1].replace(" ", "")
                                zfIdx >= 0 && zfIdx + 1 < list.size -> list[zfIdx + 1].replace(" ", "")
                                else -> null
                            }
                        }
                    }
                }
            }
        }

        // E11: if result is "更改", take the item after "更改"
        if (result == "更改") {
            val changeIdx = list.indexOf("更改")
            if (changeIdx >= 0 && changeIdx + 1 < list.size) {
                result = list[changeIdx + 1].replace(" ", "")
            }
        }
        return result?.takeIf { it.isNotBlank() && it != "更改" }
    }

    // ==================== D(L, 1): Pay / LQT / Group-Pay Page (§4) ====================

    private fun parsePayPage(
        list: List<String>,
        cachedMethod: String?,
        isLqt: Boolean,
    ): ParsedModel? {
        if (list.isEmpty()) return null
        if (list[0] == "二维码收款") return null
        if (list.w("你已退还") || list.w("已被退还") || list.w("已退还")) return null

        val isGroupPay = list.s("发起的群收款")
        if (isGroupPay && list.w("你无需支付")) return null

        val model = ParsedModel(detailType = 0)
        var pendingOrigPrice = 0.0

        for (i in list.indices) {
            val s = list[i]
            val cleaned = cleanCurrency(s)

            // Branch A: amount line
            if (!model.hasAmount && cleaned.contains(".") && isValidAmount(cleaned)) {
                val prev2IsPay = i >= 2 && list[i - 2] == "支付"
                val prev1IsOrig = i >= 1 && list[i - 1] == "原价"
                if (!prev2IsPay && !prev1IsOrig) {
                    model.setAmount(cleaned)
                    if (isLqt) {
                        model.detailType = 2
                        if (list.w("已转入")) {
                            model.account = cachedMethod
                            model.account2 = "零钱通"
                            model.remark = "转入零钱通"
                        } else {
                            model.account = "零钱通"
                            model.account2 = ""
                            model.remark = "零钱通转出"
                        }
                        break
                    }
                    continue
                }
            }

            // Branch B: 收款方
            if (s == "收款方" && i < list.lastIndex) {
                model.remark = list[i + 1]
                continue
            }

            // Branch C: 支付成功
            if (s == "支付成功" && i < list.lastIndex) {
                val next = list[i + 1]
                if (!next.contains("¥") && !next.contains("￥")) {
                    when {
                        next == "信用卡还款" -> {
                            model.shop = next
                            model.detailType = 2
                        }

                        next.startsWith("待") && next.endsWith("确认收款") -> {
                            model.remark = "微信转账给" + next.replace("待", "").replace("确认收款", "")
                        }

                        else -> {
                            model.remark = next
                        }
                    }
                    if (model.hasAmount && i + 2 < list.size) {
                        val cand = cleanCurrency(list[i + 2])
                        if (cand.contains(".") && isValidAmount(cand)) {
                            model.setAmount(cand)
                        }
                    }
                }
                continue
            }

            // Branch D1: 群收款已收齐
            if (isGroupPay && s.contains("已收齐") && i < list.lastIndex) {
                val cand = list[i + 1].replace("收到¥", "").replace("收到￥", "").replace(",", "").trim()
                model.detailType = 1
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    model.remark = "微信群收款"
                    model.account = "微信钱包"
                }
                break
            }

            // Branch D2: 群收款已支付
            if (isGroupPay && s.contains("已支付")) {
                val cand = cleaned.replace("已支付", "").trim()
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    model.remark = list[0]
                }
                continue
            }

            // Branch D3: 充值成功
            if (s == "充值成功") {
                model.detailType = 2
                model.account2 = "微信钱包"
                model.remark = "微信零钱充值"
                continue
            }

            // Branch D4: 原价 (discount on expense, handling fee on transfer)
            if (s.startsWith("原价")) {
                val rawOrig = if (s == "原价" && i < list.lastIndex) {
                    extractFirstNumber(list[i + 1])
                } else {
                    val afterYen = when {
                        s.contains("￥") -> s.substringAfter("￥")
                        s.contains("¥") -> s.substringAfter("¥")
                        else -> ""
                    }
                    extractFirstNumber(afterYen)
                }
                if (rawOrig != null && isValidAmount(rawOrig)) {
                    val orig = parseAmountDouble(rawOrig)
                    if (model.hasAmount) {
                        applyOriginalPrice(model, orig)
                    } else {
                        pendingOrigPrice = orig
                    }
                }
                continue
            }

            // Branch D5: 退款时间
            if (s == "退款时间" && i < list.lastIndex) {
                model.detailType = 1
                model.timeRaw = list[i + 1]
                model.timeMillis = parseDateTime(list[i + 1], "yyyy年MM月dd日 HH:mm:ss")
                model.remark = "微信转账退回"
                continue
            }

            // Branch D6: 已退款到...
            if (s.startsWith("已退款到")) {
                val acc = s.replace("已退款到", "").replace(" 详情", "").trim()
                model.account = if (acc == "零钱") "微信钱包" else acc
                continue
            }
        }

        if (model.hasAmount && pendingOrigPrice > 0.0 && model.preferentialYuan == 0.0 && model.handlingFeeYuan == 0.0) {
            applyOriginalPrice(model, pendingOrigPrice)
        }

        // Branch E: epilogue
        if (!cachedMethod.isNullOrBlank()) {
            val normalized = if (cachedMethod == "零钱") "微信钱包" else cachedMethod
            if (!(isLqt && model.account == "零钱通" && !list.w("已转入"))) {
                model.account = normalized
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark
        }
        return model
    }

    // ==================== D(L, 0) -> F(L): Bill / Balance / LQT Detail (§5) ====================

    private fun parseBillPage(list: List<String>, isLqt: Boolean): ParsedModel? {
        if (list.isEmpty()) return null
        val model = ParsedModel(detailType = 0)
        val hasLqtBalance = list.q("零钱通余额")

        for (i in list.indices) {
            val s = list[i]
            val hasNext = i < list.lastIndex

            // Group A: inline amount with ',' or '¥'/'￥'
            if ((s.contains(",") || s.contains("¥") || s.contains("￥")) && (
                    s.contains("支出") || s.contains("收入") || s.contains("转入") || s.contains("转出") ||
                        s.contains("还款") || s.contains("购买理财通") || s.contains("零钱充值") ||
                        s.contains("零钱提现") || s == "提现金额"
                    )
            ) {
                val parts = if (hasLqtBalance && s.contains(" ")) s.split(" ") else s.split(",")
                val tail = parts.lastOrNull().orEmpty()
                val num = extractFirstNumber(tail)
                if (num != null && isValidAmount(num)) {
                    model.setAmount(num)
                    val head = parts.firstOrNull().orEmpty()
                    model.remark = head
                    model.shop = head
                    val isTransferLine = s.contains("转入") || s.contains("转出") || s.contains("还款") ||
                        s.contains("购买理财通") || s.contains("零钱充值") || s.contains("零钱提现") || s == "提现金额"
                    if (isTransferLine) {
                        model.detailType = 2
                        when {
                            s == "提现金额" -> {
                                model.account = "微信钱包"
                                model.outIncludeHandlingFee = true
                                model.remark = "微信零钱提现"
                            }

                            s.contains("购买理财通") -> {
                                model.account2 = "理财通"
                            }

                            head.contains("-") -> {
                                parseHyphenTransferHead(head, model)
                            }
                        }
                    } else if (tail.contains("收入")) {
                        model.detailType = 1
                    }
                }
            }

            // Group B: label line + next-line amount (only when !hasAmount)
            if (!model.hasAmount && hasNext && (
                    s.contains("转入") || s.contains("转出") || s.contains("还款") ||
                        s.contains("充值-来自") || s.contains("提现-到") || s == "提现金额" ||
                        s.contains("购买理财通") || s.contains("QQ钱包转到零钱")
                    )
            ) {
                val cand = list[i + 1].replace("¥", "").replace("￥", "").replace("+", "").replace("-", "").replace(",", "").trim()
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    model.detailType = 2
                    when {
                        s == "还款金额" -> {
                            model.shop = "信用卡还款"
                            model.outIncludeHandlingFee = true
                        }

                        s == "提现金额" -> {
                            model.account = "微信钱包"
                            model.outIncludeHandlingFee = true
                            model.remark = "提现"
                        }

                        s.contains("QQ钱包转到零钱") -> {
                            model.account = "QQ钱包"
                            model.account2 = "微信钱包"
                            model.shop = "账户互转"
                        }

                        else -> {
                            model.remark = s
                            if (s.contains("-")) {
                                parseHyphenTransferLabel(s, model)
                            }
                        }
                    }
                }
            }

            // Group C: standalone amount line (only when !hasAmount)
            if (!model.hasAmount &&
                (s.startsWith("金额") || s.startsWith("-") || s.startsWith("+")) &&
                s.contains(".")
            ) {
                val cand = s.replace("+", "").replace("-", "").replace(" ", "").replace("金额", "").replace("¥", "").replace("￥", "").replace(",", "")
                if (isValidAmount(cand)) {
                    model.setAmount(cand)
                    val neighbor = if (i == 0 || (i >= 1 && list[i - 1] == "交易详情" && hasNext)) {
                        list.getOrNull(i + 1)
                    } else {
                        list.getOrNull(i - 1)
                    }
                    if (!neighbor.isNullOrBlank()) {
                        model.remark = neighbor
                        model.shop = neighbor
                    }
                    if (s.contains("+")) {
                        model.detailType = 1
                    }
                }
            }

            // Group D: generic label scan (G1..G16, mutually exclusive)
            when {
                // G1: QR receipt amount
                !model.hasAmount && (s.startsWith("￥") || s.startsWith("¥")) && list.w("已收钱") -> {
                    val cand = s.replace("￥", "").replace("¥", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                        model.detailType = 1
                        model.shop = "二维码收款"
                        if (i > 0) {
                            model.remark = "二维码收款-来自" + list[i - 1]
                        }
                    }
                }

                // G2: time label
                ((model.timeMillis <= 0L && s.endsWith("时间")) || (model.detailType == 1 && s == "收款时间")) && hasNext -> {
                    val v = list[i + 1]
                    val parsed = if (v.contains("年")) {
                        parseDateTime(v, "yyyy年MM月dd日 HH:mm:ss", "yyyy年M月d日 HH:mm:ss")
                    } else {
                        parseDateTime(v, "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss")
                    }
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = v
                    }
                }

                // G3: account label
                model.account.isNullOrBlank() &&
                    (s == "支付方式" || s == "付款方式" || s == "收款帐号" || s == "收款方式" || s == "退款方式") &&
                    hasNext -> {
                    model.account = list[i + 1]
                    if (s == "收款帐号") {
                        model.detailType = 1
                    }
                }

                // G4: remark prepend
                (s == "商品" || s == "商品名称" || s == "转账说明" || s == "付款备注" || s == "付款方留言") && hasNext -> {
                    val v = list[i + 1]
                    model.remark = if (!model.remark.isNullOrBlank()) "$v-${model.remark}" else v
                }

                // G5: withdraw bank / target bank card
                (s == "提现银行" || s == "到账银行卡") && hasNext -> {
                    model.account2 = list[i + 1]
                    if (model.account == null && isLqt) {
                        model.account = "零钱通"
                        model.remark = "零钱通转出"
                    }
                }

                // G6: service fee / handling fee
                (s == "服务费" || s == "手续费") && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (v != null && isValidAmount(v)) {
                        model.handlingFeeYuan = parseAmountDouble(v)
                    }
                }

                // G7: inline "交易时间 ..."
                model.timeMillis <= 0L && s.startsWith("交易时间 ") -> {
                    val v = s.removePrefix("交易时间 ").trim()
                    val parsed = if (v.contains("年")) {
                        parseDateTime(v, "yyyy年MM月dd日 HH点mm分ss秒", "yyyy年MM月dd日 HH:mm:ss")
                    } else {
                        parseDateTime(v, "yyyy-MM-dd HH:mm:ss")
                    }
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = v
                    }
                }

                // G8: 转出资金 time
                model.timeMillis <= 0L && s == "转出资金" && hasNext -> {
                    val v = list[i + 1]
                    val parsed = parseDateTime(v, "yyyy年MM月dd日 HH点mm分ss秒", "yyyy年MM月dd日 HH:mm:ss")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = v
                    }
                }

                // G9: 零钱通余额
                model.account.isNullOrBlank() && s.startsWith("零钱通余额") -> {
                    model.account = "零钱通"
                }

                // G10: 还款到
                s == "还款到" && hasNext -> {
                    model.account2 = list[i + 1]
                    if (model.account == null) model.account = ""
                }

                // G11: transfer 付款成功 time
                model.detailType == 2 && model.timeMillis <= 0L && s == "付款成功" && hasNext -> {
                    val v = list[i + 1]
                    val full = if (v.startsWith("2")) v else "${Calendar.getInstance().get(Calendar.YEAR)}-$v"
                    val parsed = parseDateTime(full, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
                    if (parsed > 0L) {
                        model.timeMillis = parsed
                        model.timeRaw = v
                    }
                }

                // G12: 商户简称 / 支付场景
                (s == "商户简称" || s == "支付场景") && hasNext -> {
                    val v = list[i + 1]
                    model.shop = v
                    model.remark = if (!model.remark.isNullOrBlank()) "$v-${model.remark}" else v
                }

                // G13: handlingFee > 0 && 零钱余额 > 0 -> outIncludeHandlingFee = true
                model.handlingFeeYuan > 0.0 && s == "零钱余额" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (v != null && isValidAmount(v) && parseAmountDouble(v) > 0.0) {
                        model.outIncludeHandlingFee = true
                    }
                }

                // G14: income 当前状态 -> 已存入XXX
                model.detailType == 1 && s == "当前状态" && hasNext -> {
                    val v = list[i + 1]
                    if (v.startsWith("已存入")) {
                        val rest = v.removePrefix("已存入").trim()
                        if (rest.isNotEmpty()) {
                            model.account = rest
                        }
                    }
                }

                // G15: 原价
                model.hasAmount && s == "原价" && hasNext -> {
                    val v = extractFirstNumber(list[i + 1])
                    if (v != null && isValidAmount(v)) {
                        applyOriginalPrice(model, parseAmountDouble(v))
                    }
                }

                // G16: 提现账户 / 收款账户 / 发起提现 / 提交预约
                else -> {
                    when {
                        s == "提现账户" && hasNext -> model.account = list[i + 1]
                        s == "收款账户" && hasNext -> model.account2 = list[i + 1]
                        model.timeMillis <= 0L && s.startsWith("发起提现") && s.contains("-") -> {
                            val raw = s.removePrefix("发起提现").trim()
                            val parsed = parseFlexibleMonthTime(raw)
                            if (parsed > 0L) {
                                model.timeMillis = parsed
                                model.timeRaw = raw
                            }
                        }

                        model.timeMillis <= 0L && s.startsWith("提交预约") && s.contains("-") -> {
                            val raw = s.removePrefix("提交预约").trim()
                            val parsed = parseFlexibleMonthTime(raw)
                            if (parsed > 0L) {
                                model.timeMillis = parsed
                                model.timeRaw = raw
                            }
                        }
                    }
                }
            }
        }

        // Epilogue (§5.5)
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.account == "零钱") model.account = "微信钱包"
        if (model.account2 == "零钱") model.account2 = "微信钱包"
        if (model.detailType == 1 && model.account.isNullOrBlank()) {
            model.account = "微信钱包"
        }
        if (model.shop.isNullOrBlank()) {
            model.shop = model.remark
        }
        val currentShop = model.shop
        if (!currentShop.isNullOrBlank() && model.detailType == 1) {
            when {
                currentShop.contains("经营收款-来自") -> model.shop = "经营收款"
                currentShop.contains("二维码收款-来自") -> model.shop = "二维码收款"
            }
        }
        return model
    }

    private fun parseHyphenTransferHead(head: String, model: ParsedModel) {
        val hy = head.indexOf('-')
        if (hy < 0) return
        try {
            when {
                head.startsWith("转入") -> {
                    model.account2 = head.substring(2, hy).trim()
                    if (hy + 3 <= head.length) {
                        model.account = head.substring(hy + 3).trim()
                    }
                }

                head.contains("转出") -> {
                    model.account = head.substring(0, head.indexOf("转出")).trim()
                    if (hy + 2 <= head.length) {
                        model.account2 = head.substring(hy + 2).trim()
                    }
                }

                head.contains("还款") -> {
                    val split = head.split("还款")
                    if (split.size >= 2 && split[1].length >= 1) {
                        model.account2 = split[1].substring(1).trim()
                    }
                }

                head.contains("零钱充值") -> model.account2 = "微信钱包"
                head.contains("零钱提现") -> model.account = "微信钱包"
            }
        } catch (_: IndexOutOfBoundsException) {
            // Ignore malformed hyphen transfer titles
        }
    }

    private fun parseHyphenTransferLabel(s: String, model: ParsedModel) {
        val hy = s.indexOf('-')
        if (hy < 0) return
        try {
            when {
                s.startsWith("转入") -> {
                    model.account2 = s.substring(2, hy).trim()
                    if (hy + 3 <= s.length) {
                        model.account = s.substring(hy + 3).trim()
                    }
                }

                s.contains("转出") -> {
                    model.account = s.substring(0, s.indexOf("转出")).trim()
                    if (hy + 2 <= s.length) {
                        model.account2 = s.substring(hy + 2).trim()
                    }
                }

                s.contains("还款") -> {
                    val split = s.split("还款")
                    if (split.size >= 2 && split[1].length >= 1) {
                        model.account2 = split[1].substring(1).trim()
                    }
                }

                s.contains("充值-来自") -> {
                    model.account2 = s.substring(0, s.indexOf("充值-来自")).trim()
                }

                s.contains("提现-到") -> {
                    model.account = s.substring(0, s.indexOf("提现-到")).trim()
                }

                s.contains("购买理财通-") -> {
                    model.account2 = s.replace("购买理财通-", "").trim()
                }
            }
        } catch (_: IndexOutOfBoundsException) {
            // Ignore malformed hyphen transfer labels
        }
    }

    // ==================== D(L, 2): Transfer Sent / Pending (§6) ====================

    private fun parseTransferSentPage(list: List<String>): ParsedModel? {
        if (list.isEmpty()) return null
        val model = ParsedModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            val cleaned = s.replace("￥", "").replace("¥", "").replace("元", "").replace(",", "").trim()
            if (!model.hasAmount && cleaned.contains(".") && isValidAmount(cleaned)) {
                model.setAmount(cleaned)
            } else if (s == "转账时间" && i < list.lastIndex) {
                model.timeRaw = list[i + 1]
                model.timeMillis = parseDateTime(list[i + 1], "yyyy年MM月dd日 HH:mm:ss", "yyyy年M月d日 HH:mm:ss")
            } else if (s == "转账说明" && i < list.lastIndex) {
                model.remark = "微信转账-${list[i + 1]}"
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.remark.isNullOrBlank()) model.remark = "微信转账"
        model.shop = "微信转账"
        return model
    }

    // ==================== D(L, 3): Transfer Received (§7) ====================

    private fun parseTransferReceivedPage(list: List<String>): ParsedModel? {
        if (list.isEmpty()) return null
        val model = ParsedModel(detailType = 1)
        for (i in list.indices) {
            val s = list[i]
            when {
                (s.startsWith("你已收款") || s == "已收款") && i < list.lastIndex -> {
                    when {
                        s.startsWith("你已收款，资金将存入") -> {
                            model.account = s.removePrefix("你已收款，资金将存入").trim()
                        }

                        s.startsWith("你已收款，资金已存入") -> {
                            model.account = s.removePrefix("你已收款，资金已存入").trim()
                        }
                    }
                    val cand = list[i + 1].replace("￥", "").replace("¥", "").replace("元", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                    }
                }

                s == "收款时间" && i < list.lastIndex -> {
                    model.timeRaw = list[i + 1]
                    model.timeMillis = parseDateTime(list[i + 1], "yyyy年MM月dd日 HH:mm:ss", "yyyy年M月d日 HH:mm:ss")
                }

                s == "转账说明" && i < list.lastIndex -> {
                    model.remark = "微信收款-${list[i + 1]}"
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.remark.isNullOrBlank()) model.remark = "微信收款"
        model.shop = "微信收款"
        if (model.account.isNullOrBlank() || model.account == "零钱") {
            model.account = "微信钱包"
        }
        model.detailType = 1
        return model
    }

    // ==================== D(L, 4): Merchant Receipt Detail (§8) ====================

    private fun parseMerchantReceiptPage(list: List<String>): ParsedModel? {
        if (list.isEmpty()) return null
        val model = ParsedModel(detailType = 1)
        for (i in list.indices) {
            val s = list[i]
            val hasNext = i < list.lastIndex
            when {
                s == "支付金额" && hasNext -> {
                    val cand = list[i + 1].replace("￥", "").replace("¥", "").replace("元", "").replace(",", "").trim()
                    if (isValidAmount(cand)) {
                        model.setAmount(cand)
                    }
                }

                s == "交易时间" && hasNext -> {
                    model.timeRaw = list[i + 1]
                    model.timeMillis = parseDateTime(list[i + 1], "yyyy-MM-dd HH:mm:ss", "yyyy年MM月dd日 HH:mm:ss")
                }

                s == "商品名称" && hasNext -> {
                    model.remark = "微信收款-${list[i + 1]}"
                }
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        if (model.remark.isNullOrBlank()) model.remark = "微信收款"
        model.shop = model.remark
        model.account = "微信商家账户"
        model.detailType = 1
        return model
    }

    // ==================== WeChat Red Packet h.u(L, 0) & h.v(L) (§9) ====================

    private fun parseRedPacketSendOrList(list: List<String>): ParsedModel? {
        val model = ParsedModel(detailType = 0)
        for (i in list.indices) {
            val s = list[i]
            when {
                // H2: 红包金额
                s.contains("红包金额") -> {
                    val idx = s.indexOf('元')
                    if (idx > 4) {
                        val cand = s.substring(0, idx).replace("红包金额", "").replace(",", "").trim()
                        if (isValidAmount(cand)) {
                            model.setAmount(cand)
                        }
                        model.remark = "微信红包"
                        break
                    }
                }

                // H3: 个红包共...元
                s.contains("个红包共") -> {
                    val idx = s.indexOf('元')
                    if (idx > 4) {
                        val start = s.indexOf("个红包共") + 4
                        if (start < idx) {
                            val cand = s.substring(start, idx).replace(",", "").trim()
                            if (isValidAmount(cand)) {
                                model.setAmount(cand)
                            }
                        }
                        model.remark = if (i < 1) {
                            "微信红包"
                        } else {
                            val prev = list[i - 1]
                            if (!prev.endsWith("的红包") && !prev.startsWith("恭喜发财") && !prev.startsWith("回复表情")) {
                                "微信红包-$prev"
                            } else {
                                "微信红包"
                            }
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

    private fun parseRedPacketIncome(list: List<String>): ParsedModel? {
        if (list.size <= 4) return null
        if (!(list.q("已存入") || list.w("回复表情到聊天") || list.w("用此表情回复"))) return null

        val model = ParsedModel(detailType = 1)
        for (i in list.indices) {
            val s = list[i]
            val cleaned = s.replace("元", "").replace(",", "").trim()
            if (isValidAmount(cleaned)) {
                model.setAmount(cleaned)
                val hasYuanCue = s.contains("元") || (i < list.lastIndex && list[i + 1].contains("元"))
                if (hasYuanCue) {
                    var j = i - 1
                    while (j >= 0 && !list[j].endsWith("的红包")) {
                        j--
                    }
                    if (j >= 0) {
                        var remark = list[j]
                        if (remark == "发的红包" && j - 1 >= 0) {
                            remark = list[j - 1] + remark
                        }
                        val nextAfterSender = list.getOrNull(j + 1)
                        if (!nextAfterSender.isNullOrBlank() &&
                            nextAfterSender != s &&
                            !nextAfterSender.contains("恭喜发财")
                        ) {
                            remark = "$remark-$nextAfterSender"
                        }
                        model.remark = remark
                        break
                    }
                }
            } else if (cleaned.endsWith("被抢光")) {
                break
            }
        }
        if (!model.hasAmount || model.amount <= 0.0) return null
        model.account = "微信钱包"
        model.detailType = 1
        model.shop = "红包"
        if (model.remark.isNullOrBlank()) {
            model.remark = list.firstOrNull { it.endsWith("的红包") } ?: "微信红包"
        }
        return model
    }

    // ==================== Shared Helpers ====================

    private fun ParsedModel.setAmount(raw: String) {
        val v = parseAmountDouble(raw)
        if (v > 0.0) {
            amount = v
            hasAmount = true
        }
    }

    private fun applyOriginalPrice(model: ParsedModel, originalPrice: Double) {
        when (model.detailType) {
            2 -> {
                val fee = model.amount - originalPrice
                if (fee > 0.0) model.handlingFeeYuan = fee
            }

            0 -> {
                val pref = originalPrice - model.amount
                if (pref > 0.0) model.preferentialYuan = pref
            }
        }
    }

    private fun ParsedModel.toMatchResult(
        pkg: String,
        ruleId: String,
        ruleName: String,
    ): A11yRuleEngine.MatchResult {
        val txType = when (detailType) {
            1 -> A11yRule.TX_TYPE_INCOME
            2 -> A11yRule.TX_TYPE_TRANSFER
            else -> A11yRule.TX_TYPE_EXPENSE
        }
        val finalRemark = remark?.trim().orEmpty().ifBlank { shop?.trim().orEmpty() }.ifBlank { "微信支付" }
        val finalShop = shop?.trim().orEmpty()
        val prefCents = if (detailType == 0) (preferentialYuan * 100.0).roundToLong().coerceAtLeast(0L) else 0L
        val feeCents = if (detailType == 2) (handlingFeeYuan * 100.0).roundToLong().coerceAtLeast(0L) else 0L
        return A11yRuleEngine.MatchResult(
            rule = A11yRule(
                id = ruleId,
                name = ruleName,
                packageName = pkg,
                cooldownSeconds = 4,
            ),
            amount = amount,
            txType = txType,
            remark = finalRemark,
            assetText = account?.trim().orEmpty(),
            targetAssetText = account2?.trim().orEmpty(),
            timeMillis = if (timeMillis > 0L) timeMillis else System.currentTimeMillis(),
            timeRaw = timeRaw,
            fixedCategory = "",
            shopName = finalShop,
            preferentialCents = prefCents,
            handlingFeeCents = feeCents,
            outIncludeHandlingFee = outIncludeHandlingFee,
        )
    }

    private fun extractNextAfter(list: List<String>, label: String): String? {
        val idx = list.indexOf(label)
        return if (idx >= 0 && idx + 1 < list.size) list[idx + 1].trim().takeIf(String::isNotEmpty) else null
    }

    private fun cleanCurrency(s: String): String =
        s.replace("￥", "").replace("¥", "").replace(",", "").trim()

    private fun extractFirstNumber(raw: String): String? =
        FIRST_NUMBER_REGEX.find(raw.replace(",", ""))?.value

    private fun isValidAmount(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        if (!VALID_AMOUNT_REGEX.matches(trimmed)) return false
        val value = trimmed.toDoubleOrNull() ?: return false
        val absVal = abs(value)
        return absVal > 0.0 && absVal <= 9_999_999.0
    }

    private fun parseAmountDouble(raw: String): Double =
        abs(raw.replace(",", "").trim().toDoubleOrNull() ?: 0.0)

    private fun parseDateTime(raw: String, vararg patterns: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        for (p in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(p, Locale.CHINA).apply { isLenient = false }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    private fun parseFlexibleMonthTime(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        val direct = parseDateTime(
            trimmed,
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
        )
        if (direct > 0L) return direct
        val withYear = "${Calendar.getInstance().get(Calendar.YEAR)}-$trimmed"
        return parseDateTime(withYear, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd")
    }

    private fun List<String>.w(target: String): Boolean = any { it == target }
    private fun List<String>.q(target: String): Boolean = any { it.contains(target) }
    private fun List<String>.t(target: String): Boolean = any { it.startsWith(target) }
    private fun List<String>.s(target: String): Boolean = any { it.endsWith(target) }
    private fun List<String>.D(target: String): Boolean = none { it == target }
    private fun List<String>.firstContaining(target: String): Int = indexOfFirst { it.contains(target) }
}
