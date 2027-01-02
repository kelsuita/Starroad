package com.kelsuita.starroad.auto.vector

import android.content.Context
import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class CategoryPrediction(
    val bigName: String,
    val smallName: String = "",
    val score: Float,
    val fromPresetHead: Boolean = false,
    val matchedBigId: Long = 0L,
    val matchedSmallId: Long = 0L,
    val rawSim: Float = 0f,
    val subScore: Float = 0f,
)

object CategoryVectorEngine {
    private const val PLACEHOLDER = "自定义"
    private val recentLearn = HashMap<String, Long>()
    private val recentLock = Any()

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
        if (!embedder.isReady) {
            embedder.warmUpAsync()
            return@withContext null
        }
        val q = embedder.embedWithTimeout(core, VectorConfig.PREDICT_TIMEOUT_MS) ?: return@withContext null
        val predictSub = VectorConfig.predictSubEnabled(context)

        val typedBigs = bigCategories.filter {
            it.isDeleted == 0 && it.detailType == detailType && it.name.isNotBlank() && it.name != PLACEHOLDER
        }
        val typedSmalls = smallCategories.filter {
            it.isDeleted == 0 && it.detailType == detailType && it.name.isNotBlank()
        }
        val validCats = typedBigs.map { it.name }.distinct()
        val validSubsByCat: Map<String, Set<String>> = typedBigs.associate { big ->
            big.name to typedSmalls.filter { it.bigTypeId == big.id }.map { it.name }.distinct().toSet()
        }

        // Priority 1: user's local learned samples (always first)
        val samples = database.categoryVectorDao().listByType(detailType, VectorConfig.MODEL_VERSION)
        if (samples.isNotEmpty()) {
            val inputs = samples.map { s ->
                val vec = VectorCodec.decodeF16(s.vector)
                val sim = VectorCodec.dot(q, vec).coerceAtLeast(0f)
                SampleScoreInput(
                    id = s.id,
                    category = s.category,
                    subCategory = s.subCategory,
                    sim = sim,
                    weight = s.weight,
                    hitCount = s.hitCount,
                )
            }
            val decision = CategoryDecision.decide(inputs, validCats, validSubsByCat, predictSub)
            if (decision != null) {
                val resolved = resolveIds(
                    CategoryPrediction(
                        bigName = decision.category,
                        smallName = decision.subCategory,
                        score = decision.score,
                        fromPresetHead = false,
                        rawSim = decision.rawSim,
                        subScore = decision.subScore,
                    ),
                    typedBigs,
                    typedSmalls,
                )
                if (resolved != null) {
                    if (decision.hitSampleId > 0L) {
                        database.categoryVectorDao().recordHit(decision.hitSampleId, System.currentTimeMillis())
                    }
                    return@withContext resolved
                }
            }
        }

