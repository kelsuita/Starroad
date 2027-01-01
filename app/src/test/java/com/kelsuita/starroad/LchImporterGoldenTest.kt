package com.kelsuita.starroad.sync.lch

import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.ChartCardIds
import com.kelsuita.starroad.data.DetailActionIds
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.ExtensionSettings
import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.RestartResetKeys
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LchImporterGoldenTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesSample1112AndMatchesGoldenNumbers() {
        val dbFile = File("""C:\Users\28644\Documents\项目\小星解密\decrypted\v4.0.8_一加15t_2026-11-12_224611_d1504b2__v4.0.8_db2""")
        assumeTrue("11-12 decrypted sample missing", dbFile.exists())

        // Wrap into an AES-256 .lch to exercise the full decrypt -> LMDB -> ObjectBox -> Mapper pipeline
        val lchFile = tempFolder.newFile("sample_1112.lch")
        lchFile.delete()
        val params = ZipParameters().apply {
            fileNameInZip = "v4.0.8_db2"
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        }
        ZipFile(lchFile, "EuIDl^FFs29x1sw@".toCharArray()).addFile(dbFile, params)

        val decrypted = LchDecryptor.decrypt(lchFile)
        assertEquals("4.0.8", decrypted.sourceVersion)

        val snapshot = ObjectBoxReader.read(decrypted.databaseBytes)
        assertEquals(46, snapshot.schema.size)
        assertEquals(3441, snapshot.totalRecords)
        assertTrue("Expected ObjectBox ToMany relation pairs", snapshot.totalRelationPairs > 1000)

        val mapped = LchMapper.map(snapshot, lchFile.name, decrypted.sourceVersion)
        assertEquals(3441, mapped.totalRecords)
        assertEquals(2547, mapped.mappedRecords)
        assertTrue(mapped.residualRecords < 100)
        assertEquals(0, mapped.autoRuleRecords)
        assertTrue(mapped.importedSettings.syncedSettingCount >= 10)
        assertEquals(2, mapped.books.size)
        assertEquals(35, mapped.accounts.size)
        assertEquals(23, mapped.accounts.count { it.isDeleted == 0 })
        assertEquals(30, mapped.categoryBigs.size)
        assertEquals(348, mapped.categorySmalls.size)
        assertEquals(4, mapped.tags.size)
        assertEquals(3, mapped.tagGroups.size)
        assertEquals(22, mapped.shops.size)
        assertEquals(6, mapped.shopGroups.size)
        assertEquals(12, mapped.members.size)
        assertEquals(51, mapped.currencies.size)
        assertTrue(mapped.currencies.any { it.id == 0L && it.code == "CNY" })
        assertEquals(1606, mapped.detailTotal)
        assertEquals(1504, mapped.detailActive)
        assertEquals(98, mapped.detailLinks.size)
        assertEquals(75, mapped.locations.size)
        assertEquals(3, mapped.budgetItems.size)
        assertEquals(2, mapped.budgetGroups.size)
        assertEquals(9, mapped.accountGroups.size)
        assertFalse(mapped.legacyLockDiscarded)

        val activeTypes = mapped.details.filter { it.isDeleted == 0 }
            .groupingBy { it.detailType }.eachCount()
        assertEquals(mapOf(0 to 829, 1 to 383, 2 to 175, 3 to 4, 4 to 113), activeTypes)

        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertEquals("7", cfg["week_start"]) // Xiaoxing weekStart=0 (Sun) -> Starroad 7
        assertEquals(7, mapped.importedSettings.calendarWeekStart)
        assertNotNull(cfg[DatabaseSeeder.KEY_CATEGORY_DEFAULTS])
        assertNotNull(cfg[DatabaseSeeder.KEY_SEARCH_HISTORY])

        val balances = BalanceCalculator.computeBalances(mapped.accounts, mapped.details)
        val byCur = BalanceCalculator.sumByCurrency(mapped.accounts, balances)
        assertEquals(1562768L, byCur[0])
        assertEquals(190L, byCur[1])

        val net = NetAssetsCalculator.compute(mapped.accounts, balances)
        assertEquals(23622L, net.netAssetsCents)
    }

    @Test
    fun parsesRealDownloads1219EndToEndWithRelationsAndSettings() {
        val lchFile = File("""C:\Users\28644\Downloads\v4.0.8_一加15t_2026-12-19_192831_d1888b2.lch""")
        assumeTrue("Downloads 12-19 .lch sample missing", lchFile.exists())

        val decrypted = LchDecryptor.decrypt(lchFile)
        assertEquals("4.0.8", decrypted.sourceVersion)

        val snapshot = ObjectBoxReader.read(decrypted.databaseBytes)
        assertEquals(46, snapshot.schema.size)
        assertEquals(3970, snapshot.totalRecords)
        assertEquals(1957, snapshot.totalRelationPairs)
        assertEquals(1856, snapshot.relations["DetailEntity.members"]?.size)
        assertEquals(101, snapshot.relations["ItemTypeMemberMapEntity.members"]?.size)

        val mapped = LchMapper.map(snapshot, lchFile.name, decrypted.sourceVersion)
        assertEquals(3970, mapped.totalRecords)
        assertEquals(1996, mapped.detailTotal)
        assertEquals(1888, mapped.detailActive)
        assertEquals(0, mapped.autoRuleRecords)
        assertEquals(1957, mapped.relationPairCount)
        assertTrue(mapped.importedSettings.syncedSettingCount >= 18)

        val mergedDisplay = mapped.importedSettings.mergeIntoDisplay(DisplaySettings())
        assertEquals(0, mergedDisplay.home.metric1Id) // h1 = 0 in book 1 dataConfig
        assertEquals(4, mergedDisplay.home.metric2Id) // h2 = 4
        assertEquals(3, mergedDisplay.home.metric3Id) // h3 = 3
        assertEquals(2, mergedDisplay.home.pullRefreshAction)
        assertEquals(HomeModuleIds.COVER, mergedDisplay.home.moduleOrder.first())
        assertEquals(HomeModuleIds.BUDGET, mergedDisplay.home.moduleOrder[1])
        assertTrue(mergedDisplay.home.moduleOrder.all { it in HomeModuleIds.activeModules })
        assertEquals(HomeModuleIds.activeModules.size, mergedDisplay.home.moduleOrder.size)
        assertEquals(listOf(ChartCardIds.EXPENSE, ChartCardIds.INCOME, ChartCardIds.COMPARE, ChartCardIds.SUMMARY), mergedDisplay.chart.cardOrder)
        assertTrue(mergedDisplay.dataDisplay.detailStyle.showMember)
        assertTrue(mergedDisplay.dataDisplay.detailStyle.showBigCategory)
        assertTrue(mergedDisplay.dataDisplay.detailStyle.remarkSingleLine)
        assertTrue(mergedDisplay.dataDisplay.shortDate)
        assertFalse(mergedDisplay.features.incomeBigCategory)

        val mergedAcct = mapped.importedSettings.mergeIntoAccounting(AccountingSettings())
        assertTrue(mergedAcct.keypadShowOperatorsByDefault)
        assertTrue(mergedAcct.showCommonRemark)
        assertEquals(setOf(RestartResetKeys.AMOUNT, RestartResetKeys.REMARK, RestartResetKeys.IMAGE), mergedAcct.restartResetItems)
        val allActionIds = (mergedAcct.actionOptionsRow1 + mergedAcct.actionOptionsRow2).map { it.id }
        assertEquals(allActionIds.size, allActionIds.distinct().size)
        assertTrue((mergedAcct.actionOptionsRow1 + mergedAcct.actionOptionsRow2).first { it.id == DetailActionIds.INSTALLMENT }.visible)

        val mergedReminder = mapped.importedSettings.mergeIntoReminder(ReminderSettings())
        assertTrue(mergedReminder.creditRepayEnabled)

        val mergedExt = mapped.importedSettings.mergeIntoExtension(ExtensionSettings())
        assertTrue(mergedExt.excludeFromRecents)

        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertNotNull(cfg[DatabaseSeeder.KEY_SEARCH_HISTORY])
        assertNotNull(cfg[DatabaseSeeder.KEY_CATEGORY_DEFAULTS])

        // 64-bit-ID CycleEntity records (12-byte LMDB keys) are decoded and mapped
        assertEquals(3, mapped.cyclePlans.size)
        val interestPlan = mapped.cyclePlans.first { it.id == 1784002040356L }
        assertEquals(0, interestPlan.frequencyType) // daily
        assertEquals(0, interestPlan.isPaused)
        assertEquals(0, interestPlan.isNotInclude)
        assertEquals(5L, interestPlan.amountCents)
        assertTrue(interestPlan.executedCount > 100)
        val zone = ZoneId.systemDefault()
        val startZdt = Instant.ofEpochMilli(interestPlan.startTimeMs).atZone(zone)
        assertEquals(2026, startZdt.year)
        assertEquals(7, startZdt.monthValue)
        assertEquals(14, startZdt.dayOfMonth)
        assertEquals(3, startZdt.hour)
        assertEquals(0, startZdt.minute)
        val nextZdt = Instant.ofEpochMilli(interestPlan.nextRunTimeMs).atZone(zone)
        assertEquals(3, nextZdt.hour)
        assertEquals(0, nextZdt.minute)
        val phonePlan = mapped.cyclePlans.first { it.id == 1788679382863L }
        assertEquals(1, phonePlan.isPaused)
        assertEquals(1, phonePlan.isNotInclude)
        assertEquals(2, phonePlan.executedCount)
        assertEquals(500L, phonePlan.amountCents)

        // Currency IDs are remapped onto Starroad's built-in 0..10 scheme (CNY=0, ...)
        val currencyById = mapped.currencies.associateBy { it.id.toInt() }
        assertEquals("CNY", currencyById[0]?.code)
        assertEquals(1.0, currencyById[0]?.rate ?: 0.0, 0.0)
        assertEquals("USD", currencyById[1]?.code)
        assertEquals("HKD", currencyById[2]?.code)
        assertEquals("EUR", currencyById[3]?.code)
        assertEquals("TWD", currencyById[6]?.code)
        assertEquals("KRW", currencyById[10]?.code)
        assertEquals(51, mapped.currencies.size)
        val currencyIds = mapped.currencies.map { it.id.toInt() }.toSet()
        assertTrue(mapped.details.all { it.currencyId in currencyIds && it.baseCurrencyId in currencyIds })
        assertTrue(mapped.accounts.all { it.currencyId in currencyIds })
        assertTrue(mapped.books.all { it.currencyId in currencyIds })
        assertTrue(mapped.cyclePlans.all { it.currencyId in currencyIds })
        val selectable = MasterDataRules.selectableCurrencies(mapped.currencies)
        assertEquals(9, selectable.size) // CNY + 8 enabled currencies from Xiaoxing backup
        assertTrue(selectable.any { it.id == 0L && it.code == "CNY" })
        assertTrue(selectable.any { it.code == "USD" })
        assertFalse(selectable.any { it.code == "UGX" })

        // Completed reimbursement with prior partial payments uses amount - refundAmount (69.80), not partial bxAmount (50.00)
        val completedUtility = mapped.details.first { it.id == 2460L }
        assertEquals(2, completedUtility.bx)
        assertEquals(5000L, completedUtility.bxAmountCents)
        assertEquals(6980L, ReimbursementEngine.completedCents(completedUtility))
        val linkedReceipts = ReimbursementEngine.linkedSettlementDetails(completedUtility, mapped.details)
        assertTrue(linkedReceipts.size >= 5)
        assertTrue(linkedReceipts.all { it.id != completedUtility.id })
    }

    @Test
    fun mapsTemplatesCyclesSummariesRemarksAndRelations() {
        val records = mapOf(
            "AccountBookEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(1L), "name" to JsonPrimitive("主账本"), "isDelete" to JsonPrimitive(false))),
            ),
            "TypeEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(10L), "bookId" to JsonPrimitive(1L), "name" to JsonPrimitive("餐饮"), "detailType" to JsonPrimitive(0))),
            ),
            "ItemTypeEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(100L), "bookId" to JsonPrimitive(1L), "typeId" to JsonPrimitive(10L), "name" to JsonPrimitive("午餐"), "detailType" to JsonPrimitive(0))),
            ),
            "MemberEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(1L), "bookId" to JsonPrimitive(1L), "name" to JsonPrimitive("我"), "isDefault" to JsonPrimitive(true))),
                JsonObject(mapOf("id" to JsonPrimitive(2L), "bookId" to JsonPrimitive(1L), "name" to JsonPrimitive("家人"), "isDefault" to JsonPrimitive(false))),
            ),
            "TagGroupEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(50L), "bookId" to JsonPrimitive(1L), "name" to JsonPrimitive("出行"))),
            ),
            "TagEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(7L), "bookId" to JsonPrimitive(1L), "groupId" to JsonPrimitive(0L), "name" to JsonPrimitive("出差"))),
                JsonObject(mapOf("id" to JsonPrimitive(8L), "bookId" to JsonPrimitive(1L), "groupId" to JsonPrimitive(0L), "name" to JsonPrimitive("报销"))),
            ),
            "ShopEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(9L), "bookId" to JsonPrimitive(1L), "name" to JsonPrimitive("星巴克"))),
            ),
            "DetailEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(500L),
                        "accountBookId" to JsonPrimitive(1L),
                        "time" to JsonPrimitive(1700000000000L),
                        "detailType" to JsonPrimitive(0),
                        "amount" to JsonPrimitive(100.0),
                        "isDelete" to JsonPrimitive(false),
                    ),
                ),
            ),
            "TemplateEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(20L),
                        "bookId" to JsonPrimitive(1L),
                        "name" to JsonPrimitive("日常咖啡"),
                        "detailType" to JsonPrimitive(0),
                        "currencyAmount" to JsonPrimitive(32.5),
                        "itemTypeId" to JsonPrimitive(100L),
                        "accountId" to JsonPrimitive(12L),
                        "shopId" to JsonPrimitive(9L),
                        "isAuto" to JsonPrimitive(true),
                    ),
                ),
            ),
            "CycleEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(30L),
                        "bookId" to JsonPrimitive(1L),
                        "cycleType" to JsonPrimitive(0),
                        "type" to JsonPrimitive(2),
                        "num" to JsonPrimitive(1),
                        "startTime" to JsonPrimitive(1700000000000L),
                        "nextCreateTime" to JsonPrimitive(1702592000000L),
                        "executeCount" to JsonPrimitive(12),
                        "addCount" to JsonPrimitive(3),
                        "handleFee" to JsonPrimitive(5.5),
                        "data" to JsonPrimitive("""{"b":0,"c":10,"d":100,"e":12,"g":1500.0,"q":1500.0,"l":"房租","u":9,"p":[7]}"""),
                    ),
                ),
            ),
            "ChartSummaryEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(40L), "bookId" to JsonPrimitive(1L), "key" to JsonPrimitive("2026年12月"), "value" to JsonPrimitive("本月控制餐饮开销"))),
            ),
            "CommonRemarkEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(1L), "remark" to JsonPrimitive("通勤地铁"), "order" to JsonPrimitive(2L))),
                JsonObject(mapOf("id" to JsonPrimitive(2L), "remark" to JsonPrimitive("工作午餐"), "order" to JsonPrimitive(1L))),
            ),
        )
        val relations = mapOf(
            "TagGroupEntity.tags" to mapOf(50L to listOf(7L)),
            "DetailEntity.tags" to mapOf(500L to listOf(7L, 8L)),
            "DetailEntity.members" to mapOf(500L to listOf(1L, 2L)),
            "TemplateEntity.tags" to mapOf(20L to listOf(7L)),
            "TemplateEntity.members" to mapOf(20L to listOf(2L)),
        )
        val snapshot = ObjectBoxSnapshot(emptyMap(), records, records.values.sumOf { it.size }, relations, 7)
        val mapped = LchMapper.map(snapshot, "full.lch", "4.0.8")

        // Tag group backfilled via Relation 15
        assertEquals(50L, mapped.tags.first { it.id == 7L }.groupId)

        // Detail multi-tag & multi-member resolved via Relations 1 & 5
        val d = mapped.details.single()
        assertEquals(7L, d.tagId)
        assertEquals("7,8", d.tagIds)
        assertEquals("出差,报销", d.tagName)
        assertNotNull(d.memberAmount)

        // ChartEngine member breakdown splits 100.00 equally between "我" and "家人"
        val breakdown = ChartEngine.computeBreakdown(
            details = mapped.details,
            detailType = 0,
            dimension = ChartDimension.MEMBER,
            range = null,
            memberNames = mapOf(1L to "我", 2L to "家人"),
            defaultMemberName = "我",
        )
        assertEquals(2, breakdown.slices.size)
        assertEquals(mapOf("我" to 5000L, "家人" to 5000L), breakdown.slices.associate { it.label to it.amountCents })

        // Template mapped with relations
        val tpl = mapped.templates.single()
        assertEquals("日常咖啡", tpl.name)
        assertEquals(3250L, tpl.amountCents)
        assertEquals(10L, tpl.bigTypeId)
        assertEquals("餐饮", tpl.bigTypeName)
        assertEquals("午餐", tpl.smallTypeName)
        assertEquals("星巴克", tpl.shopName)
        assertEquals(7L, tpl.tagId)
        assertEquals("出差", tpl.tagName)
        assertEquals(2L, tpl.memberId)
        assertEquals(1, tpl.isAutoSave)

        // Cycle plan mapped with CycleDetailModel JSON
        val plan = mapped.cyclePlans.single()
        assertEquals("房租", plan.name)
        assertEquals(150000L, plan.amountCents)
        assertEquals(12L, plan.accountId)
        assertEquals(100L, plan.smallTypeId)
        assertEquals("星巴克", plan.shopName)
        assertEquals(7L, plan.tagId)
        assertEquals(550L, plan.handlingFeeCents)
        assertEquals(12, plan.totalCount)
        assertEquals(3, plan.executedCount)

        // Chart summary persisted in app_config
        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertEquals("本月控制餐饮开销", cfg["chart_summary:1:2026年12月"])
        assertEquals(1, mapped.chartSummaryCount)

        // Common remarks ordered into importedSettings
        assertEquals(listOf("工作午餐", "通勤地铁"), mapped.importedSettings.commonRemarks)
    }

    @Test
    fun parsesBudgetFilterIdsAndSentinelZero() {
        assertEquals(emptyList<Long>(), LchMapper.parseBudgetFilterIds(null))
        assertEquals(emptyList<Long>(), LchMapper.parseBudgetFilterIds(""))
        assertEquals(listOf(10L, 11L), LchMapper.parseBudgetFilterIds("[10]#[11]"))
        assertEquals(listOf(0L, 3L), LchMapper.parseBudgetFilterIds("[0]#[3]"))
        assertNull(LchMapper.parseBudgetFilterIds("10#11"))
        assertNull(LchMapper.parseBudgetFilterIds("[abc]"))
    }

    @Test
    fun rejectsUnsupportedVersionAndCorruptFile() {
        val fake = tempFolder.newFile("bad.lch")
        fake.writeText("not a zip archive")
        try {
            LchDecryptor.decrypt(fake)
            fail("Expected LchImportException for corrupt archive")
        } catch (e: LchImportException) {
            assertEquals(LchImportStage.READ, e.stage)
        }

        val dummy = tempFolder.newFile("payload.bin").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val wrongVer = tempFolder.newFile("v3.9.0.lch")
        wrongVer.delete()
        val params = ZipParameters().apply { fileNameInZip = "v3.9.0_db2" }
        ZipFile(wrongVer).addFile(dummy, params)
        try {
            LchDecryptor.decrypt(wrongVer)
            fail("Expected LchImportException for unsupported version")
        } catch (e: LchImportException) {
            assertEquals(LchImportStage.VERSION, e.stage)
            assertTrue(e.detail.contains("3.9.0"))
        }
    }

    @Test
    fun detectsAndDiscardsLegacyGestureLock() {
        val schema = emptyMap<Int, ObjectBoxEntitySchema>()
        val records = mapOf(
            "AppConfigEntity" to listOf(
                JsonObject(mapOf("key" to JsonPrimitive("gesture_lock_pwd"), "value" to JsonPrimitive("1234"))),
            ),
        )
        val mapped = LchMapper.map(ObjectBoxSnapshot(schema, records, 1), "test.lch", "4.0.8")
        assertTrue(mapped.legacyLockDiscarded)
        assertTrue(mapped.configEntries.none { it.key.contains("lock", ignoreCase = true) })
    }

    @Test
    fun mapsXiaoxingMetricsBudgetFlagsAndActiveDefaults() {
        assertEquals(HomeMetric.REMAINING_BUDGET.id, LchMapper.mapXiaoxingMetricId(9))
        assertEquals(HomeMetric.REMAINING_DAILY_BUDGET.id, LchMapper.mapXiaoxingMetricId(10))
        assertEquals(HomeMetric.DAILY_AVG_EXPENSE.id, LchMapper.mapXiaoxingMetricId(11))
        assertEquals(HomeMetric.DAILY_AVG_INCOME.id, LchMapper.mapXiaoxingMetricId(12))
        assertEquals(HomeMetric.NET_ASSETS.id, LchMapper.mapXiaoxingMetricId(13))
        assertEquals(HomeMetric.TOTAL_ASSETS.id, LchMapper.mapXiaoxingMetricId(14))
        assertEquals(HomeMetric.TOTAL_LIABILITIES.id, LchMapper.mapXiaoxingMetricId(15))
        assertEquals(HomeMetric.WEEK_EXPENSE.id, LchMapper.mapXiaoxingMetricId(16))
        assertEquals(HomeMetric.WEEK_INCOME.id, LchMapper.mapXiaoxingMetricId(17))
        assertEquals(HomeMetric.WEEK_BALANCE.id, LchMapper.mapXiaoxingMetricId(18))
        assertEquals(HomeMetric.DAILY_AVG_BALANCE.id, LchMapper.mapXiaoxingMetricId(19))
        assertEquals(HomeMetric.ALL_EXPENSE.id, LchMapper.mapXiaoxingMetricId(20))
        assertEquals(HomeMetric.ALL_INCOME.id, LchMapper.mapXiaoxingMetricId(21))
        assertEquals(HomeMetric.ALL_BALANCE.id, LchMapper.mapXiaoxingMetricId(22))
        assertEquals(HomeMetric.TODAY_BUDGET.id, LchMapper.mapXiaoxingMetricId(23))
        assertNull(LchMapper.mapXiaoxingMetricId(99))

        val records = mapOf(
            "AccountBookEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(1L),
                        "name" to JsonPrimitive("主账本"),
                        "isDelete" to JsonPrimitive(false),
                        "dataConfig" to JsonPrimitive("""{"h1":13,"h2":16,"h3":9}"""),
                    ),
                ),
            ),
            "AccountEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(1L), "name" to JsonPrimitive("已删账户"), "isDelete" to JsonPrimitive(true))),
                JsonObject(mapOf("id" to JsonPrimitive(2L), "name" to JsonPrimitive("活跃账户"), "isDelete" to JsonPrimitive(false))),
            ),
            "ConfigEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(1L),
                        "defaultBookId" to JsonPrimitive(1L),
                        "defaultAccountId" to JsonPrimitive(1L),
                        "hideBudget" to JsonPrimitive(false),
                        "hideBudgetItem" to JsonPrimitive(true),
                    ),
                ),
            ),
            "AppConfigEntity" to listOf(
                JsonObject(mapOf("key" to JsonPrimitive("hide_budget_more"), "value" to JsonPrimitive("true"))),
                JsonObject(mapOf("key" to JsonPrimitive("home_detail_count"), "value" to JsonPrimitive("6"))),
            ),
            "ItemTypeAccountMapEntity" to listOf(
                JsonObject(mapOf("id" to JsonPrimitive(10L), "accountId" to JsonPrimitive(1L))),
                JsonObject(mapOf("id" to JsonPrimitive(11L), "accountId" to JsonPrimitive(2L))),
            ),
        )
        val mapped = LchMapper.map(ObjectBoxSnapshot(emptyMap(), records, 6), "metrics.lch", "4.0.8")
        val display = mapped.importedSettings.mergeIntoDisplay(DisplaySettings())
        assertEquals(HomeMetric.NET_ASSETS.id, display.home.metric1Id)
        assertEquals(HomeMetric.WEEK_EXPENSE.id, display.home.metric2Id)
        assertEquals(HomeMetric.REMAINING_BUDGET.id, display.home.metric3Id)
        assertFalse(display.home.showBudgetCard)
        assertTrue(display.home.hideBudgetMore)
        assertEquals(6, display.home.recentCount)

        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertEquals("0", cfg[DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID])
        val catDefaults = cfg[DatabaseSeeder.KEY_CATEGORY_DEFAULTS].orEmpty()
        assertFalse(catDefaults.contains("\"10\""))
        assertTrue(catDefaults.contains("\"11\""))
    }

    @Test
    fun normalizesBookThemeMonthStartAndSyncsHideTimeThemeAmountWeekStart() {
        val records = mapOf(
            "AccountBookEntity" to listOf(
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(1L),
                        "name" to JsonPrimitive("日常账本"),
                        "theme" to JsonPrimitive(1),
                        "monthStart" to JsonPrimitive(15),
                        "isDelete" to JsonPrimitive(false),
                    ),
                ),
            ),
            "AppConfigEntity" to listOf(
                JsonObject(mapOf("key" to JsonPrimitive("hide_time"), "value" to JsonPrimitive("true"))),
                JsonObject(mapOf("key" to JsonPrimitive("theme_amount"), "value" to JsonPrimitive("false"))),
                JsonObject(mapOf("key" to JsonPrimitive("calendar_week_start"), "value" to JsonPrimitive("6"))),
            ),
        )
        val mapped = LchMapper.map(ObjectBoxSnapshot(emptyMap(), records, 4), "settings.lch", "4.0.8")
        val book = mapped.books.single()
        assertEquals(0, book.theme)
        assertEquals(0, book.monthStart)
        val display = mapped.importedSettings.mergeIntoDisplay(DisplaySettings())
        assertFalse(display.dataDisplay.showRecordTime)
        assertEquals(false, mapped.importedSettings.expenseRedIncomeGreen)
        assertEquals(6, mapped.importedSettings.calendarWeekStart)
        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertEquals("6", cfg[DatabaseSeeder.KEY_WEEK_START])
    }
}
