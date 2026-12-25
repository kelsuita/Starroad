package com.kelsuita.starroad.auto.vector

import android.content.Context
import java.io.BufferedInputStream
import java.io.DataInputStream
import kotlin.math.exp

/**
 * Pre-trained MLP classification head (`assets/vector/preset_head_v1.bin` from Tally)
 * operating on 512-dim BGE embeddings with temperature scaling and `__REJECT__` class.
 */
class PresetHeadClassifier private constructor() {
    private data class Head(
        val inDim: Int,
        val hiddenDim: Int,
        val numClasses: Int,
        val temperature: Float,
        val cats: Array<String>,
        val subs: Array<String>,
        val w1: FloatArray,
        val b1: FloatArray,
        val w2: FloatArray,
        val b2: FloatArray,
    )

    private var expenseHead: Head? = null
    private var incomeHead: Head? = null

    @Volatile
    private var loaded: Boolean = false

    fun isReady(type: Int): Boolean = (if (type == 1) incomeHead else expenseHead) != null

    private fun ensureLoaded(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            try {
                ctx.applicationContext.assets.open(VectorConfig.PRESET_HEAD_ASSET).use { raw ->
                    DataInputStream(BufferedInputStream(raw, 32768)).use { dis ->
                        val magic = ByteArray(4)
                        dis.readFully(magic)
                        if (String(magic, Charsets.US_ASCII) != "BGHD") return
                        val version = readU16LE(dis)
                        val numHeads = readU16LE(dis)
                        if (version != 1) return
                        repeat(numHeads) {
                            val txType = dis.readUnsignedByte()
                            val inDim = readU16LE(dis)
                            val hiddenDim = readU16LE(dis)
                            val numClasses = readU16LE(dis)
                            val rawTemp = Float.fromBits(readI32LE(dis))
                            val temp = if (rawTemp <= 0.05f || rawTemp.isNaN()) 1f else rawTemp
                            val cats = Array(numClasses) { "" }
                            val subs = Array(numClasses) { "" }
                            for (c in 0 until numClasses) {
                                val cLen = readU16LE(dis)
                                val sLen = readU16LE(dis)
                                if (cLen > 0) {
                                    val cb = ByteArray(cLen)
                                    dis.readFully(cb)
                                    cats[c] = String(cb, Charsets.UTF_8)
                                }
                                if (sLen > 0) {
                                    val sb = ByteArray(sLen)
                                    dis.readFully(sb)
                                    subs[c] = String(sb, Charsets.UTF_8)
                                }
                            }
                            val w1 = readF16ArrayLE(dis, hiddenDim * inDim)
                            val b1 = readF16ArrayLE(dis, hiddenDim)
                            val w2 = readF16ArrayLE(dis, numClasses * hiddenDim)
                            val b2 = readF16ArrayLE(dis, numClasses)
                            val head = Head(inDim, hiddenDim, numClasses, temp, cats, subs, w1, b1, w2, b2)
                            if (txType == 0) expenseHead = head else if (txType == 1) incomeHead = head
                        }
                    }
                }
            } catch (ignored: Throwable) {
            } finally {
                loaded = true
            }
        }
    }

    fun predict(
        q: FloatArray,
        type: Int,
        predictSub: Boolean,
        validCats: Set<String> = emptySet(),
        validSubsByCat: Map<String, Set<String>> = emptyMap(),
    ): CategoryPrediction? {
        val head = (if (type == 1) incomeHead else expenseHead) ?: return null
        if (q.size != head.inDim) return null

        val hDim = head.hiddenDim
        val dDim = head.inDim
        val cDim = head.numClasses
        val hidden = FloatArray(hDim)
        for (h in 0 until hDim) {
            var sum = head.b1[h]
            val base = h * dDim
            for (d in 0 until dDim) sum += head.w1[base + d] * q[d]
            hidden[h] = if (sum > 0f) sum else 0f
        }

        val logits = FloatArray(cDim)
        val invT = 1f / head.temperature
        var maxLogit = -Float.MAX_VALUE
        for (c in 0 until cDim) {
            var sum = head.b2[c]
            val base = c * hDim
            for (h in 0 until hDim) sum += head.w2[base + h] * hidden[h]
            val scaled = sum * invT
            logits[c] = scaled
            if (scaled > maxLogit) maxLogit = scaled
        }

        val probs = FloatArray(cDim)
        var expSum = 0.0
        for (c in 0 until cDim) {
            val e = exp((logits[c] - maxLogit).toDouble())
            probs[c] = e.toFloat()
            expSum += e
        }
        if (expSum <= 0.0) return null
        val invSum = (1.0 / expSum).toFloat()
        for (c in 0 until cDim) probs[c] *= invSum

        if (cDim > 0 && head.cats[0] == REJECT_CAT && probs[0] >= REJECT_PROB_LIMIT) return null

        val selection = selectHeadCategory(
            cats = head.cats,
            subs = head.subs,
            probs = probs,
            validCats = validCats,
            validSubsByCat = validSubsByCat,
            predictSub = predictSub,
        ) ?: return null

        return CategoryPrediction(
            bigName = selection.category,
            smallName = selection.subCategory,
            score = selection.categoryProb,
            fromPresetHead = true,
            rawSim = selection.categoryProb,
            subScore = selection.subProb,
        )
    }

    private fun readU16LE(dis: DataInputStream): Int {
        val b0 = dis.readUnsignedByte()
        val b1 = dis.readUnsignedByte()
        return b0 or (b1 shl 8)
    }

    private fun readI32LE(dis: DataInputStream): Int {
        val b0 = dis.readUnsignedByte()
        val b1 = dis.readUnsignedByte()
        val b2 = dis.readUnsignedByte()
        val b3 = dis.readUnsignedByte()
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }

    private fun readF16ArrayLE(dis: DataInputStream, count: Int): FloatArray {
        val raw = ByteArray(count * 2)
        dis.readFully(raw)
        val out = FloatArray(count)
        for (i in 0 until count) {
            val h = (raw[i * 2].toInt() and 0xFF) or ((raw[i * 2 + 1].toInt() and 0xFF) shl 8)
            out[i] = VectorCodec.halfToFloat(h)
        }
        return out
    }

    companion object {
        private const val REJECT_CAT = "__REJECT__"
        private const val REJECT_PROB_LIMIT = 0.35f
        private const val MIN_CAT_PROB = 0.55f
        private const val MIN_SUB_PROB = 0.38f
        private const val MIN_SUB_RATIO = 0.65f

        internal data class HeadSelection(
            val category: String,
            val categoryProb: Float,
            val subCategory: String,
            val subProb: Float,
        )

        internal fun selectHeadCategory(
            cats: Array<String>,
            subs: Array<String>,
            probs: FloatArray,
            validCats: Set<String>,
            validSubsByCat: Map<String, Set<String>>,
            predictSub: Boolean,
        ): HeadSelection? {
            val cDim = cats.size
            val allowed = validCats.takeIf { it.isNotEmpty() }
            val catProbMap = HashMap<String, Float>()
            val bestSubMap = HashMap<String, String>()
            val bestSubProbMap = HashMap<String, Float>()
            for (c in 0 until cDim) {
                val cat = cats[c]
                if (cat.isEmpty() || cat == REJECT_CAT) continue
                if (allowed != null && cat !in allowed) continue
                val p = probs[c]
                catProbMap[cat] = (catProbMap[cat] ?: 0f) + p
                if (p > (bestSubProbMap[cat] ?: -1f)) {
                    bestSubProbMap[cat] = p
                    bestSubMap[cat] = subs[c]
                }
            }

            val bestEntry = catProbMap.maxByOrNull { it.value } ?: return null
            if (bestEntry.value < MIN_CAT_PROB) return null
            val bestCat = bestEntry.key
            val candSub = bestSubMap[bestCat].orEmpty()
            val candSubP = bestSubProbMap[bestCat] ?: 0f
            val validSubs = validSubsByCat[bestCat].orEmpty()
            val sub = if (predictSub && candSub.isNotEmpty() && candSub in validSubs &&
                (candSubP >= MIN_SUB_PROB || candSubP >= MIN_SUB_RATIO * bestEntry.value)
            ) {
                candSub
            } else {
                ""
            }
            return HeadSelection(
                category = bestCat,
                categoryProb = bestEntry.value,
                subCategory = sub,
                subProb = if (sub.isNotEmpty()) candSubP else 0f,
            )
        }

        @Volatile
        private var instance: PresetHeadClassifier? = null

        fun get(ctx: Context): PresetHeadClassifier =
            (instance ?: synchronized(this) {
                instance ?: PresetHeadClassifier().also { instance = it }
            }).also { it.ensureLoaded(ctx) }
    }
}