        // Priority 2: pre-trained Tally MLP head (preset_head_v1.bin), skipped for broad noise terms
        if (VectorConfig.isPresetSeedEnabled(context) && !CategoryDecision.isBroadNoiseForPreset(core)) {
            val preset = PresetHeadClassifier.get(context).predict(
                q = q,
                type = detailType,
                predictSub = predictSub,
                validCats = validCats.toSet(),
                validSubsByCat = validSubsByCat,
            )
            if (preset != null) {
                return@withContext resolveIds(preset, typedBigs, typedSmalls)
            }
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
        val big = bigName.trim()
        if (big.isBlank()) return@withContext false
        val small = smallName.trim()
        val core = TextNormalizer.clean(rawText)
        if (!TextNormalizer.isUsable(core)) return@withContext false
        val hash = TextNormalizer.sha1(core)
        val now = System.currentTimeMillis()

        // Same-text learning dedup window (manual corrections bypass it).
        val recentKey = "$detailType|$hash"
        if (source != CategoryVectorEntity.SOURCE_MANUAL_FIX && isRecentDuplicate(recentKey, now)) {
            return@withContext true
        }

        val dao = database.categoryVectorDao()

        if (source == CategoryVectorEntity.SOURCE_MANUAL_FIX) {
            val weight = VectorConfig.MANUAL_FIX_WEIGHT
            val exist = dao.find(VectorConfig.MODEL_VERSION, hash, detailType, big, small)
            // Compute embedding before deleting anything, so a failed embed never drops old samples.
            val vec = if (exist == null) {
                BgeEmbedder.get(context).embedSync(core) ?: return@withContext false
            } else {
                null
            }
            if (detailId > 0L) dao.deleteOtherByDetailId(detailId, hash)
            // Strong correction: remove conflicting rows for the same text hash, then boost/insert.
            dao.deleteConflictingByHash(hash, detailType, VectorConfig.MODEL_VERSION, big, small)
            if (exist != null) {
                dao.boostStrongCorrection(exist.id, weight, source, 3, now)
            } else {
                dao.upsert(
                    CategoryVectorEntity(
                        textHash = hash,
                        rawText = rawText.take(256),
                        coreText = core,
                        type = detailType,
                        category = big,
                        subCategory = small,
                        vector = VectorCodec.encodeF16(vec!!),
                        weight = weight,
                        hitCount = 3,
                        source = source,
                        detailId = detailId,
                        modelVersion = VectorConfig.MODEL_VERSION,
                        createdAt = now,
                        lastHitAt = now,
                    ),
                )
            }
            markRecent(recentKey, now)
            VectorConfig.setLastLearnTime(context, now)
            trimSamples(database)
            return@withContext true
        }

        val vec = BgeEmbedder.get(context).embedSync(core) ?: return@withContext false
        if (detailId > 0L) dao.deleteOtherByDetailId(detailId, hash)
        val weight = when (source) {
            CategoryVectorEntity.SOURCE_A11Y_STRONG -> 1.15
            CategoryVectorEntity.SOURCE_LOCAL_TX -> 0.90
            CategoryVectorEntity.SOURCE_BACKGROUND -> 0.65
            else -> 0.80
        }
        val existing = dao.find(VectorConfig.MODEL_VERSION, hash, detailType, big, small)
        if (existing != null) {
            dao.upsert(
                existing.copy(
                    rawText = rawText.take(256),
                    coreText = core,
                    vector = VectorCodec.encodeF16(vec),
                    weight = weight,
                    source = source,
                    detailId = if (detailId > 0L) detailId else existing.detailId,
                    modelVersion = VectorConfig.MODEL_VERSION,
                ),
            )
        } else {
            dao.upsert(
                CategoryVectorEntity(
                    textHash = hash,
                    rawText = rawText.take(256),
                    coreText = core,
                    type = detailType,
                    category = big,
                    subCategory = small,
                    vector = VectorCodec.encodeF16(vec),
                    weight = weight,
                    source = source,
                    detailId = detailId,
                    modelVersion = VectorConfig.MODEL_VERSION,
                    createdAt = now,
                ),
            )
        }
        markRecent(recentKey, now)
        VectorConfig.setLastLearnTime(context, now)
        trimSamples(database)
        true
    }

    private fun isRecentDuplicate(key: String, now: Long): Boolean = synchronized(recentLock) {
        val last = recentLearn[key]
        last != null && now - last < VectorConfig.LEARN_DEDUP_WINDOW_MS
    }

