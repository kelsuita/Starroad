package com.kelsuita.starroad.sync

import com.kelsuita.starroad.data.ImageStorageCleaner
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.DetailEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LchImageImportAndStorageTest {
    @Test
    fun encodesUtf8WebDavFolderPathSegmentsProperly() {
        assertEquals(
            "%E5%B0%8F%E6%98%9F%E8%AE%B0%E8%B4%A6%E5%A4%87%E4%BB%BD/%E8%B4%A6%E5%8D%95%E5%9B%BE%E7%89%87/",
            encodeWebDavPathSegments("小星记账备份/账单图片/"),
        )
        assertEquals("Starroad/", encodeWebDavPathSegments("Starroad/"))
        assertEquals("/dav/My%20Backup/img.jpg", encodeWebDavPathSegments("/dav/My Backup/img.jpg"))
    }

    @Test
    fun storageCleanerRetainsBookCoversBudgetIconsAndRecycleBinDetailImages() {
        val refs = ImageStorageCleaner.collectReferencedPaths(
            appConfigs = listOf(AppConfigEntity("book_cover_1", "covers/book_1.jpg")),
            details = listOf(
                DetailEntity(
                    id = 1L,
                    bookId = 1L,
                    timeMs = 1_700_000_000_000L,
                    detailType = 0,
                    amountCents = 100L,
                    isDeleted = 1,
                    img = "bill_images/recycle_photo.jpg",
                ),
            ),
            books = listOf(
                BookEntity(id = 2L, name = "副账本", icon = "20260611_171507.jpg"),
            ),
            budgetItems = listOf(
                BudgetItemEntity(id = 5L, bookId = 1L, name = "餐饮预算", icon = "budget_custom.png"),
                BudgetItemEntity(id = 6L, bookId = 1L, name = "总预算", icon = "iw7c_155"),
            ),
        )

        assertTrue("covers/book_1.jpg" in refs)
        assertTrue("covers/20260611_171507.jpg" in refs)
        assertTrue("budget_icons/budget_custom.png" in refs)
        assertTrue("bill_images/recycle_photo.jpg" in refs)
        assertFalse(refs.any { it.contains("iw7c_155") })

        val orphans = ImageStorageCleaner.findOrphanRelativePaths(
            existingRelPaths = listOf(
                "covers/20260611_171507.jpg",
                "budget_icons/budget_custom.png",
                "budget_icons/stale_unused.png",
                "bill_images/recycle_photo.jpg",
            ),
            referencedRelPaths = refs,
        )
        assertEquals(listOf("budget_icons/stale_unused.png"), orphans)
    }
}
