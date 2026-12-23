package com.kelsuita.starroad

import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.SchemeRouter
import com.kelsuita.starroad.data.navTabOrderForPreset
import com.kelsuita.starroad.data.withMonet
import com.kelsuita.starroad.sync.ReminderPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeC1RulesTest {
    @Test
    fun withMonetForcesFixedSeedWhenWallpaperUnavailable() {
        val base = Appearance(monetEnabled = false, keyColorIndex = 0)
        val noWall = base.withMonet(enabled = true, wallpaperAvailable = false)
        assertTrue(noWall.monetEnabled)
        assertEquals(1, noWall.keyColorIndex)

        val withWall = base.withMonet(enabled = true, wallpaperAvailable = true)
        assertEquals(0, withWall.keyColorIndex)
    }

    @Test
    fun navOrderKeepsMoreFixedRightmost() {
        assertEquals(listOf(0, 1, 2, 3), navTabOrderForPreset(0))
        assertEquals(listOf(0, 2, 1, 3), navTabOrderForPreset(1))
        assertEquals(listOf(1, 0, 2, 3), navTabOrderForPreset(2))
    }

    @Test
    fun appUpdatesParsesManifestAndComparesVersions() {
        val manifestJson = """
            {
              "format": "starroad-update",
              "version": 1,
              "versionCode": 5,
              "versionName": "0.2.0",
              "tagName": "v0.2.0",
              "buildCommit": "abc1234",
              "apks": [
                {"name": "starroad-arm64-v8a-release.apk", "abi": "arm64-v8a", "size": 123456, "sha256": "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff"}
              ]
            }
        """.trimIndent()
        val manifest = AppUpdates.parseUpdateManifest(manifestJson)
        assertNotNull(manifest)
        assertEquals(5L, manifest!!.versionCode)
        assertEquals("abc1234", manifest.buildCommit)

        val release = AppUpdates.ReleaseInfo(
            tagName = "v0.2.0",
            versionName = "0.2.0",
            body = "## 中文说明\n# 标题\n- 新增备份\n\n## Commits\n- ignore",
            downloadUrl = "https://github.com/kelsuita/Starroad/releases/download/v0.2.0/starroad-arm64-v8a-release.apk",
            versionCode = 5L,
            buildCommit = "abc1234",
        )
        assertTrue(AppUpdates.isUpdateAvailable("0.1.0", 1L, release))
        assertFalse(AppUpdates.isUpdateAvailable("0.2.0", 5L, release))
        assertEquals("v0.2.0|5|abc1234", AppUpdates.releaseKey(release))
        val changelog = AppUpdates.extractChangelog(release.body, chinese = true)
        assertEquals("标题", changelog.headline)
        assertTrue(changelog.paragraphs.any { it.contains("新增备份") })
        assertTrue(changelog.paragraphs.none { it.contains("ignore") })

        val sources = AppUpdates.releaseSources(AppLanguage.SimplifiedChinese)
        assertTrue(sources.first().first.contains("gitee.com/api/v5/repos/kelsuita/Starroad"))
        assertTrue(sources.last().first.contains("api.github.com/repos/kelsuita/Starroad"))
    }

    @Test
    fun appUpdatesRejectsForeignManifestFormat() {
        val bad = """{"format": "other-app", "versionCode": 99}"""
        assertNull(AppUpdates.parseUpdateManifest(bad))
    }

    @Test
    fun reminderPlannerChecksDailyCreditAndBorrowRules() {
        assertTrue(ReminderPlanner.shouldNotifyDaily(nowHour = 20, targetHour = 20, todayDetailCount = 0))
        assertFalse(ReminderPlanner.shouldNotifyDaily(nowHour = 20, targetHour = 20, todayDetailCount = 1))
        assertFalse(ReminderPlanner.shouldNotifyDaily(nowHour = 19, targetHour = 20, todayDetailCount = 0))

        assertEquals(0, ReminderPlanner.creditDaysUntilRepay(15, 30, 15))
        assertEquals(3, ReminderPlanner.creditDaysUntilRepay(12, 30, 15))
        assertEquals(7, ReminderPlanner.creditDaysUntilRepay(8, 30, 15))
        assertEquals(3, ReminderPlanner.creditDaysUntilRepay(29, 30, 2))
        assertNull(ReminderPlanner.creditDaysUntilRepay(10, 30, 15))

        assertTrue(ReminderPlanner.isBorrowDueToday(1000L, 1000L, 2000L))
        assertFalse(ReminderPlanner.isBorrowDueToday(2000L, 1000L, 2000L))
    }

    @Test
    fun schemeRouterParsesCreateRequestSafely() {
        val req = SchemeRouter.parseCreateRequest(
            path = "/create",
            params = mapOf(
                "type" to "收入",
                "amount" to "123.45",
                "remark" to "工资",
                "time" to "2026-12-23",
            ),
            nowMs = 0L,
        )
        assertNotNull(req)
        assertEquals(1, req!!.detailType)
        assertEquals(12345L, req.amountCents)
        assertEquals("工资", req.remark)

        assertNull(SchemeRouter.parseCreateRequest("/other", mapOf("amount" to "10")))
        assertNull(SchemeRouter.parseCreateRequest("/create", mapOf("amount" to "-5")))
        assertNull(SchemeRouter.parseCreateRequest("/create", mapOf("type" to "bad", "amount" to "10")))
    }
}
