package com.kelsuita.starroad.auto

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoDedupPipelineTest {

    @Test
    fun buildScreenFingerprint_dropsTrailingTwoItemsWhenMoreThanFive() {
        val nodes = listOf("支付成功", "瑞幸咖啡", "¥19.90", "花呗", "2026-04-20 12:30", "广告推荐1", "广告推荐2")
        val fp = AutoDedupPipeline.buildScreenFingerprint(nodes)
        assertEquals("支付成功#瑞幸咖啡#¥19.90#花呗#2026-04-20 12:30", fp)
    }

    @Test
    fun buildScreenFingerprint_keepsAllWhenFiveOrFewer() {
        val nodes = listOf("支付成功", "瑞幸咖啡", "¥19.90", "花呗", "完成")
        val fp = AutoDedupPipeline.buildScreenFingerprint(nodes)
        assertEquals("支付成功#瑞幸咖啡#¥19.90#花呗#完成", fp)
    }

    @Test
    fun buildScreenFingerprint_filtersLongPureAsciiIdsButKeepsLongChineseText() {
        val orderId = "202604202200145678901234567890"
        val longChinese = "这是一段超过二十个字符的中文商品说明文案用于验证不会误过滤"
        val nodes = listOf("账单详情", "¥28.00", orderId, longChinese)
        val fp = AutoDedupPipeline.buildScreenFingerprint(nodes)
        assertFalse(fp.contains(orderId))
        assertTrue(fp.contains(longChinese))
    }

    @Test
    fun isSameScreen_trueAtHalfOrAbovePrefixRatio() {
        val a = "支付成功#瑞幸咖啡#¥19.90#花呗"
        val b = "支付成功#瑞幸咖啡#¥19.90#余额宝"
        assertTrue(AutoDedupPipeline.isSameScreen(a, b))
    }

    @Test
    fun isSameScreen_falseWhenScreenChanges() {
        val a = "支付成功#瑞幸咖啡#¥19.90#花呗"
        val b = "首页#扫一扫#收付款#卡包"
        assertFalse(AutoDedupPipeline.isSameScreen(a, b))
        assertFalse(AutoDedupPipeline.isSameScreen("", b))
    }

    @Test
    fun buildResultSignature_distinguishesAmountAndRemark() {
        val s1 = AutoDedupPipeline.buildResultSignature("com.eg.android.AlipayGphone", 0, 1990L, "花呗", "瑞幸咖啡", "2026-04-20 12:30")
        val s2 = AutoDedupPipeline.buildResultSignature("com.eg.android.AlipayGphone", 0, 1990L, "花呗", "瑞幸咖啡", "2026-04-20 12:30")
        val s3 = AutoDedupPipeline.buildResultSignature("com.eg.android.AlipayGphone", 0, 2990L, "花呗", "瑞幸咖啡", "2026-04-20 12:30")
        assertEquals(s1, s2)
        assertNotEquals(s1, s3)
    }

    @Test
    fun minuteWindow_coversExactMinuteStartToPlus59999Ms() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 20, 14, 35, 42)
            set(Calendar.MILLISECOND, 789)
        }
        val (start, end) = AutoDedupPipeline.minuteWindow(cal.timeInMillis)
        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(2026, startCal.get(Calendar.YEAR))
        assertEquals(Calendar.APRIL, startCal.get(Calendar.MONTH))
        assertEquals(20, startCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, startCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(35, startCal.get(Calendar.MINUTE))
        assertEquals(0, startCal.get(Calendar.SECOND))
        assertEquals(0, startCal.get(Calendar.MILLISECOND))
        assertEquals(start + 59_999L, end)
    }

    @Test
    fun globalThrottle_blocksWithinIntervalAndAllowsAfter() {
        val throttle = AutoDedupPipeline.GlobalThrottle(500L)
        assertTrue(throttle.tryAcquire(1_000L))
        assertFalse(throttle.tryAcquire(1_200L))
        assertFalse(throttle.tryAcquire(1_499L))
        assertTrue(throttle.tryAcquire(1_500L))
        assertFalse(throttle.tryAcquire(1_900L))
        assertTrue(throttle.tryAcquire(2_000L))
    }
}
