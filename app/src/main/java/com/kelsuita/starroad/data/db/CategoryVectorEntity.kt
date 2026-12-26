package com.kelsuita.starroad.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "category_vectors",
    indices = [
        Index(value = ["type", "category", "sub_category"]),
        Index(value = ["text_hash", "type", "category", "sub_category"], unique = true),
        Index(value = ["detail_id"]),
        Index(value = ["model_version"]),
    ],
)
data class CategoryVectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "text_hash") val textHash: String,
    @ColumnInfo(name = "raw_text") val rawText: String,
    @ColumnInfo(name = "core_text") val coreText: String,
    @ColumnInfo(name = "type") val type: Int,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "sub_category") val subCategory: String = "",
    @ColumnInfo(name = "vector") val vector: ByteArray,
    @ColumnInfo(name = "weight") val weight: Double = 0.8,
    @ColumnInfo(name = "hit_count") val hitCount: Int = 0,
    @ColumnInfo(name = "source") val source: Int = SOURCE_A11Y_WEAK,
    @ColumnInfo(name = "detail_id") val detailId: Long = 0L,
    @ColumnInfo(name = "model_version") val modelVersion: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "last_hit_at") val lastHitAt: Long = 0L,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CategoryVectorEntity) return false
        return id == other.id &&
            textHash == other.textHash &&
            type == other.type &&
            category == other.category &&
            subCategory == other.subCategory
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + textHash.hashCode()
        result = 31 * result + type
        result = 31 * result + category.hashCode()
        result = 31 * result + subCategory.hashCode()
        return result
    }

    companion object {
        const val SOURCE_A11Y_STRONG = 0
        const val SOURCE_A11Y_WEAK = 1
        const val SOURCE_IMPORT = 2
        const val SOURCE_LOCAL_TX = 3
        const val SOURCE_MANUAL_FIX = 4
        const val SOURCE_BACKGROUND = 5
    }
}

@Dao
interface CategoryVectorDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CategoryVectorEntity): Long

    @Query("SELECT * FROM category_vectors WHERE type = :type AND model_version = :modelVersion")
    suspend fun listByType(type: Int, modelVersion: String): List<CategoryVectorEntity>

    @Query("SELECT * FROM category_vectors ORDER BY last_hit_at DESC, created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<CategoryVectorEntity>>

    @Query("SELECT COUNT(*) FROM category_vectors WHERE model_version = :modelVersion")
    fun observeCount(modelVersion: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM category_vectors WHERE model_version = :modelVersion")
    suspend fun count(modelVersion: String): Int

    @Query("UPDATE category_vectors SET hit_count = hit_count + 1, last_hit_at = :nowMs WHERE id = :id")
    suspend fun recordHit(id: Long, nowMs: Long)

    @Query("DELETE FROM category_vectors WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM category_vectors WHERE model_version != :modelVersion")
    suspend fun deleteStale(modelVersion: String)

    @Query("DELETE FROM category_vectors WHERE model_version = :modelVersion AND text_hash = :hash AND type = :type AND NOT (category = :keepCategory AND sub_category = :keepSubCategory)")
    suspend fun deleteConflictingByHash(
        hash: String,
        type: Int,
        modelVersion: String,
        keepCategory: String,
        keepSubCategory: String,
    )

    @Query("SELECT * FROM category_vectors WHERE model_version = :modelVersion AND text_hash = :hash AND type = :type AND category = :category AND sub_category = :subCategory LIMIT 1")
    suspend fun find(
        modelVersion: String,
        hash: String,
        type: Int,
        category: String,
        subCategory: String,
    ): CategoryVectorEntity?

    @Query("UPDATE category_vectors SET weight = :weight, source = :source, hit_count = CASE WHEN hit_count < :minHits THEN :minHits ELSE hit_count END, last_hit_at = :nowMs WHERE id = :id")
    suspend fun boostStrongCorrection(id: Long, weight: Double, source: Int, minHits: Int, nowMs: Long)

    @Query("DELETE FROM category_vectors WHERE detail_id = :detailId AND detail_id > 0 AND text_hash != :hash")
    suspend fun deleteOtherByDetailId(detailId: Long, hash: String)

    @Query("SELECT id FROM category_vectors WHERE model_version = :modelVersion ORDER BY hit_count ASC, last_hit_at ASC, created_at ASC LIMIT :limit")
    suspend fun findEvictable(modelVersion: String, limit: Int): List<Long>

    @Query("DELETE FROM category_vectors WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM category_vectors WHERE model_version = :modelVersion AND text_hash = :hash AND type = :type")
    suspend fun deleteByHashAndType(hash: String, type: Int, modelVersion: String)

    @Query("DELETE FROM category_vectors")
    suspend fun deleteAll()
}
