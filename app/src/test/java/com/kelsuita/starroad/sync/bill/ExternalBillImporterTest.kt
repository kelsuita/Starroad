package com.kelsuita.starroad.sync.bill

import com.kelsuita.starroad.data.db.AccountEntity
import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalBillImporterTest {
    @Test
    fun parsesWeChatCsvAndExtractsExternalAccounts() {
        val csv = """
            微信支付账单明细
            ----------------------微信支付账单明细列表--------------------
            交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,商户单号,备注
            2026-12-20 12:30:00,商户消费,瑞幸咖啡,生椰拿铁,支出,¥18.50,招商银行信用卡(1234),支付成功,1001,2001,/
            2026-12-20 18:10:00,转账,张三,转账,收入,¥100.00,零钱,已收钱,1002,2002,/
            2026-12-20 19:00:00,商户消费,测试,取消单,支出,¥50.00,零钱,交易关闭,1003,2003,/
        """.trimIndent()

        val parsed = ExternalBillImporter.parseCsv(csv)
        assertEquals(ExternalBillSource.WECHAT, parsed.source)
        assertEquals(2, parsed.records.size)
        assertEquals(1, parsed.skippedRows)
        assertEquals(0, parsed.records[0].detailType)
        assertEquals(1850L, parsed.records[0].amountCents)
        assertEquals("招商银行信用卡(1234)", parsed.records[0].externalAccountName)
        assertEquals(1, parsed.records[1].detailType)
        assertEquals(10000L, parsed.records[1].amountCents)
        assertTrue(parsed.externalAccountNames.containsAll(listOf("招商银行信用卡(1234)", "零钱")))
    }

    @Test
    fun parsesAlipayGbkCsvAndSuggestsAccountMappings() {
        val csv = """
            支付宝交易记录明细查询
            交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态
            2026-12-21 09:05:11,餐饮美食,麦当劳,mcd@ali,早餐套餐,支出,25.00,花呗,交易成功
            2026-12-21 14:20:00,日用百货,盒马,hm@ali,水果,支出,42.80,招商银行(8899),交易成功
        """.trimIndent()
        val bytes = csv.toByteArray(Charset.forName("GBK"))

        val parsed = ExternalBillImporter.parseBytes(bytes)
        assertEquals(ExternalBillSource.ALIPAY, parsed.source)
        assertEquals(2, parsed.records.size)

        val localAccounts = listOf(
            AccountEntity(id = 10L, name = "支付宝花呗", type = 2),
            AccountEntity(id = 11L, name = "招行主卡", type = 2, cardNum = "62258899"),
            AccountEntity(id = 12L, name = "微信零钱", type = 3),
        )
        val suggested = ExternalBillImporter.suggestAccountMappings(
            externalAccountNames = parsed.externalAccountNames,
            accounts = localAccounts,
            savedMappings = mapOf("花呗" to 10L),
        )
        assertEquals(10L, suggested["花呗"])
        assertEquals(11L, suggested["招商银行(8899)"])
    }
}
