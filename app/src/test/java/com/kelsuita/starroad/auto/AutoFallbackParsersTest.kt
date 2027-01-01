package com.kelsuita.starroad.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFallbackParsersTest {
    private fun snapshot(
        pkg: String,
        vararg texts: String,
        activity: String = "",
    ): A11yNodeSnapshot {
        val nodes = texts.mapIndexed { idx, t ->
            CapturedNode(index = idx, depth = 1, viewId = "", text = t, desc = "", className = "TextView")
        }
        return A11yNodeSnapshot(
            timestamp = 1_700_000_000_000L,
            packageName = pkg,
            appName = pkg,
            activityName = activity,
            nodes = nodes,
            leafTexts = texts.toList(),
        )
    }

    @Test
    fun alipayBillDetailExtractsYuanTextAndMerchant() {
        val snap = snapshot(
            "com.eg.android.AlipayGphone",
            "账单详情",
            "星巴克咖啡",
            "支出32.50元",
            "付款方式",
            "招商银行信用卡(1234)",
            "商品说明",
            "拿铁大杯",
            "创建时间",
            "2026-12-22 12:03:53",
        )
        val res = AlipayFallbackParser.parse(snap)
        assertNotNull(res)
        assertEquals(32.50, res!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, res.txType)
        assertEquals("拿铁大杯-星巴克咖啡", res.remark)
        assertEquals("星巴克咖啡", res.shopName)
        assertEquals("招商银行信用卡(1234)", res.assetText)
    }

    @Test
    fun pinduoduoOrderAndMeituanPaySuccessParse() {
        val pdd = snapshot(
            "com.xunmeng.pinduoduo",
            "订单详情",
            "冬季加绒卫衣男款",
            "实付",
            "¥59.90",
            "订单编号",
            "261222-123456",
            "支付方式",
            "微信支付",
        )
        val pddRes = OtherAppsFallbackParser.parse(pdd)
        assertNotNull(pddRes)
        assertEquals(59.90, pddRes!!.amount, 0.001)
        assertEquals("微信支付", pddRes.assetText)

        val mt = snapshot(
            "com.sankuai.meituan",
            "支付成功",
            "¥24.50",
            "美团外卖订单",
            "付款方式",
            "美团月付",
        )
        val mtRes = OtherAppsFallbackParser.parse(mt)
        assertNotNull(mtRes)
        assertEquals(24.50, mtRes!!.amount, 0.001)
        assertEquals("美团月付", mtRes.assetText)
    }

    @Test
    fun weChatConfirmSilentlyCachesPaymentMethodAndPaySuccessPopsWithDiscount() {
        val session = WeChatFlowSession()

        // Frame 1: payment confirmation sheet -> must NOT pop, must cache payment method
        val confirmSnap = snapshot(
            "com.tencent.mm",
            "中国移动",
            "￥48.00",
            "付款方式,已选择招商银行信用卡(1234),更改",
            "使用指纹",
        )
        assertNull(WeChatFallbackParser.parse(confirmSnap, session))
        assertTrue(session.active)
        assertEquals(1, session.flow)
        assertEquals("招商银行信用卡(1234)", session.cachedPaymentMethod)

        // Frame 2: pay success (even without "完成" because flow-1 session is active) + 原价 discount
        val successSnap = snapshot(
            "com.tencent.mm",
            "支付成功",
            "中国移动",
            "原价￥50.00",
            "优惠￥2.00",
            "￥48.00",
        )
        val res = WeChatFallbackParser.parse(successSnap, session)
        assertNotNull(res)
        assertEquals(48.00, res!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, res.txType)
        assertEquals("中国移动", res.remark)
        assertEquals("中国移动", res.shopName)
        assertEquals("招商银行信用卡(1234)", res.assetText)
        assertEquals(200L, res.preferentialCents)
        assertFalse(session.active)
        assertNull(session.cachedPaymentMethod)
    }

    @Test
    fun weChatConfirmCanceledReturnsToLauncherResetsSession() {
        val session = WeChatFlowSession()
        val confirmSnap = snapshot(
            "com.tencent.mm",
            "星巴克门店",
            "￥36.00",
            "付款方式，已选择零钱，更改",
            "使用密码",
        )
        assertNull(WeChatFallbackParser.parse(confirmSnap, session))
        assertEquals("零钱", session.cachedPaymentMethod)

        val launcherSnap = snapshot(
            "com.tencent.mm",
            "微信",
            "通讯录",
            "发现",
            "我",
            activity = "com.tencent.mm.ui.LauncherUI",
        )
        assertNull(WeChatFallbackParser.parse(launcherSnap, session))
        assertFalse(session.active)
        assertNull(session.cachedPaymentMethod)
    }

    @Test
    fun weChatServiceNotificationCardDoesNotFalseTriggerPaySuccess() {
        val notifList = snapshot(
            "com.tencent.mm",
            "微信支付",
            "订单支付成功通知",
            "支付成功",
            "瑞幸咖啡",
            "￥19.90",
            "查看账单详情",
            "完成",
        )
        assertNull(WeChatFallbackParser.parse(notifList))
    }

    @Test
    fun weChatPayMethodExtractionCoversAllPriorities() {
        assertEquals(
            "零钱",
            WeChatFallbackParser.extractPaymentMethod(listOf("付款方式，已选择零钱，更改")),
        )
        assertEquals(
            "招商银行储蓄卡(5678)",
            WeChatFallbackParser.extractPaymentMethod(listOf("付款方式", "更改", "招商银行储蓄卡(5678)")),
        )
        assertEquals(
            "工商银行信用卡",
            WeChatFallbackParser.extractPaymentMethod(listOf("工商银行信用卡", "优先使用此支付方式付款")),
        )
        assertEquals(
            "零钱通",
            WeChatFallbackParser.extractPaymentMethod(listOf("资金渠道", "零钱通")),
        )
    }

    @Test
    fun weChatLqtTransferInAndProgressBillParseCorrectly() {
        val session = WeChatFlowSession()
        // WalletLqtSaveFetchUI caches 转入方式 without popping
        val lqtSelect = snapshot(
            "com.tencent.mm",
            "转入零钱通",
            "转入方式",
            "建设银行(4321)",
            activity = "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchUI",
        )
        assertNull(WeChatFallbackParser.parse(lqtSelect, session))
        assertEquals("建设银行(4321)", session.cachedPaymentMethod)

        // WalletLqtSaveFetchFinishUI completes flow 1 as transfer to 零钱通
        val lqtFinish = snapshot(
            "com.tencent.mm",
            "已转入",
            "￥500.00",
            "完成",
            activity = "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchFinishUI",
        )
        val res = WeChatFallbackParser.parse(lqtFinish, session)
        assertNotNull(res)
        assertEquals(500.00, res!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, res.txType)
        assertEquals("建设银行(4321)", res.assetText)
        assertEquals("零钱通", res.targetAssetText)
        assertEquals("转入零钱通", res.remark)

        // WalletLqtSaveFetchFinishProgressNewUI -> flow 3 with isLqt = true
        val lqtProgress = snapshot(
            "com.tencent.mm",
            "零钱通转出",
            "金额200.00",
            "到账银行卡",
            "招商银行(1234)",
            activity = "com.tencent.mm.plugin.wallet.balance.ui.lqt.WalletLqtSaveFetchFinishProgressNewUI",
        )
        val outRes = WeChatFallbackParser.parse(lqtProgress)
        assertNotNull(outRes)
        assertEquals(200.00, outRes!!.amount, 0.001)
        assertEquals("零钱通", outRes.assetText)
        assertEquals("招商银行(1234)", outRes.targetAssetText)
        assertEquals("零钱通转出", outRes.remark)
    }

    @Test
    fun weChatBillDetailsCoverWithdrawQrInlineStandardAndMerchantTransfer() {
        // Handbook Example 1: 零钱提现 + 服务费 + 到账银行卡
        val withdraw = snapshot(
            "com.tencent.mm",
            "零钱提现",
            "到账成功",
            "提现金额",
            "¥100.00",
            "服务费",
            "¥0.10",
            "到账银行卡",
            "招商银行(1234)",
        )
        val wRes = WeChatFallbackParser.parse(withdraw)
        assertNotNull(wRes)
        assertEquals(100.00, wRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, wRes.txType)
        assertEquals("微信钱包", wRes.assetText)
        assertEquals("招商银行(1234)", wRes.targetAssetText)
        assertEquals(10L, wRes.handlingFeeCents)
        assertTrue(wRes.outIncludeHandlingFee)

        // Handbook Example 2: 二维码收款 (G14 已存入经营账户 -> assetText)
        val qrReceipt = snapshot(
            "com.tencent.mm",
            "张三",
            "￥88.80",
            "收款时间",
            "2026年12月31日 12:00:00",
            "当前状态",
            "已存入经营账户",
            "已收钱",
            "交易单号",
            "420000999",
        )
        val qrRes = WeChatFallbackParser.parse(qrReceipt)
        assertNotNull(qrRes)
        assertEquals(88.80, qrRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, qrRes.txType)
        assertEquals("经营账户", qrRes.assetText)
        assertEquals("二维码收款", qrRes.shopName)
        assertEquals("二维码收款-来自张三", qrRes.remark)

        // Credit card repayment bill where 还款到 precedes 支付方式 must preserve 支付方式
        val repayBill = snapshot(
            "com.tencent.mm",
            "还款金额",
            "1500.00",
            "还款到",
            "招商银行信用卡",
            "支付方式",
            "零钱",
            "还款成功",
            "交易单号",
            "420000777",
        )
        val repayRes = WeChatFallbackParser.parse(repayBill)
        assertNotNull(repayRes)
        assertEquals(1500.00, repayRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, repayRes.txType)
        assertEquals("微信钱包", repayRes.assetText)
        assertEquals("招商银行信用卡", repayRes.targetAssetText)

        // Standard bill detail
        val standardBill = snapshot(
            "com.tencent.mm",
            "瑞幸咖啡",
            "-19.90",
            "当前状态",
            "支付成功",
            "商品",
            "生椰拿铁",
            "支付方式",
            "零钱通",
            "交易单号",
            "4200001234567890",
            "支付时间",
            "2026年12月22日 09:15:00",
        )
        val sRes = WeChatFallbackParser.parse(standardBill)
        assertNotNull(sRes)
        assertEquals(19.90, sRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, sRes.txType)
        assertEquals("生椰拿铁-瑞幸咖啡", sRes.remark)
        assertEquals("瑞幸咖啡", sRes.shopName)
        assertEquals("零钱通", sRes.assetText)

        // Merchant transfer bill
        val merchantTransfer = snapshot(
            "com.tencent.mm",
            "商家转账-来自QQ音乐",
            "+0.50",
            "收款方式",
            "零钱",
            "转账时间",
            "2026年12月22日 12:56:00",
            "付款单号",
            "10000123456",
            "付款备注",
            "QQ音乐金币提现",
        )
        val mtRes = WeChatFallbackParser.parse(merchantTransfer)
        assertNotNull(mtRes)
        assertEquals(0.50, mtRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, mtRes.txType)
        assertEquals("微信钱包", mtRes.assetText)
        assertTrue(mtRes.remark.contains("QQ音乐金币提现"))

        // Handbook Example 3: single-line balance detail with W3 trigger
        val inlineBalance = snapshot(
            "com.tencent.mm",
            "美团外卖-支出¥25.50",
            "零钱余额",
            "120.00",
            "交易单号",
            "420000888",
            "交易时间",
            "2026-12-31 12:30:00",
        )
        val inlineRes = WeChatFallbackParser.parse(inlineBalance)
        assertNotNull(inlineRes)
        assertEquals(25.50, inlineRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, inlineRes.txType)
        assertEquals("美团外卖-支出¥25.50", inlineRes.remark)
    }

    @Test
    fun weChatMerchantReceiptTransferAndRedPacketsParseCorrectly() {
        // Flow 12: merchant receipt detail D(L, 4)
        val merchantReceipt = snapshot(
            "com.tencent.mm",
            "收款详情",
            "支付金额",
            "￥128.00",
            "交易时间",
            "2026-12-31 15:20:00",
            "商品名称",
            "美式咖啡套餐",
        )
        val mrRes = WeChatFallbackParser.parse(merchantReceipt)
        assertNotNull(mrRes)
        assertEquals(128.00, mrRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, mrRes.txType)
        assertEquals("微信商家账户", mrRes.assetText)
        assertEquals("微信收款-美式咖啡套餐", mrRes.remark)

        // D(L, 3): transfer received
        val transferRecv = snapshot(
            "com.tencent.mm",
            "你已收款，资金已存入零钱",
            "￥88.00",
            "转账说明",
            "聚餐AA",
            "收款时间",
            "2026年12月22日 20:42:01",
        )
        val trRes = WeChatFallbackParser.parse(transferRecv)
        assertNotNull(trRes)
        assertEquals(88.00, trRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, trRes.txType)
        assertEquals("微信钱包", trRes.assetText)
        assertEquals("微信收款-聚餐AA", trRes.remark)

        // D(L, 3): transfer received when amount is the very last item
        val transferRecvShort = snapshot(
            "com.tencent.mm",
            "你已收款，资金已存入零钱",
            "￥50.00",
        )
        val trShortRes = WeChatFallbackParser.parse(transferRecvShort)
        assertNotNull(trShortRes)
        assertEquals(50.00, trShortRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, trShortRes.txType)
        assertEquals("微信钱包", trShortRes.assetText)

        // D(L, 2): transfer sent / pending
        val transferSent = snapshot(
            "com.tencent.mm",
            "待张三确认收款",
            "￥66.60",
            "提醒对方收款",
            "转账说明",
            "房租水电",
            "转账时间",
            "2026年12月22日 21:00:00",
        )
        val tsRes = WeChatFallbackParser.parse(transferSent)
        assertNotNull(tsRes)
        assertEquals(66.60, tsRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, tsRes.txType)
        assertEquals("微信转账-房租水电", tsRes.remark)
        assertEquals("微信转账", tsRes.shopName)

        // Red packet receive h.v(L)
        val rpRecv = snapshot(
            "com.tencent.mm",
            "返回",
            "小明",
            "发的红包",
            "新年快乐",
            "8.88",
            "元",
            "已存入零钱，可直接消费",
            activity = "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyDetailUI",
        )
        val rprRes = WeChatFallbackParser.parse(rpRecv)
        assertNotNull(rprRes)
        assertEquals(8.88, rprRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, rprRes.txType)
        assertEquals("微信钱包", rprRes.assetText)
        assertEquals("红包", rprRes.shopName)
        assertEquals("小明发的红包-新年快乐", rprRes.remark)

        // Red packet send h.u(L, 0)
        val rpSend = snapshot(
            "com.tencent.mm",
            "返回",
            "我的红包",
            "团建发红包",
            "5个红包共100.00元",
            "未领取的红包，将于24小时后发起退款",
            activity = "com.tencent.mm.plugin.luckymoney.ui.LuckyMoneyDetailUI",
        )
        val rpsRes = WeChatFallbackParser.parse(rpSend)
        assertNotNull(rpsRes)
        assertEquals(100.00, rpsRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_EXPENSE, rpsRes.txType)
        assertEquals("红包", rpsRes.shopName)
        assertEquals("微信红包-团建发红包", rpsRes.remark)
    }

    @Test
    fun weChatGroupPayAndCreditRepaymentParseCorrectly() {
        // Group pay skipped when 你无需支付
        val groupSkip = snapshot(
            "com.tencent.mm",
            "小明发起的群收款",
            "你无需支付",
            "¥50.00",
            "详情",
        )
        assertNull(WeChatFallbackParser.parse(groupSkip))

        // Group pay settled income
        val groupCollected = snapshot(
            "com.tencent.mm",
            "我发起的群收款",
            "已收齐",
            "收到¥120.00",
            "详情",
        )
        val gcRes = WeChatFallbackParser.parse(groupCollected)
        assertNotNull(gcRes)
        assertEquals(120.00, gcRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, gcRes.txType)
        assertEquals("微信钱包", gcRes.assetText)
        assertEquals("微信群收款", gcRes.remark)

        // Pay success -> credit card repayment
        val creditPay = snapshot(
            "com.tencent.mm",
            "支付成功",
            "信用卡还款",
            "￥2,500.00",
            "完成",
        )
        val cpRes = WeChatFallbackParser.parse(creditPay)
        assertNotNull(cpRes)
        assertEquals(2500.00, cpRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, cpRes.txType)
        assertEquals("信用卡还款", cpRes.shopName)
    }
}
