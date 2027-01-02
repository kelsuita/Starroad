package com.kelsuita.starroad.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.DetailEntity

internal data class ResolvedCategoryIcon(
    val icon: String?,
    val tint: Int,
)

/**
 * Reactive registry of all categories (active and soft-deleted across books) so detail rows
 * everywhere can render custom imported/local category icons and configured tints without every
 * screen manually threading category maps.
 */
internal class CategoryIconRegistry(
    allBigs: List<CategoryBigEntity>,
    allSmalls: List<CategorySmallEntity>,
) {
    private val bigById: Map<Long, CategoryBigEntity> = allBigs.associateBy { it.id }
    private val smallById: Map<Long, CategorySmallEntity> = allSmalls.associateBy { it.id }

    private val smallByBookTypeName: Map<Triple<Long, Int, String>, CategorySmallEntity> = buildMap {
        allSmalls.sortedBy { it.isDeleted }.forEach { sm ->
            val key = Triple(sm.bookId, sm.detailType, sm.name)
            if (key !in this) put(key, sm)
        }
    }
    private val smallByTypeName: Map<Pair<Int, String>, CategorySmallEntity> = buildMap {
        allSmalls.sortedBy { it.isDeleted }.forEach { sm ->
            val key = sm.detailType to sm.name
            if (key !in this) put(key, sm)
        }
    }
    private val bigByBookTypeName: Map<Triple<Long, Int, String>, CategoryBigEntity> = buildMap {
        allBigs.sortedBy { it.isDeleted }.forEach { bg ->
            val key = Triple(bg.bookId, bg.detailType, bg.name)
            if (key !in this) put(key, bg)
        }
    }
    private val bigByTypeName: Map<Pair<Int, String>, CategoryBigEntity> = buildMap {
        allBigs.sortedBy { it.isDeleted }.forEach { bg ->
            val key = bg.detailType to bg.name
            if (key !in this) put(key, bg)
        }
    }

    fun resolveForDetail(detail: DetailEntity): ResolvedCategoryIcon {
        val sm = (if (detail.smallTypeId > 0L) smallById[detail.smallTypeId] else null)
            ?: detail.smallTypeName?.takeIf { it.isNotBlank() }?.let { name ->
                smallByBookTypeName[Triple(detail.bookId, detail.detailType, name)]
                    ?: smallByTypeName[detail.detailType to name]
            }
        val bg = (if (detail.bigTypeId > 0L) bigById[detail.bigTypeId] else null)
            ?: sm?.bigTypeId?.takeIf { it > 0L }?.let { bigById[it] }
            ?: detail.bigTypeName?.takeIf { it.isNotBlank() }?.let { name ->
                bigByBookTypeName[Triple(detail.bookId, detail.detailType, name)]
                    ?: bigByTypeName[detail.detailType to name]
            }
        val icon = sm?.icon?.takeIf { it.isNotBlank() }
            ?: bg?.icon?.takeIf { it.isNotBlank() }
        val tint = sm?.tint?.takeIf { it != 0 }
            ?: bg?.tint?.takeIf { it != 0 }
            ?: 0
        return ResolvedCategoryIcon(icon = icon, tint = tint)
    }
}

internal val LocalCategoryIconRegistry = staticCompositionLocalOf {
    CategoryIconRegistry(emptyList(), emptyList())
}