    private fun markRecent(key: String, now: Long) {
        synchronized(recentLock) {
            recentLearn[key] = now
            if (recentLearn.size > 500) {
                val cutoff = now - VectorConfig.LEARN_DEDUP_WINDOW_MS
                recentLearn.entries.removeIf { it.value < cutoff }
            }
        }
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
        val seen = HashSet<String>()
        val candidates = ArrayList<CategoryVectorEntity>()
        val now = System.currentTimeMillis()
        details.forEachIndexed { idx, d ->
            ensureActive()
            val raw = listOfNotNull(d.shopName?.takeIf { it.isNotBlank() }, d.remark?.takeIf { it.isNotBlank() }).joinToString(" ")
            val core = TextNormalizer.clean(raw)
            val bigName = bigs[d.bigTypeId]?.name ?: d.bigTypeName.orEmpty()
            val smallName = smalls[d.smallTypeId]?.name ?: d.smallTypeName.orEmpty()
            val dedupKey = "${d.detailType}|$core|$bigName|$smallName"
            if (TextNormalizer.isUsable(core) && bigName.isNotBlank() && seen.add(dedupKey)) {
                val vec = embedder.embedSync(core)
                if (vec != null) {
                    candidates += CategoryVectorEntity(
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
                        createdAt = now,
                    )
                }
            }
            if ((idx + 1) % 10 == 0 || idx == total - 1) {
                onProgress(idx + 1, total)
            }
        }
        var learned = 0
        if (candidates.isNotEmpty()) {
            database.withTransaction {
                val dao = database.categoryVectorDao()
                for (entity in candidates) {
                    val existing = dao.find(
                        modelVersion = entity.modelVersion,
                        hash = entity.textHash,
                        type = entity.type,
                        category = entity.category,
                        subCategory = entity.subCategory,
                    )
                    if (existing != null) {
                        if (existing.source == CategoryVectorEntity.SOURCE_MANUAL_FIX || existing.weight >= entity.weight) {
                            continue
                        }
                        dao.upsert(
                            entity.copy(
                                id = existing.id,
                                weight = maxOf(existing.weight, entity.weight),
                                hitCount = existing.hitCount,
                                lastHitAt = existing.lastHitAt,
                            ),
                        )
                    } else {
                        dao.upsert(entity)
                    }
                    learned++
                }
            }
        }
        VectorConfig.setLastLearnTime(context, System.currentTimeMillis())
        trimSamples(database)
        learned
    }

    private suspend fun trimSamples(database: StarroadDatabase) {
        val dao = database.categoryVectorDao()
        var total = dao.count(VectorConfig.MODEL_VERSION)
        var guard = 0
        while (total > VectorConfig.MAX_SAMPLES && guard < 20) {
            val need = minOf(total - VectorConfig.MAX_SAMPLES, 500)
            val ids = dao.findEvictable(VectorConfig.MODEL_VERSION, need)
            if (ids.isEmpty()) break
            dao.deleteByIds(ids)
            total -= ids.size
            guard++
        }
    }

    private fun resolveIds(
        pred: CategoryPrediction,
        typedBigs: List<CategoryBigEntity>,
        typedSmalls: List<CategorySmallEntity>,
    ): CategoryPrediction? {
        val bigMatch = typedBigs.firstOrNull { it.name == pred.bigName }
            ?: typedBigs.firstOrNull { it.name.contains(pred.bigName) || pred.bigName.contains(it.name) }
            ?: return null
        val subsUnderBig = typedSmalls.filter { it.bigTypeId == bigMatch.id }
        val smallMatch = if (pred.smallName.isNotBlank()) {
            subsUnderBig.firstOrNull { it.name == pred.smallName }
                ?: subsUnderBig.firstOrNull { it.name.contains(pred.smallName) || pred.smallName.contains(it.name) }
        } else {
            null
        }
        if (smallMatch != null) {
            return pred.copy(
                bigName = bigMatch.name,
                smallName = smallMatch.name,
                matchedBigId = bigMatch.id,
                matchedSmallId = smallMatch.id,
            )
        }
        val firstSmall = subsUnderBig.firstOrNull()
        return pred.copy(
            bigName = bigMatch.name,
            smallName = firstSmall?.name.orEmpty(),
            matchedBigId = bigMatch.id,
            matchedSmallId = firstSmall?.id ?: 0L,
        )
    }
}
