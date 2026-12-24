package com.kelsuita.starroad.auto.vector

import android.content.Context
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import kotlin.math.ln
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CategoryPrediction(
    val bigName: String,
    val smallName: String = "",
    val score: Float,
    val fromPresetHead: Boolean = false,
    val matchedBigId: Long = 0L,
    val matchedSmallId: Long = 0L,
)

object CategoryVectorEngine {
    suspend fun predict(
        context: Context,
        database: StarroadDatabase,
        rawText: String,
        detailType: Int,
        bigCategories: List<CategoryBigEntity>,
        smallCategories: List<CategorySmallEntity>,
    ): CategoryPrediction? = withContext(Dispatchers.IO) {
        if (!VectorConfig.isEnabled(context)) return@withContext null
        if (detailType != 0 && detailType != 1) return@withContext null
        val core = TextNormalizer.clean(rawText)
        if (!TextNormalizer.isUsable(core)) return@withContext null

        val embedder = BgeEmbedder.get(context)
        val q = embedder.embedSync(core) ?: return@withContext null
        val predictSub = VectorConfig.predictSubEnabled(context)

        // Priority 1: User local learned samples (KNN)
        val samples = database.categoryVectorDao().listByType(detailType, VectorConfig.MODEL_VERSION)
        if (samples.isNotEmpty()) {
            data class Scored(val sample: CategoryVectorEntity, val sim: Float, val weighted: Float)
            val scored = samples.mapNotNull { s ->
                val vec = VectorCodec.decodeF16(s.vector)
                val sim = VectorCodec.dot(q, vec)
                if (sim < VectorConfig.LOW_THRESHOLD) null
                else {
                    val hitBoost = 1f + 0.06f * ln((s.hitCount + 1).toDouble()).toFloat()
                    Scored(s, sim, sim * s.weight.toFloat() * hitBoost)
                }
            }.sortedByDescending { it.weighted }.take(VectorConfig.TOP_K)

            if (scored.isNotEmpty()) {
                val top = scored.first()
                if (top.sim >= VectorConfig.HIGH_THRESHOLD || scored.size >= 2) {
                    val catScores = HashMap<String, Float>()
                    val subScores = HashMap<Pair<String, String>, Float>()
                    for (sc in scored) {
                        catScores[sc.sample.category] = (catScores[sc.sample.category] ?: 0f) + sc.weighted
                        if (sc.sample.subCategory.isNotEmpty()) {
                            val key = sc.sample.category to sc.sample.subCategory
                            subScores[key] = (subScores[key] ?: 0f) + sc.weighted
                        }
                    }
                    val bestCat = catScores.maxByOrNull { it.value }?.key
                    if (!bestCat.isNullOrEmpty()) {
                        val bestSub = if (predictSub) {
                            subScores.filterKeys { it.first == bestCat }.maxByOrNull { it.value }?.key?.second.orEmpty()
                        } else {
                            ""
                        }
                        val resolved = resolveIds(
                            CategoryPrediction(bestCat, bestSub, top.sim, fromPresetHead = false),
                            detailType,
                            bigCategories,
                            smallCategories,
                        )
                        if (resolved.matchedBigId > 0L) {
                            database.categoryVectorDao().recordHit(top.sample.id, System.currentTimeMillis())
                            return@withContext resolved
                        }
                    }
                }
            }
        }

        // Priority 2: Pre-trained Tally MLP head (preset_head_v1.bin)
        val preset = PresetHeadClassifier.get(context).predict(q, detailType, predictSub)
        if (preset != null) {
            return@withContext resolveIds(preset, detailType, bigCategories, smallCategories)
        }
        null
    }

    suspend fun learnSample(
        context: Context,
        database: StarroadDatabase,
        rawText: String,
        detailType: Int,
        bigName: String,
        smallName: String,
        source: Int,
        detailId: Long = 0L,
    ): Boolean = withContext(Dispatchers.IO) {
        if (detailType != 0 && detailType != 1) return@withContext false
        if (bigName.isBlank()) return@withContext false
        val core = TextNormalizer.clean(rawText)
        if (!TextNormalizer.isUsable(core)) return@withContext false
        val vec = BgeEmbedder.get(context).embedSync(core) ?: return@withContext false
        val weight = when (source) {
            CategoryVectorEntity.SOURCE_A11Y_STRONG, CategoryVectorEntity.SOURCE_MANUAL_FIX -> 1.15
            CategoryVectorEntity.SOURCE_LOCAL_TX -> 0.90
            CategoryVectorEntity.SOURCE_BACKGROUND -> 0.65
            else -> 0.80
        }
        val entity = CategoryVectorEntity(
            textHash = TextNormalizer.sha1(core),
            rawText = rawText.take(256),
            coreText = core,
            type = detailType,
            category = bigName.trim(),
            subCategory = smallName.trim(),
            vector = VectorCodec.encodeF16(vec),
            weight = weight,
            source = source,
            detailId = detailId,
            modelVersion = VectorConfig.MODEL_VERSION,
            createdAt = System.currentTimeMillis(),
        )
        database.categoryVectorDao().upsert(entity)
        VectorConfig.setLastLearnTime(context, System.currentTimeMillis())
        true
    }

