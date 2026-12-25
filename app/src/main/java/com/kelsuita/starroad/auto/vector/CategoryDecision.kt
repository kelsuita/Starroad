package com.kelsuita.starroad.auto.vector

import kotlin.math.ln
import kotlin.math.sqrt

internal data class SampleScoreInput(
    val id: Long,
    val category: String,
    val subCategory: String,
    val sim: Float,
    val weight: Double,
    val hitCount: Int,
)

internal data class CategoryDecisionResult(
    val category: String,
    val subCategory: String,
    val score: Float,
    val subScore: Float,
    val rawSim: Float,
    val hitSampleId: Long,
)

/**
 * Pure decision logic for local KNN category prediction (no Android dependencies).
 *
 * Aligned with Tally's latest local predictor:
 * - pair score = sim² × weight × (1 + 0.1 × ln(1 + hitCount)), max per (category, subCategory)
 * - category score = max pair score under that category (no anchors in Starroad)
 * - raw cosine similarity gate: >= 0.65
 * - high threshold 0.50, or low threshold 0.38 with >= 0.05 margin over second category
 * - sub-category high 0.50, or low 0.42 with >= 0.06 margin; sample count < 5 damped by 1/sqrt(cnt)
 */
internal object CategoryDecision {
    private const val PLACEHOLDER = "自定义"

    /** Broad payment-channel terms that carry no merchant semantics; skip preset head for these. */
    private val BROAD_NOISE_FOR_PRESET = setOf(
        "微信支付", "支付宝", "个人转账", "微信转账", "支付宝转账", "扫二维码付款",
        "二维码收款", "群收款", "淘宝订单", "京东订单", "拼多多订单", "美团订单",
        "淘宝购物", "京东购物", "拼多多购物", "消费支出", "商品付款", "商户收款",
        "在线支付", "快捷支付", "银联消费", "云闪付消费", "生活缴费", "零钱支付",
        "花呗付款", "白条支付", "信用卡消费", "扫码支付", "扫码付款", "收款码",
    )

    fun isBroadNoiseForPreset(core: String): Boolean = core in BROAD_NOISE_FOR_PRESET

    fun decide(
        samples: List<SampleScoreInput>,
        validCats: Collection<String>,
        validSubsByCat: Map<String, Collection<String>>,
        predictSub: Boolean,
    ): CategoryDecisionResult? {
        val pairScore = HashMap<Pair<String, String>, Float>()
        val pairCount = HashMap<Pair<String, String>, Int>()
        val pairBestId = HashMap<Pair<String, String>, Long>()
        val parentRawSim = HashMap<String, Float>()

        for (s in samples) {
            val cat = s.category.trim()
            if (cat.isEmpty() || cat == PLACEHOLDER) continue
            val sub = s.subCategory.trim()
            val sim = s.sim.coerceAtLeast(0f)

            val prevRaw = parentRawSim[cat]
            if (prevRaw == null || sim > prevRaw) parentRawSim[cat] = sim

            val pop = 1.0 + 0.1 * ln(1.0 + s.hitCount.coerceAtLeast(0))
            val score = (sim.toDouble() * sim.toDouble() * s.weight.coerceAtLeast(0.0) * pop).toFloat()
            val key = cat to sub
            if (score > (pairScore[key] ?: -1f)) {
                pairScore[key] = score
                pairBestId[key] = s.id
            }
            pairCount[key] = (pairCount[key] ?: 0) + 1
        }

        val parentSample = HashMap<String, Float>()
        val parentBestId = HashMap<String, Long>()
        for ((key, score) in pairScore) {
            val cat = key.first
            if (score > (parentSample[cat] ?: -1f)) {
                parentSample[cat] = score
                parentBestId[cat] = pairBestId[key] ?: 0L
            }
        }

        val candidates = validCats
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != PLACEHOLDER }
            .distinct()
        if (candidates.isEmpty()) return null

        var bestCat: String? = null
        var bestCatScore = -1f
        var secondCatScore = -1f
        for (cat in candidates) {
            val score = parentSample[cat] ?: 0f
            if (score > bestCatScore) {
                secondCatScore = bestCatScore
                bestCatScore = score
                bestCat = cat
            } else if (score > secondCatScore) {
                secondCatScore = score
            }
        }
        if (bestCat == null || bestCatScore <= 0f) return null

        val bestRawSim = parentRawSim[bestCat] ?: 0f
        if (bestRawSim < VectorConfig.MIN_RAW_SIM) return null

        val catAccepted = bestCatScore >= VectorConfig.HIGH_THRESHOLD ||
            (bestCatScore >= VectorConfig.LOW_THRESHOLD &&
                (bestCatScore - maxOf(0f, secondCatScore)) >= VectorConfig.CATEGORY_MARGIN)
        if (!catAccepted) return null

        var bestSub = ""
        var bestSubScore = 0f
        if (predictSub) {
            val subs = validSubsByCat[bestCat]
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
            var bestName: String? = null
            var best = -1f
            var second = -1f
            for (sub in subs) {
                val key = bestCat to sub
                val cnt = pairCount[key] ?: 0
                var score = pairScore[key] ?: 0f
                if (cnt in 1 until 5) {
                    score *= (1.0 / sqrt(cnt.toDouble())).toFloat()
                }
                if (score > best) {
                    second = best
                    best = score
                    bestName = sub
                } else if (score > second) {
                    second = score
                }
            }
            if (bestName != null && best > 0f) {
                val accepted = best >= VectorConfig.SUB_HIGH_THRESHOLD ||
                    (best >= VectorConfig.SUB_LOW_THRESHOLD &&
                        (best - maxOf(0f, second)) >= VectorConfig.SUB_MARGIN)
                if (accepted) {
                    bestSub = bestName
                    bestSubScore = best
                }
            }
        }

        return CategoryDecisionResult(
            category = bestCat,
            subCategory = bestSub,
            score = bestCatScore,
            subScore = bestSubScore,
            rawSim = bestRawSim,
            hitSampleId = parentBestId[bestCat] ?: 0L,
        )
    }
}
