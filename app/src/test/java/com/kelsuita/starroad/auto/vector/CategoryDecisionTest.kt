package com.kelsuita.starroad.auto.vector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryDecisionTest {
    private fun sample(
        id: Long = 1L,
        category: String = "餐饮",
        sub: String = "",
        sim: Float,
        weight: Double = 1.0,
        hits: Int = 0,
    ) = SampleScoreInput(id, category, sub, sim, weight, hits)

    @Test
    fun broadNoiseTermsAreDetectedAfterClean() {
        assertTrue(CategoryDecision.isBroadNoiseForPreset(TextNormalizer.clean("微信支付")))
        assertTrue(CategoryDecision.isBroadNoiseForPreset(TextNormalizer.clean("美团订单")))
        assertFalse(CategoryDecision.isBroadNoiseForPreset(TextNormalizer.clean("瑞幸咖啡")))
    }

    @Test
    fun twoLowSimilaritySamplesNoLongerAccepted() {
        // Old logic accepted scored.size >= 2 even with sim 0.40; new rawSim gate rejects.
        val result = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, sub = "午餐", sim = 0.40f),
                sample(id = 2, sub = "晚餐", sim = 0.40f),
            ),
            validCats = listOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to listOf("午餐", "晚餐")),
            predictSub = true,
        )
        assertNull(result)
    }

    @Test
    fun highConfidenceSampleAcceptedAndReturnsHitId() {
        val result = CategoryDecision.decide(
            samples = listOf(sample(id = 42, sub = "咖啡饮品", sim = 0.80f)),
            validCats = listOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to listOf("咖啡饮品")),
            predictSub = true,
        )
        assertNotNull(result)
        assertEquals("餐饮", result!!.category)
        assertEquals("咖啡饮品", result.subCategory)
        assertEquals(42L, result.hitSampleId)
        assertTrue(result.rawSim >= VectorConfig.MIN_RAW_SIM)
        assertTrue(result.score >= VectorConfig.HIGH_THRESHOLD)
    }

    @Test
    fun lowThresholdRequiresMarginOverSecondCategory() {
        val close = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, category = "餐饮", sim = 0.70f),
                sample(id = 2, category = "购物", sim = 0.68f),
            ),
            validCats = listOf("餐饮", "购物"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNull(close)

        val clear = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, category = "餐饮", sim = 0.70f),
                sample(id = 2, category = "购物", sim = 0.50f),
            ),
            validCats = listOf("餐饮", "购物"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNotNull(clear)
        assertEquals("餐饮", clear!!.category)
    }

    @Test
    fun rawSimGateRejectsEvenIfWeightedScoreWouldPass() {
        val result = CategoryDecision.decide(
            samples = listOf(sample(category = "餐饮", sim = 0.60f, weight = 2.0)),
            validCats = listOf("餐饮"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNull(result)
    }

    @Test
    fun hitCountBoostsPopularSampleAcrossHighThreshold() {
        // 0.65² = 0.4225 < 0.50 with hitCount=0; pop with hitCount=10 is 1 + 0.1*ln(11) ≈ 1.2398 -> 0.5238
        val cold = CategoryDecision.decide(
            samples = listOf(sample(sim = 0.65f, hits = 0)),
            validCats = listOf("餐饮"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNotNull(cold)
        assertTrue(cold!!.score < VectorConfig.HIGH_THRESHOLD)

        val hot = CategoryDecision.decide(
            samples = listOf(sample(sim = 0.65f, hits = 10)),
            validCats = listOf("餐饮"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNotNull(hot)
        assertTrue(hot!!.score >= VectorConfig.HIGH_THRESHOLD)
    }

    @Test
    fun invalidAndPlaceholderCategoriesAreFiltered() {
        val result = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, category = "自定义", sim = 0.99f),
                sample(id = 2, category = "已删除分类", sim = 0.99f),
                sample(id = 3, category = "餐饮", sim = 0.80f),
            ),
            validCats = listOf("餐饮"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNotNull(result)
        assertEquals("餐饮", result!!.category)
    }

    @Test
    fun subCategoryUsesThresholdMarginAndSmallSampleCompensation() {
        val accepted = CategoryDecision.decide(
            samples = listOf(sample(sub = "咖啡饮品", sim = 0.80f)),
            validCats = listOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to listOf("咖啡饮品", "午餐")),
            predictSub = true,
        )
        assertNotNull(accepted)
        assertEquals("咖啡饮品", accepted!!.subCategory)

        val ambiguous = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, sub = "咖啡饮品", sim = 0.70f),
                sample(id = 2, sub = "午餐", sim = 0.68f),
            ),
            validCats = listOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to listOf("咖啡饮品", "午餐")),
            predictSub = true,
        )
        assertNotNull(ambiguous)
        assertEquals("", ambiguous!!.subCategory)

        // Same sub sampled 4 times: score damped by 1/sqrt(4), so weaker than single-sample sub.
        val damped = CategoryDecision.decide(
            samples = listOf(
                sample(id = 1, sub = "午餐", sim = 0.80f),
                sample(id = 2, sub = "午餐", sim = 0.80f),
                sample(id = 3, sub = "午餐", sim = 0.80f),
                sample(id = 4, sub = "午餐", sim = 0.80f),
                sample(id = 5, sub = "晚餐", sim = 0.75f),
            ),
            validCats = listOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to listOf("午餐", "晚餐")),
            predictSub = true,
        )
        assertNotNull(damped)
        assertEquals("晚餐", damped!!.subCategory)
    }

    @Test
    fun presetHeadFiltersInvalidCategoriesAndSubs() {
        val cats = arrayOf("__REJECT__", "餐饮", "已删除分类")
        val subs = arrayOf("", "咖啡饮品", "")
        val probs = floatArrayOf(0.05f, 0.80f, 0.15f)
        val selection = PresetHeadClassifier.selectHeadCategory(
            cats = cats,
            subs = subs,
            probs = probs,
            validCats = setOf("餐饮"),
            validSubsByCat = mapOf("餐饮" to setOf("午餐")),
            predictSub = true,
        )
        assertNotNull(selection)
        assertEquals("餐饮", selection!!.category)
        // 咖啡饮品 is not in validSubs for 餐饮, so sub must be cleared.
        assertEquals("", selection.subCategory)
        assertEquals(0f, selection.subProb)

        val invalidCatSelection = PresetHeadClassifier.selectHeadCategory(
            cats = arrayOf("__REJECT__", "已删除分类"),
            subs = arrayOf("", ""),
            probs = floatArrayOf(0.05f, 0.95f),
            validCats = setOf("餐饮"),
            validSubsByCat = emptyMap(),
            predictSub = false,
        )
        assertNull(invalidCatSelection)
    }
}
