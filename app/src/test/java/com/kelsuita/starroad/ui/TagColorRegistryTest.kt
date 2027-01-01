package com.kelsuita.starroad.ui

import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.TagEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TagColorRegistryTest {
    private val customGreen = 0xFF00897B.toInt()
    private val customOrange = 0xFFFB8C00.toInt()

    @Test
    fun splitsChineseCommaLchTagsAndResolvesColorsByBookAndName() {
        val registry = TagColorRegistry(
            listOf(
                TagEntity(id = 10L, bookId = 1L, name = "美团", color = 3),
                TagEntity(id = 11L, bookId = 1L, name = "炒饭", color = customOrange),
                TagEntity(id = 20L, bookId = 2L, name = "美团", color = 5),
            ),
        )
        // Mirrors an already-imported LCH row with Chinese fullwidth comma and no tagIds
        val imported = DetailEntity(
            id = 1L,
            bookId = 1L,
            timeMs = 1_700_000_000_000L,
            detailType = 0,
            amountCents = 2550L,
            tagId = 0L,
            tagName = "美团，炒饭",
            tagIds = null,
        )

        val pills = registry.resolveForDetail(imported)
        assertEquals(
            listOf(
                ResolvedTagPill(name = "美团", colorValue = 3),
                ResolvedTagPill(name = "炒饭", colorValue = customOrange),
            ),
            pills,
        )
    }

    @Test
    fun resolvesByTagIdsAndReflectsRenamedTagAndCustomColor() {
        val registry = TagColorRegistry(
            listOf(
                TagEntity(id = 10L, bookId = 1L, name = "美团外卖", color = customGreen),
                TagEntity(id = 11L, bookId = 1L, name = "炒饭", color = 2),
            ),
        )
        val detail = DetailEntity(
            id = 2L,
            bookId = 1L,
            timeMs = 1_700_000_000_000L,
            detailType = 0,
            amountCents = 10000L,
            tagId = 10L,
            tagName = "美团,炒饭",
            tagIds = "10,11",
        )

        val pills = registry.resolveForDetail(detail)
        assertEquals(
            listOf(
                ResolvedTagPill(name = "美团外卖", colorValue = customGreen),
                ResolvedTagPill(name = "炒饭", colorValue = 2),
            ),
            pills,
        )
    }

    @Test
    fun prefersActiveTagOverDeletedAndFallsBackToPrimaryForUnknownTag() {
        val registry = TagColorRegistry(
            listOf(
                TagEntity(id = 1L, bookId = 1L, name = "差旅", color = 2, isDeleted = 1),
                TagEntity(id = 2L, bookId = 1L, name = "差旅", color = 6, isDeleted = 0),
                TagEntity(id = 3L, bookId = 1L, name = "旧标签", color = 4, isDeleted = 1),
            ),
        )
        val detail = DetailEntity(
            id = 3L,
            bookId = 1L,
            timeMs = 1_700_000_000_000L,
            detailType = 0,
            amountCents = 5000L,
            tagName = "差旅、旧标签，未知标签",
        )

        val pills = registry.resolveForDetail(detail)
        assertEquals(
            listOf(
                ResolvedTagPill(name = "差旅", colorValue = 6),
                ResolvedTagPill(name = "旧标签", colorValue = 4),
                ResolvedTagPill(name = "未知标签", colorValue = 0),
            ),
            pills,
        )
    }

    @Test
    fun preservesTagNamesContainingSpacesWithoutSplitting() {
        val registry = TagColorRegistry(
            listOf(
                TagEntity(id = 30L, bookId = 1L, name = "Coffee Shop", color = customGreen),
                TagEntity(id = 31L, bookId = 1L, name = "2026 旅游", color = 4),
            ),
        )
        val byNameOnly = DetailEntity(
            id = 4L,
            bookId = 1L,
            timeMs = 1_700_000_000_000L,
            detailType = 0,
            amountCents = 4200L,
            tagName = "Coffee Shop， 2026 旅游",
        )
        assertEquals(
            listOf(
                ResolvedTagPill(name = "Coffee Shop", colorValue = customGreen),
                ResolvedTagPill(name = "2026 旅游", colorValue = 4),
            ),
            registry.resolveForDetail(byNameOnly),
        )

        val byExplicitIds = DetailEntity(
            id = 5L,
            bookId = 1L,
            timeMs = 1_700_000_000_000L,
            detailType = 0,
            amountCents = 4200L,
            tagId = 30L,
            tagName = "Coffee Shop",
            tagIds = "30",
        )
        assertEquals(
            listOf(ResolvedTagPill(name = "Coffee Shop", colorValue = customGreen)),
            registry.resolveForDetail(byExplicitIds),
        )
    }
}