    suspend fun batchLearnFromHistory(
        context: Context,
        database: StarroadDatabase,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        val embedder = BgeEmbedder.get(context)
        if (!embedder.ensureLoaded()) return@withContext 0
        val details = database.detailDao().getAllActive()
            .filter { (it.detailType == 0 || it.detailType == 1) && (!it.remark.isNullOrBlank() || !it.shopName.isNullOrBlank()) }
        val bigs = database.categoryDao().getAllBig().associateBy { it.id }
        val smalls = database.categoryDao().getAllSmall().associateBy { it.id }
        val total = details.size
        var learned = 0
        val seen = HashSet<String>()
        details.forEachIndexed { idx, d ->
            val raw = listOfNotNull(d.shopName?.takeIf { it.isNotBlank() }, d.remark?.takeIf { it.isNotBlank() }).joinToString(" ")
            val core = TextNormalizer.clean(raw)
            val bigName = bigs[d.bigTypeId]?.name ?: d.bigTypeName.orEmpty()
            val smallName = smalls[d.smallTypeId]?.name ?: d.smallTypeName.orEmpty()
            val dedupKey = "${d.detailType}|$core|$bigName|$smallName"
            if (TextNormalizer.isUsable(core) && bigName.isNotBlank() && seen.add(dedupKey)) {
                val vec = embedder.embedSync(core)
                if (vec != null) {
                    database.categoryVectorDao().upsert(
                        CategoryVectorEntity(
                            textHash = TextNormalizer.sha1(core),
                            rawText = raw.take(256),
                            coreText = core,
                            type = d.detailType,
                            category = bigName,
                            subCategory = smallName,
                            vector = VectorCodec.encodeF16(vec),
                            weight = 0.90,
                            source = CategoryVectorEntity.SOURCE_LOCAL_TX,
                            detailId = d.id,
                            modelVersion = VectorConfig.MODEL_VERSION,
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                    learned++
                }
            }
            if ((idx + 1) % 10 == 0 || idx == total - 1) {
                onProgress(idx + 1, total)
            }
        }
        VectorConfig.setLastLearnTime(context, System.currentTimeMillis())
        learned
    }

    private fun resolveIds(
        pred: CategoryPrediction,
        detailType: Int,
        bigCategories: List<CategoryBigEntity>,
        smallCategories: List<CategorySmallEntity>,
    ): CategoryPrediction {
        val typedBigs = bigCategories.filter { it.isDeleted == 0 && it.detailType == detailType }
        val typedSmalls = smallCategories.filter { it.isDeleted == 0 && it.detailType == detailType }
        val smallMatch = if (pred.smallName.isNotBlank()) {
            typedSmalls.firstOrNull { it.name == pred.smallName }
                ?: typedSmalls.firstOrNull { it.name.contains(pred.smallName) || pred.smallName.contains(it.name) }
        } else {
            null
        }
        if (smallMatch != null) {
            val parentBig = typedBigs.firstOrNull { it.id == smallMatch.bigTypeId }
            return pred.copy(
                bigName = parentBig?.name ?: pred.bigName,
                smallName = smallMatch.name,
                matchedBigId = smallMatch.bigTypeId,
                matchedSmallId = smallMatch.id,
            )
        }
        val bigMatch = typedBigs.firstOrNull { it.name == pred.bigName }
            ?: typedBigs.firstOrNull { it.name.contains(pred.bigName) || pred.bigName.contains(it.name) }
        if (bigMatch != null) {
            val firstSmall = typedSmalls.firstOrNull { it.bigTypeId == bigMatch.id }
            return pred.copy(
                bigName = bigMatch.name,
                smallName = firstSmall?.name.orEmpty(),
                matchedBigId = bigMatch.id,
                matchedSmallId = firstSmall?.id ?: 0L,
            )
        }
        return pred
    }
}
