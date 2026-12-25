package com.kelsuita.starroad

import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.ui.CategoryIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryCatalogAndIconsTest {
    @Test
    fun defaultCategoriesMatchXiaoxingCatalogCounts() {
        val (bigs, smalls) = DatabaseSeeder.defaultCategoriesForBook(bookId = 1L)
        assertEquals(14, bigs.size)
        assertEquals(168, smalls.size)

        assertEquals(10, bigs.count { it.detailType == 0 })
        assertEquals(136, smalls.count { it.detailType == 0 })

        assertEquals(1, bigs.count { it.detailType == 1 })
        assertEquals(21, smalls.count { it.detailType == 1 })

        assertEquals(1, bigs.count { it.detailType == 2 })
        assertEquals(4, smalls.count { it.detailType == 2 })

        assertEquals(1, bigs.count { it.detailType == 3 })
        assertEquals(4, smalls.count { it.detailType == 3 })

        assertEquals(1, bigs.count { it.detailType == 4 && it.isSystem == 1 })
        assertEquals(3, smalls.count { it.detailType == 4 && it.isSystem == 1 })

        // Unique IDs across big and small categories
        assertEquals(bigs.size, bigs.map { it.id }.toSet().size)
        assertEquals(smalls.size, smalls.map { it.id }.toSet().size)
    }

    @Test
    fun categoryIconsCoverAllSeededCategoriesAndKeywords() {
        val (bigs, smalls) = DatabaseSeeder.defaultCategoriesForBook(bookId = 1L)
        val bigById = bigs.associateBy { it.id }

        // Every built-in category resolves cleanly without throwing, and non-fallback categories map semantically.
        val distinctIcons = smalls.map { sm ->
            CategoryIcons.resolve(sm.icon, sm.name, bigById[sm.bigTypeId]?.name, sm.detailType)
        }.toSet()
        assertTrue("Expected rich icon diversity, got ${distinctIcons.size}", distinctIcons.size >= 40)

        assertEquals(CategoryIcons.coffee, CategoryIcons.resolve(null, "星巴克咖啡", "餐饮", 0))
        assertEquals(CategoryIcons.train, CategoryIcons.resolve(null, "地铁通勤", "交通", 0))
        assertEquals(CategoryIcons.plane, CategoryIcons.resolve(null, "机票", "交通", 0))
        assertEquals(CategoryIcons.banknote, CategoryIcons.resolve(null, "工资薪水", "收入", 1))
        assertEquals(CategoryIcons.arrowLeftRight, CategoryIcons.resolve("Transfer", "账户互转", "转账", 2))
        assertEquals(CategoryIcons.scale, CategoryIcons.resolve("Borrow", "借入", "借贷", 3))
        assertNotEquals(CategoryIcons.utensils, CategoryIcons.train)
        assertTrue(CategoryIcons.pickerChoices.size >= 50)
    }

    @Test
    fun homeActiveModulesAreCleanAndNonEmpty() {
        assertEquals(
            listOf(
                HomeModuleIds.TODAY_CALENDAR,
                HomeModuleIds.QUICK_ENTRY,
                HomeModuleIds.BUDGET,
                HomeModuleIds.OTHER,
                HomeModuleIds.EXPENSE_CHART,
                HomeModuleIds.INCOME_CHART,
                HomeModuleIds.COMPARE_CHART,
                HomeModuleIds.REPORT_SUMMARY,
                HomeModuleIds.DETAIL_LIST,
            ),
            HomeModuleIds.activeModules,
        )
        assertEquals(HomeModuleIds.activeModules, HomeModuleIds.defaultOrder)
    }
}
