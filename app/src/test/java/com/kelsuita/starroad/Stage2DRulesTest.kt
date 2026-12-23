package com.kelsuita.starroad

import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.domain.SettingsSearchEngine
import com.kelsuita.starroad.domain.SettingsSearchEntry
import com.kelsuita.starroad.ui.SETTINGS_SECONDARY_ROOTS
import com.kelsuita.starroad.ui.buildSettingsSearchIndex
import com.kelsuita.starroad.ui.isSettingsDetailRoute
import com.kelsuita.starroad.ui.settingsEffectiveRoot
import com.kelsuita.starroad.ui.settingsParentRoot
import com.kelsuita.starroad.ui.settingsRouteChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2DRulesTest {

    @Test
    fun secondaryRootsAndParentMappingsAreComplete() {
        val expectedRoots = setOf(
            StarroadRoute.BookData,
            StarroadRoute.ThemeSettings,
            StarroadRoute.AccountingSettings,
            StarroadRoute.ChartSettings,
            StarroadRoute.Notifications,
            StarroadRoute.AppLock,
            StarroadRoute.Extension,
            StarroadRoute.Backup,
            StarroadRoute.RecycleBin,
            StarroadRoute.About,
            StarroadRoute.DeveloperOptions,
        )
        assertEquals(expectedRoots, SETTINGS_SECONDARY_ROOTS)

        for (root in SETTINGS_SECONDARY_ROOTS) {
            assertNull("Secondary root should not have parent: $root", settingsParentRoot(root))
            assertEquals(root, settingsEffectiveRoot(root))
            assertTrue(isSettingsDetailRoute(root))
            assertEquals(listOf(root), settingsRouteChain(root))
        }

        val expectedParents: Map<StarroadRoute, StarroadRoute> = mapOf(
            StarroadRoute.BookManage to StarroadRoute.BookData,
            StarroadRoute.CategoryManage(0) to StarroadRoute.BookData,
            StarroadRoute.TagManage to StarroadRoute.BookData,
            StarroadRoute.ShopManage to StarroadRoute.BookData,
            StarroadRoute.MemberManage to StarroadRoute.BookData,
            StarroadRoute.CurrencyManage to StarroadRoute.BookData,
            StarroadRoute.NavBarSettings to StarroadRoute.ThemeSettings,
            StarroadRoute.CustomHome to StarroadRoute.ThemeSettings,
            StarroadRoute.DetailListStyle to StarroadRoute.ThemeSettings,
            StarroadRoute.FeatureSwitches to StarroadRoute.ThemeSettings,
            StarroadRoute.CreatePreferences to StarroadRoute.AccountingSettings,
            StarroadRoute.RemarkSettings to StarroadRoute.AccountingSettings,
            StarroadRoute.CommonRemarkManage to StarroadRoute.AccountingSettings,
            StarroadRoute.ActionOptions to StarroadRoute.AccountingSettings,
            StarroadRoute.ReimbursementSettings to StarroadRoute.AccountingSettings,
            StarroadRoute.LinkSettings to StarroadRoute.AccountingSettings,
            StarroadRoute.CustomChartHome to StarroadRoute.ChartSettings,
            StarroadRoute.LocalBackup to StarroadRoute.Backup,
            StarroadRoute.WebDavBackup to StarroadRoute.Backup,
            StarroadRoute.UrlSchemeDocs to StarroadRoute.Extension,
            StarroadRoute.AutoAccounting to StarroadRoute.Extension,
            StarroadRoute.Credits to StarroadRoute.About,
        )
        for ((child, parent) in expectedParents) {
            assertEquals("Wrong parent for $child", parent, settingsParentRoot(child))
            assertEquals("Wrong effective root for $child", parent, settingsEffectiveRoot(child))
            assertTrue(isSettingsDetailRoute(child))
            assertEquals(parent, settingsRouteChain(child).first())
            assertEquals(child, settingsRouteChain(child).last())
        }

        // Deep accounting sub-routes preserve full breadcrumb stack.
        assertEquals(
            listOf(
                StarroadRoute.AccountingSettings,
                StarroadRoute.CreatePreferences,
                StarroadRoute.RemarkSettings,
                StarroadRoute.CommonRemarkManage,
            ),
            settingsRouteChain(StarroadRoute.CommonRemarkManage),
        )
        assertEquals(
            listOf(
                StarroadRoute.AccountingSettings,
                StarroadRoute.CreatePreferences,
                StarroadRoute.ActionOptions,
            ),
            settingsRouteChain(StarroadRoute.ActionOptions),
        )

        // Non-settings routes stay outside settings hierarchy.
        assertNull(settingsEffectiveRoot(StarroadRoute.Root))
        assertNull(settingsEffectiveRoot(StarroadRoute.SettingsRoot))
        assertFalse(isSettingsDetailRoute(StarroadRoute.DetailCreate()))
    }

    @Test
    fun searchEngineFiltersTokensAndRanksExactTitleFirst() {
        val entries = listOf(
            SettingsSearchEntry("k1", "自定义主题配色", "主题与显示", listOf("莫奈"), "theme_sub"),
            SettingsSearchEntry("k2", "莫奈", "主题与显示", listOf("monet", "动态取色"), "monet_exact"),
            SettingsSearchEntry("k3", "云盘备份", "数据备份与恢复", listOf("坚果云", "WebDAV", "同步"), "webdav"),
            SettingsSearchEntry("k4", "小星导入", "数据备份与恢复", listOf(".lch", "迁移"), "lch"),
            SettingsSearchEntry("k5", "生物识别", "安全与隐私", listOf("指纹", "面容"), "bio"),
        )

        assertTrue(SettingsSearchEngine.filter(entries, "   ").isEmpty())

        // Exact title outranks keyword-only match.
        val monetHits = SettingsSearchEngine.filter(entries, "莫奈")
        assertEquals(listOf("k2", "k1"), monetHits.map { it.key })

        // Multi-token AND query across title & keywords.
        val cloudHits = SettingsSearchEngine.filter(entries, "云盘 webdav")
        assertEquals(listOf("k3"), cloudHits.map { it.key })
        assertTrue(SettingsSearchEngine.filter(entries, "云盘 指纹").isEmpty())

        // Synonym / legacy keywords.
        assertEquals(listOf("k3"), SettingsSearchEngine.filter(entries, "坚果云").map { it.key })
        assertEquals(listOf("k4"), SettingsSearchEngine.filter(entries, ".lch").map { it.key })
        assertEquals(listOf("k5"), SettingsSearchEngine.filter(entries, "指纹").map { it.key })
    }

    @Test
    fun searchIndexGatesDeveloperModeAndFeatureSwitches() {
        val fullIndex = buildSettingsSearchIndex(
            developerMode = true,
            features = FeatureSwitches(),
        )
        assertEquals(fullIndex.size, fullIndex.map { it.key }.toSet().size)
        for (entry in fullIndex) {
            assertTrue("Route must be in settings hierarchy: ${entry.route}", isSettingsDetailRoute(entry.route))
        }
        assertTrue(fullIndex.any { it.route == StarroadRoute.DeveloperOptions })
        assertTrue(fullIndex.any { it.flashKey == "settings.liquid_bar_blur" })

        val noDevIndex = buildSettingsSearchIndex(
            developerMode = false,
            features = FeatureSwitches(),
        )
        assertFalse(noDevIndex.any { it.route == StarroadRoute.DeveloperOptions })
        assertFalse(noDevIndex.any { it.flashKey == "settings.liquid_bar_blur" })

        val restrictedIndex = buildSettingsSearchIndex(
            developerMode = false,
            features = FeatureSwitches(
                budget = false,
                tag = false,
                member = false,
                shop = false,
                multiCurrency = false,
            ),
        )
        assertFalse(restrictedIndex.any { it.route == StarroadRoute.TagManage })
        assertFalse(restrictedIndex.any { it.route == StarroadRoute.MemberManage })
        assertFalse(restrictedIndex.any { it.route == StarroadRoute.ShopManage })
        assertFalse(restrictedIndex.any { it.route == StarroadRoute.CurrencyManage })
        assertFalse(restrictedIndex.any { it.flashKey == "custom_home.budget_card" })
    }
}
