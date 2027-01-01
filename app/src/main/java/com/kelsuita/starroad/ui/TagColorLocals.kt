package com.kelsuita.starroad.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.domain.TagCodec

internal data class ResolvedTagPill(
    val name: String,
    val colorValue: Int,
)

/**
 * Reactive registry of all tags (active and soft-deleted across books) so detail rows everywhere
 * can display each tag's configured [TagEntity.color] without every screen wiring a separate map.
 */
internal class TagColorRegistry(allTags: List<TagEntity>) {
    private val byId: Map<Long, TagEntity> = allTags.associateBy { it.id }
    private val byBookAndName: Map<Pair<Long, String>, TagEntity> = buildMap {
        allTags.sortedBy { it.isDeleted }.forEach { tag ->
            val key = tag.bookId to tag.name
            if (key !in this) put(key, tag)
        }
    }
    private val byName: Map<String, TagEntity> = buildMap {
        allTags.sortedBy { it.isDeleted }.forEach { tag ->
            if (tag.name !in this) put(tag.name, tag)
        }
    }

    fun resolveForDetail(detail: DetailEntity): List<ResolvedTagPill> {
        val idTags = TagCodec.detailTagIds(detail).mapNotNull { byId[it] }
        if (!detail.tagIds.isNullOrBlank() && idTags.isNotEmpty()) {
            return idTags.distinctBy { it.name }.map { ResolvedTagPill(it.name, it.color) }
        }
        val splitNames = TagCodec.splitTagNames(detail.tagName).distinct()
        if (idTags.isNotEmpty() && idTags.size >= splitNames.size) {
            return idTags.distinctBy { it.name }.map { ResolvedTagPill(it.name, it.color) }
        }
        if (splitNames.isNotEmpty()) {
            val idByName = idTags.associateBy { it.name }
            return splitNames.map { name ->
                val matched = idByName[name]
                    ?: byBookAndName[detail.bookId to name]
                    ?: byName[name]
                ResolvedTagPill(name = name, colorValue = matched?.color ?: 0)
            }
        }
        return idTags.distinctBy { it.name }.map { ResolvedTagPill(it.name, it.color) }
    }
}

internal val LocalTagColorRegistry = staticCompositionLocalOf { TagColorRegistry(emptyList()) }
