package com.kelsuita.starroad.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMultiAppParsersTest {
    private fun snap(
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

    // ==================== Alipay / MyBank / YuLiBao / XiaoHeBao / RedPacket ====================

    @Test
    fun alipayBillTransferFlagDidiDiscountAndInvalidGuard() {
        // Transfer flag + step progression
        val transferFlagBill = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "张三",
            "25.00",
            "交易成功",
            "转账备注",
            "转账",
            "付款方式",
            "账户余额",
            "创建时间",
            "2026-12-31 10:00:00",
        )
        val tfRes = AlipayFallbackParser.parse(transferFlagBill)
        assertNotNull(tfRes)
        assertEquals(25.00, tfRes!!.amount, 0.001)
        assertEquals("转账给张三", tfRes.remark)
        assertEquals("支付宝", tfRes.assetText)

        // Didi bicycle normalization + 订单金额 discount + 邮储银行信用购 -> 花呗
        val didiBill = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "滴滴出行",
            "-3.50",
            "交易成功",
            "商品说明",
            "青桔单车骑行",
            "付款方式",
            "邮储银行信用购",
            "订单金额",
            "5.00",
        )
        val didiRes = AlipayFallbackParser.parse(didiBill)
        assertNotNull(didiRes)
        assertEquals(3.50, didiRes!!.amount, 0.001)
        assertEquals("自行车", didiRes.shopName)
        assertEquals("花呗", didiRes.assetText)
        assertEquals(150L, didiRes.preferentialCents)

        // Flow 6 invalid list page with 筛选 -> rejected
        val invalidBillList = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "筛选",
            "星巴克",
            "-32.00",
            "交易成功",
        )
        assertNull(AlipayFallbackParser.parse(invalidBillList))
    }

    @Test
    fun alipaySubParsersWsBankXiaoHeBaoYuLiBaoBorrowAndRedPacket() {
        // MyBank G(L)
        val wsBank = snap(
            AlipayFallbackParser.MYBANK_PACKAGE,
            "网商银行·账单详情",
            "余利宝",
            "icon",
            "¥",
            "1,000.00",
            "转入成功",
            "付款账户",
            "招商银行(1234)",
            "交易时间",
            "2026-12-31 09:00:00",
        )
        val wsRes = AlipayFallbackParser.parse(wsBank)
        assertNotNull(wsRes)
        assertEquals(1000.0, wsRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, wsRes.txType)
        assertEquals("招商银行(1234)", wsRes.assetText)
        assertEquals("余利宝", wsRes.targetAssetText)

        // XiaoHeBao H(L)
        val xhb = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "评论",
            "账单备注",
            "200.00",
            "交易成功",
            "转账说明",
            "转出到账户余额",
            "创建时间",
            "2026-12-31 11:00:00",
        )
        val xhbRes = AlipayFallbackParser.parse(xhb)
        assertNotNull(xhbRes)
        assertEquals(200.0, xhbRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, xhbRes.txType)
        assertEquals("支付宝小荷包", xhbRes.assetText)
        assertEquals("支付宝", xhbRes.targetAssetText)

        // YuLiBao I(L)
        val ylb = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "收益详情",
            "收益发放：余利宝",
            "收益",
            "2026.12.31 06:00",
            "+1.23",
        )
        val ylbRes = AlipayFallbackParser.parse(ylb)
        assertNotNull(ylbRes)
        assertEquals(1.23, ylbRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, ylbRes.txType)
        assertEquals("余利宝", ylbRes.assetText)
        assertEquals("余利宝收益", ylbRes.remark)

        // 备用金还款 -> detailType = 3 (borrow) + interest
        val borrowRepay = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "备用金",
            "502.29",
            "还款成功",
        )
        val brRes = AlipayFallbackParser.parse(borrowRepay)
        assertNotNull(brRes)
        assertEquals(502.29, brRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_BORROW, brRes.txType)
        assertEquals(229L, brRes.interestCents)
        assertEquals("支付宝", brRes.assetText)
        assertEquals("备用金", brRes.targetAssetText)

        // Alipay transfer F(L)
        val aliTransfer = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "转账成功",
            "¥66.00",
            "收款方",
            "李四",
            "付款方式",
            "招商银行",
            "(8888)",
            activity = "com.alipay.android.msp.ui.views.MspContainerActivity",
        )
        val trRes = AlipayFallbackParser.parse(aliTransfer)
        assertNotNull(trRes)
        assertEquals(66.0, trRes!!.amount, 0.001)
        assertEquals("转账给李四", trRes.remark)
        assertEquals("招商银行(8888)", trRes.assetText)

        // Alipay red packet receive h.v
        val aliRp = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "支付宝红包",
            "领取成功",
            "王五",
            "恭喜发财",
            "6.66",
            "元",
        )
        val rpRes = AlipayFallbackParser.parse(aliRp)
        assertNotNull(rpRes)
        assertEquals(6.66, rpRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_INCOME, rpRes.txType)
        assertEquals("支付宝", rpRes.assetText)
        assertEquals("王五的红包", rpRes.remark)
    }

    @Test
    fun alipayStatefulSessionCachesPaymentMethodForCreditRepay() {
        val session = AlipayFlowSession()
        // Frame 1: confirm screen (no success cue yet) caches 交易方式
        val confirm = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "确认付款",
            "交易方式",
            "招商银行储蓄卡(1234)",
            activity = "com.alipay.android.msp.ui.views.MspContainerActivity",
        )
        assertNull(AlipayFallbackParser.parse(confirm, session))
        assertTrue(session.active)
        assertEquals("招商银行储蓄卡(1234)", session.cachedPaymentMethod)

        // Frame 2: credit repayment success uses cached payment method
        val repay = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "还款成功",
            "还款信用卡",
            "广发信用卡(9999)",
            "实付金额",
            "¥",
            "1200.00",
            activity = "com.alipay.android.msp.ui.views.MspContainerActivity",
        )
        val res = AlipayFallbackParser.parse(repay, session)
        assertNotNull(res)
        assertEquals(1200.0, res!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, res.txType)
        assertEquals("招商银行储蓄卡(1234)", res.assetText)
        assertEquals("广发信用卡(9999)", res.targetAssetText)
        assertFalse(session.active)
    }

    // ==================== UnionPay ====================

    @Test
    fun unionPayPayAndBillWithInlineLabelExpansionParseCorrectly() {
        // Flow 4: Pay page with bracket-split account merge & discount
        val pay = snap(
            UnionPayFallbackParser.UNIONPAY_PACKAGE,
            "支付成功",
            "全家便利店",
            "¥15.50",
            "-¥2.50",
            "付款方式",
            "中国银行",
            "[借记卡",
            "1234]",
        )
        val payRes = UnionPayFallbackParser.parse(pay)
        assertNotNull(payRes)
        assertEquals(15.50, payRes!!.amount, 0.001)
        assertEquals("全家便利店", payRes.remark)
        assertEquals("中国银行[借记卡1234]", payRes.assetText)
        assertEquals(250L, payRes.preferentialCents)

        // Flow 5: Bill page with inline concatenated labels + transit + discount
        val bill = snap(
            UnionPayFallbackParser.UNIONPAY_PACKAGE,
            "云闪付交易详情",
            "成都地铁",
            "-4.00",
            "乘车线路成都地铁1号线 订单时间2026-12-31 08:30:00 付款卡号招商银行(5678) 优惠抵扣¥1.00",
        )
        val billRes = UnionPayFallbackParser.parse(bill)
        assertNotNull(billRes)
        assertEquals(4.00, billRes!!.amount, 0.001)
        assertEquals("地铁", billRes.shopName)
        assertEquals("招商银行(5678)", billRes.assetText)
        assertEquals(100L, billRes.preferentialCents)
    }

    // ==================== Douyin / JD / Meituan / PDD / e-CNY / Taobao ====================

    @Test
    fun douyinPayAndBillParseCorrectly() {
        // Flow 15: Pay with zero-width space & 抖音月付
        val pay = snap(
            "com.ss.android.ugc.aweme",
            "支付成功",
            "抖音月付，确认收货后付款¥\u200b39.90",
            "收款方",
            "三只松鼠旗舰店",
            "完成",
        )
        val pRes = OtherAppsFallbackParser.parse(pay)
        assertNotNull(pRes)
        assertEquals(39.90, pRes!!.amount, 0.001)
        assertEquals("抖音月付", pRes.assetText)
        assertEquals("三只松鼠旗舰店", pRes.remark)

        // Flow 14: General bill with prefix split & 抖音零钱提现
        val bill = snap(
            "com.ss.android.ugc.aweme.lite",
            "账单详情",
            "抖音零钱提现到银行卡",
            "-50.00",
            "到账方式招商银行(4321)",
            "手续费¥0.05",
            "支付时间",
            "2026-12-31",
            "18:00:00",
        )
        val bRes = OtherAppsFallbackParser.parse(bill)
        assertNotNull(bRes)
        assertEquals(50.00, bRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, bRes.txType)
        assertEquals("抖音", bRes.assetText)
        assertEquals("招商银行(4321)", bRes.targetAssetText)
        assertEquals(5L, bRes.handlingFeeCents)
    }

    @Test
    fun jdPayAndBillParseCorrectly() {
        // Flow 9: Pay page with discount & 白条
        val pay = snap(
            "com.jingdong.app.mall",
            "订单编号",
            "支付成功",
            "白条支付¥199.00，共优惠¥10.00",
            "查看订单",
            activity = "com.jd.lib.cashier.complete.view.CashierCompleteActivity",
        )
        val pRes = OtherAppsFallbackParser.parse(pay)
        assertNotNull(pRes)
        assertEquals(199.00, pRes!!.amount, 0.001)
        assertEquals("京东白条", pRes.assetText)
        assertEquals(1000L, pRes.preferentialCents)

        // Flow 8: Bill detail with 京东小金库转入 & 支付立减
        val bill = snap(
            "com.jd.jrapp",
            "账单详情",
            "京东小金库-转入",
            "300.00",
            "交易成功",
            "交易说明",
            "京东小金库-转入",
            "支付方式",
            "招商银行(1234)",
            "创建时间",
            "2026-12-31 12:00:00",
        )
        val bRes = OtherAppsFallbackParser.parse(bill)
        assertNotNull(bRes)
        assertEquals(300.00, bRes!!.amount, 0.001)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, bRes.txType)
        assertEquals("招商银行(1234)", bRes.assetText)
        assertEquals("京东小金库", bRes.targetAssetText)
    }

    @Test
    fun meituanPddEcnyAndTaobaoTwoStageParseCorrectly() {
        // Meituan pay result fast path (Flow 7)
        val mtPay = snap(
            "com.sankuai.meituan.takeoutnew",
            "支付成功 ¥28.50",
            "美团月付",
            "支付优惠",
            "-¥3.50",
        )
        val mtRes = OtherAppsFallbackParser.parse(mtPay)
        assertNotNull(mtRes)
        assertEquals(28.50, mtRes!!.amount, 0.001)
        assertEquals("美团月付", mtRes.assetText)
        assertEquals(350L, mtRes.preferentialCents)

        // Pinduoduo Flow 10 bill with 多多钱包余额 normalization & 原金额 discount
        val pddBill = snap(
            OtherAppsFallbackParser.PDD_PACKAGE,
            "账单详情",
            "纸巾整箱",
            "-19.90",
            "支付方式",
            "多多钱包余额",
            "原金额",
            "¥24.90",
            "支付时间",
            "2026-12-31 14:00:00",
            "交易单号",
            "9990001",
        )
        val pddRes = OtherAppsFallbackParser.parse(pddBill)
        assertNotNull(pddRes)
        assertEquals(19.90, pddRes!!.amount, 0.001)
        assertEquals("多多钱包", pddRes.assetText)
        assertEquals(500L, pddRes.preferentialCents)

        // e-CNY Flow 18 bill (点 -> .)
        val ecnyBill = snap(
            OtherAppsFallbackParser.ECNY_PACKAGE,
            "交易详情",
            "肯德基",
            "支出32点50元",
            "付款钱包",
            "中国银行-尾号1234",
            "交易时间",
            "2026-12-31 13:00:00",
        )
        val ecnyRes = OtherAppsFallbackParser.parse(ecnyBill)
        assertNotNull(ecnyRes)
        assertEquals(32.50, ecnyRes!!.amount, 0.001)
        assertEquals("中国银行", ecnyRes.assetText)
        assertEquals("肯德基", ecnyRes.remark)

        // Taobao Flow 16 two-stage K -> J -> S
        val tbSession = TaobaoFlowSession()
        val tbStart = snap(
            "com.tmall.wireless",
            "¥",
            "129.00",
            "支付宝账号",
            "账户",
            "花呗(优先)",
            "需付款",
            "¥129.00",
            "确认付款",
        )
        assertNull(OtherAppsFallbackParser.parse(tbStart, tbSession))
        assertNotNull(tbSession.cachedSnapshot)

        val tbEnd = snap(
            "com.tmall.wireless",
            "支付成功",
            "查看订单",
        )
        val tbRes = OtherAppsFallbackParser.parse(tbEnd, tbSession)
        assertNotNull(tbRes)
        assertEquals(129.00, tbRes!!.amount, 0.001)
        assertEquals("花呗", tbRes.assetText)
        assertEquals("天猫", tbRes.shopName)
        assertEquals("天猫购物", tbRes.remark)
        assertNull(tbSession.cachedSnapshot)
    }

    @Test
    fun multiAccountAllocationsTouchPayRescanAndEdgeRulesWork() {
        // 1. Multi-account split from Alipay 交易方式 + resolveMultiAccountAllocations
        val multiAlipay = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "盒马鲜生",
            "-88.00",
            "交易成功",
            "交易方式",
            "账户余额",
            "¥30.00",
            "花呗",
            "¥58.00",
        )
        val maRes = AlipayFallbackParser.parse(multiAlipay)
        assertNotNull(maRes)
        assertEquals(2, maRes!!.multiAccountParts.size)
        assertEquals("支付宝" to 3000L, maRes.multiAccountParts[0])
        assertEquals("花呗" to 5800L, maRes.multiAccountParts[1])

        val resolved = AutoParserCommon.resolveMultiAccountAllocations(
            parts = maRes.multiAccountParts,
            totalAmountCents = 8800L,
        ) { name ->
            when (name) {
                "支付宝" -> 10L
                "花呗" -> 20L
                else -> 0L
            }
        }
        assertEquals(2, resolved.size)
        assertEquals(10L, resolved[0].accountId)
        assertEquals(3000L, resolved[0].amountCents)
        assertEquals(20L, resolved[1].accountId)
        assertEquals(5800L, resolved[1].amountCents)

        // Sum mismatch or unresolved account safely falls back to emptyList()
        val invalidSum = AutoParserCommon.resolveMultiAccountAllocations(
            parts = maRes.multiAccountParts,
            totalAmountCents = 9900L,
        ) { name -> if (name == "支付宝") 10L else 20L }
        assertTrue(invalidSum.isEmpty())

        // 2. Alipay NFC "碰一下" delayed rescan detection
        val touchPending = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "碰一下",
            "安全支付中",
            activity = "com.alipay.android.msp.ui.views.NfcPayActivity",
        )
        assertTrue(AlipayFallbackParser.needsTouchPayRescan(touchPending))

        val touchCalculating = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "支付成功",
            "计算中",
            activity = "com.alipay.android.msp.ui.views.MspContainerActivity",
        )
        assertTrue(AlipayFallbackParser.needsTouchPayRescan(touchCalculating))

        val touchDone = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "支付成功",
            "碰一下立减",
            "¥12.00",
            "完成",
            activity = "com.alipay.android.msp.ui.views.NfcPayActivity",
        )
        assertFalse(AlipayFallbackParser.needsTouchPayRescan(touchDone))

        // 3. Alipay Ele.me row helper x(L, s, i) + standalone earnings
        val elemeBill = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "饿了么",
            "右箭头",
            "图标",
            "详情",
            "麦当劳外卖",
            "-35.00",
            "交易成功",
        )
        val eleRes = AlipayFallbackParser.parse(elemeBill)
        assertNotNull(eleRes)
        assertEquals(35.00, eleRes!!.amount, 0.001)
        assertTrue(eleRes.remark.contains("麦当劳外卖"))

        // 4. Meituan 先用后付自动扣款成功 + Douyin 赔付方式 + UnionPay 公交
        val mtPayLater = snap(
            "com.sankuai.meituan",
            "账单详情",
            "美团单车",
            "-1.50",
            "先用后付自动扣款成功",
        )
        val mtPlRes = OtherAppsFallbackParser.parse(mtPayLater)
        assertNotNull(mtPlRes)
        assertEquals("先用后付", mtPlRes!!.assetText)

        val dyComp = snap(
            "com.ss.android.ugc.aweme",
            "赔付详情",
            "订单赔付",
            "15.00",
            "赔付方式",
            "抖音零钱",
            "提现申请",
            "2026-12-31 19:20:00",
        )
        val dyCompRes = OtherAppsFallbackParser.parse(dyComp)
        assertNotNull(dyCompRes)
        assertEquals(A11yRule.TX_TYPE_INCOME, dyCompRes!!.txType)
        assertEquals("抖音零钱", dyCompRes.assetText)

        val upBus = snap(
            UnionPayFallbackParser.UNIONPAY_PACKAGE,
            "账单详情",
            "公交出行",
            "-2.00",
            "公交",
            "交易时间",
            "2026-12-31 07:45:00",
        )
        val upBusRes = UnionPayFallbackParser.parse(upBus)
        assertNotNull(upBusRes)
        assertEquals("公交", upBusRes!!.shopName)
    }

    @Test
    fun auditRegressionBugsStayFixedAcrossAllParsers() {
        // 1. Alipay: prefix discount -￥5.00 before main amount must not be swallowed as main amount
        val aliPrefixDiscount = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "喜茶",
            "-￥5.00",
            "实付",
            "¥23.00",
            "交易成功",
        )
        val apdRes = AlipayFallbackParser.parse(aliPrefixDiscount)
        assertNotNull(apdRes)
        assertEquals(23.00, apdRes!!.amount, 0.001)
        assertEquals(500L, apdRes.preferentialCents)

        // 2. Alipay: 账单管理 + 支付成功 routes to bill flow (flow 6), not pay flow (flow 2)
        val aliBillMgmt = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单管理",
            "星巴克",
            "-32.00",
            "支付成功",
            "对此订单有疑问",
            "付款方式",
            "花呗",
        )
        val abmRes = AlipayFallbackParser.parse(aliBillMgmt)
        assertNotNull(abmRes)
        assertEquals(AlipayFallbackParser.RULE_ID_BILL, abmRes!!.rule.id)
        assertEquals(32.00, abmRes.amount, 0.001)

        // 3. Alipay: red packet send H1 ("已领取...个，共.../X元") and receive without "领取成功"
        val aliRpSendH1 = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "支付宝红包",
            "新年快乐",
            "已领取1/5个，共2.00/10.00元",
        )
        val rpsRes = AlipayFallbackParser.parse(aliRpSendH1)
        assertNotNull(rpsRes)
        assertEquals(AlipayFallbackParser.RULE_ID_RED_PACKET_SEND, rpsRes!!.rule.id)
        assertEquals(10.00, rpsRes.amount, 0.001)

        val aliRpRecvNoSuccessWord = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "支付宝红包",
            "李四",
            "大吉大利",
            "8.88",
            "元",
        )
        val rprRes = AlipayFallbackParser.parse(aliRpRecvNoSuccessWord)
        assertNotNull(rprRes)
        assertEquals(AlipayFallbackParser.RULE_ID_RED_PACKET_RECEIVE, rprRes!!.rule.id)
        assertEquals(8.88, rprRes.amount, 0.001)
        assertEquals("李四的红包", rprRes.remark)

        // 4. Alipay: 收款方式 appearing before 付款方式 preserves both accounts
        val aliRecvBeforePay = snap(
            AlipayFallbackParser.ALIPAY_PACKAGE,
            "账单详情",
            "余额宝-转出到招商银行",
            "-500.00",
            "交易成功",
            "收款方式",
            "招商银行(1234)",
            "付款方式",
            "余额宝",
        )
        val rbpRes = AlipayFallbackParser.parse(aliRecvBeforePay)
        assertNotNull(rbpRes)
        assertEquals("余额宝", rbpRes!!.assetText)
        assertEquals("招商银行(1234)", rbpRes.targetAssetText)

        // 5. UnionPay: discount after 付款方式 is still parsed; 转出成功 sets transfer type
        val upDiscountAfterPayMethod = snap(
            UnionPayFallbackParser.UNIONPAY_PACKAGE,
            "支付成功",
            "罗森便利店",
            "¥18.00",
            "付款方式",
            "招商银行[借记卡1234]",
            "-¥3.00",
        )
        val updRes = UnionPayFallbackParser.parse(upDiscountAfterPayMethod)
        assertNotNull(updRes)
        assertEquals(18.00, updRes!!.amount, 0.001)
        assertEquals(300L, updRes.preferentialCents)

        val upTransferOut = snap(
            UnionPayFallbackParser.UNIONPAY_PACKAGE,
            "¥200.00",
            "转出成功",
            "付款卡号",
            "招商银行(1111)",
            "收款卡号",
            "建设银行(2222)",
            "创建时间",
            "2026-12-31 10:00:00",
        )
        val uptRes = UnionPayFallbackParser.parse(upTransferOut)
        assertNotNull(uptRes)
        assertEquals(A11yRule.TX_TYPE_TRANSFER, uptRes!!.txType)

        // 6. Douyin: "抖音支付 (招商银行)" is preserved after space preprocessing
        val dyBankCard = snap(
            "com.ss.android.ugc.aweme",
            "账单详情",
            "瑞幸咖啡",
            "-19.90",
            "支付方式 抖音支付 (招商银行)",
            "支付时间 2026-12-31 10:20:00",
        )
        val dyRes = OtherAppsFallbackParser.parse(dyBankCard)
        assertNotNull(dyRes)
        assertEquals("招商银行", dyRes!!.assetText)

        // 7. JD: order detail / tracking containing 下单成功 must NOT falsely trigger JD pay scene
        val jdOrderDetail = snap(
            "com.jingdong.app.mall",
            "订单详情",
            "下单成功",
            "商品金额",
            "¥199.00",
            "实付款",
            "¥189.00",
        )
        assertNull(OtherAppsFallbackParser.parse(jdOrderDetail))

        // 8. Meituan: 交易单号 routes to bill parser (not pay result) and 退款至 sets assetText
        val mtRefundBill = snap(
            "com.sankuai.meituan",
            "麦当劳",
            "+28.00",
            "退款成功",
            "交易类型",
            "退款",
            "退款至",
            "美团零钱",
            "交易单号",
            "MT20261231001",
            "支付时间",
            "2026-12-31 12:00:00",
        )
        val mtRefRes = OtherAppsFallbackParser.parse(mtRefundBill)
        assertNotNull(mtRefRes)
        assertEquals("meituan_flow7_bill", mtRefRes!!.rule.id)
        assertEquals(A11yRule.TX_TYPE_INCOME, mtRefRes.txType)
        assertEquals("美团零钱", mtRefRes.assetText)

        // 9. e-CNY: 退款去向 maps to income + assetText
        val ecnyRefund = snap(
            OtherAppsFallbackParser.ECNY_PACKAGE,
            "交易详情",
            "退款",
            "收入12.50元",
            "退款去向",
            "中国银行-尾号1234",
            "交易时间",
            "2026-12-31 16:00:00",
        )
        val ecnyRefRes = OtherAppsFallbackParser.parse(ecnyRefund)
        assertNotNull(ecnyRefRes)
        assertEquals(A11yRule.TX_TYPE_INCOME, ecnyRefRes!!.txType)
        assertEquals("中国银行", ecnyRefRes.assetText)
    }
}
