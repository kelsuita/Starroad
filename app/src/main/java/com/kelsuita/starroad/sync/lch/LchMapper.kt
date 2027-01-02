package com.kelsuita.starroad.sync.lch

import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.ChartCardIds
import com.kelsuita.starroad.data.ChartHomeConfig
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.DetailActionIds
import com.kelsuita.starroad.data.DetailActionOption
import com.kelsuita.starroad.data.DetailListStyleConfig
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.ExtensionSettings
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.HomeCustomConfig
import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.HomeQuickEntryIds
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.RestartResetKeys
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.BudgetGroupEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.BudgetItemFilterEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.ImportLogEntity
import com.kelsuita.starroad.data.db.ImportResidualEntity
import com.kelsuita.starroad.data.db.LocationEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.ShopGroupEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.TagCodec
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Partial user preference patch extracted from Xiaoxing's `ConfigEntity`, `AppConfigEntity`,
 * `DetailRestartConfig`, `CommonRemarkEntity`, and default book `dataConfig`.
 * Applied onto [PreferencesStore] after an atomic DB import without touching device-local
 * security/WebDAV/theme settings.
 */
data class ImportedLchSettings(
    val metric1Id: Int? = null,
    val metric2Id: Int? = null,
    val metric3Id: Int? = null,
    val recentCount: Int? = null,
    val pullRefreshAction: Int? = null,
    val showBudgetCard: Boolean? = null,
    val hideBudgetMore: Boolean? = null,
    val coverClickToBook: Boolean? = null,
    val showQuickEntry: Boolean? = null,
    val homeModuleOrder: List<String>? = null,
    val homeQuickEntries: List<String>? = null,
    val chartCardOrder: List<String>? = null,
    val chartShowSummary: Boolean? = null,
    val showCheckState: Boolean? = null,
    val showAccount: Boolean? = null,
    val showRemark: Boolean? = null,
    val showTag: Boolean? = null,
    val useThousandSeparator: Boolean? = null,
    val showImage: Boolean? = null,
    val showMember: Boolean? = null,
    val showShop: Boolean? = null,
    val remarkSingleLine: Boolean? = null,
    val showBigCategory: Boolean? = null,
    val hideSystemDetails: Boolean? = null,
    val showRecordTime: Boolean? = null,
    val shortDate: Boolean? = null,
    val expenseRedIncomeGreen: Boolean? = null,
    val navOrderPreset: Int? = null,
    val incomeBigCategory: Boolean? = null,
    val accountSortMode: Int? = null,
    val reimburseShowOnAccount: Boolean? = null,
    val reimburseIncludeInNetAssets: Boolean? = null,
    val keypadShowOperatorsByDefault: Boolean? = null,
    val keypadHaptic: Boolean? = null,
    val keypadReverseDigits: Boolean? = null,
    val keypadSizeLarge: Boolean? = null,
    val commonCategoryCount: Int? = null,
    val fabPosition: Int? = null,
    val showCommonRemark: Boolean? = null,
    val commonRemarks: List<String>? = null,
    val restartResetItems: Set<String>? = null,
    val actionOptionsRow1: List<DetailActionOption>? = null,
    val actionOptionsRow2: List<DetailActionOption>? = null,
    val creditRepayReminderEnabled: Boolean? = null,
    val excludeFromRecents: Boolean? = null,
    val tagDefaultMulti: Boolean? = null,
    val copyKeepTime: Boolean? = null,
    val autoDeleteAlbumPhoto: Boolean? = null,
    val hideTagNone: Boolean? = null,
    val hideShopNone: Boolean? = null,
    val borrowDueReminderEnabled: Boolean? = null,
    val calendarWeekStart: Int? = null,
    val linkPriorityView: Boolean? = null,
    val autoChannelTag: Boolean? = null,
) {
    val syncedSettingCount: Int
        get() = listOfNotNull(
            metric1Id,
            metric2Id,
            metric3Id,
            recentCount,
            pullRefreshAction,
            showBudgetCard,
            hideBudgetMore,
            coverClickToBook,
            showQuickEntry,
            homeModuleOrder,
            homeQuickEntries,
            chartCardOrder,
            chartShowSummary,
            showCheckState,
            showAccount,
            showRemark,
            showTag,
            useThousandSeparator,
            showImage,
            showMember,
            showShop,
            remarkSingleLine,
            showBigCategory,
            hideSystemDetails,
            showRecordTime,
            shortDate,
            expenseRedIncomeGreen,
            navOrderPreset,
            incomeBigCategory,
            accountSortMode,
            reimburseShowOnAccount,
            reimburseIncludeInNetAssets,
            keypadShowOperatorsByDefault,
            keypadHaptic,
            keypadReverseDigits,
            keypadSizeLarge,
            commonCategoryCount,
            fabPosition,
            showCommonRemark,
            commonRemarks?.takeIf { it.isNotEmpty() },
            restartResetItems,
            actionOptionsRow1,
            actionOptionsRow2,
            creditRepayReminderEnabled,
            excludeFromRecents,
            tagDefaultMulti,
            copyKeepTime,
            autoDeleteAlbumPhoto,
            hideTagNone,
            hideShopNone,
            borrowDueReminderEnabled,
            calendarWeekStart,
            linkPriorityView,
            autoChannelTag,
        ).size

    fun mergeIntoDisplay(current: DisplaySettings): DisplaySettings {
        val nextHome: HomeCustomConfig = current.home.copy(
            metric1Id = metric1Id ?: current.home.metric1Id,
            metric2Id = metric2Id ?: current.home.metric2Id,
            metric3Id = metric3Id ?: current.home.metric3Id,
            recentCount = recentCount ?: current.home.recentCount,
            pullRefreshAction = pullRefreshAction ?: current.home.pullRefreshAction,
            showBudgetCard = showBudgetCard ?: current.home.showBudgetCard,
            hideBudgetMore = hideBudgetMore ?: current.home.hideBudgetMore,
            coverClickToBook = coverClickToBook ?: current.home.coverClickToBook,
            showQuickEntry = showQuickEntry ?: current.home.showQuickEntry,
            moduleOrder = homeModuleOrder?.let(HomeModuleIds::normalizeOrder) ?: current.home.moduleOrder,
            quickEntries = homeQuickEntries ?: current.home.quickEntries,
        )
        val nextStyle: DetailListStyleConfig = current.dataDisplay.detailStyle.copy(
            showCheckState = showCheckState ?: current.dataDisplay.detailStyle.showCheckState,
            showAccount = showAccount ?: current.dataDisplay.detailStyle.showAccount,
            showRemark = showRemark ?: current.dataDisplay.detailStyle.showRemark,
            showTag = showTag ?: current.dataDisplay.detailStyle.showTag,
            useThousandSeparator = useThousandSeparator ?: current.dataDisplay.detailStyle.useThousandSeparator,
            showImage = showImage ?: current.dataDisplay.detailStyle.showImage,
            showMember = showMember ?: current.dataDisplay.detailStyle.showMember,
            showShop = showShop ?: current.dataDisplay.detailStyle.showShop,
            remarkSingleLine = remarkSingleLine ?: current.dataDisplay.detailStyle.remarkSingleLine,
            showBigCategory = showBigCategory ?: current.dataDisplay.detailStyle.showBigCategory,
        )
        val nextDataDisplay: DataDisplayConfig = current.dataDisplay.copy(
            detailStyle = nextStyle,
            hideSystemDetails = hideSystemDetails ?: current.dataDisplay.hideSystemDetails,
            showRecordTime = showRecordTime ?: current.dataDisplay.showRecordTime,
            shortDate = shortDate ?: current.dataDisplay.shortDate,
            calendarWeekStart = calendarWeekStart ?: current.dataDisplay.calendarWeekStart,
            navOrderPreset = navOrderPreset ?: current.dataDisplay.navOrderPreset,
        )
        val nextFeatures: FeatureSwitches = current.features.copy(
            incomeBigCategory = incomeBigCategory ?: current.features.incomeBigCategory,
        )
        val nextChart: ChartHomeConfig = current.chart.copy(
            showSummary = chartShowSummary ?: current.chart.showSummary,
            showTagNone = hideTagNone?.let { !it } ?: current.chart.showTagNone,
            showShopNone = hideShopNone?.let { !it } ?: current.chart.showShopNone,
            cardOrder = chartCardOrder ?: current.chart.cardOrder,
        )
        return current.copy(
            home = nextHome,
            dataDisplay = nextDataDisplay,
            features = nextFeatures,
            chart = nextChart,
        )
    }

    fun mergeIntoAccounting(current: AccountingSettings): AccountingSettings = current.copy(
        accountSortMode = accountSortMode ?: current.accountSortMode,
        reimburseShowOnAccount = reimburseShowOnAccount ?: current.reimburseShowOnAccount,
        reimburseIncludeInNetAssets = reimburseIncludeInNetAssets ?: current.reimburseIncludeInNetAssets,
        keypadShowOperatorsByDefault = keypadShowOperatorsByDefault ?: current.keypadShowOperatorsByDefault,
        keypadHaptic = keypadHaptic ?: current.keypadHaptic,
        keypadReverseDigits = keypadReverseDigits ?: current.keypadReverseDigits,
        keypadSizeLarge = keypadSizeLarge ?: current.keypadSizeLarge,
        commonCategoryCount = commonCategoryCount ?: current.commonCategoryCount,
        fabPosition = fabPosition ?: current.fabPosition,
        showCommonRemark = showCommonRemark ?: current.showCommonRemark,
        commonRemarks = commonRemarks?.takeIf { it.isNotEmpty() } ?: current.commonRemarks,
        restartResetItems = restartResetItems ?: current.restartResetItems,
        actionOptionsRow1 = actionOptionsRow1 ?: current.actionOptionsRow1,
        actionOptionsRow2 = actionOptionsRow2 ?: current.actionOptionsRow2,
        copyKeepTime = copyKeepTime ?: current.copyKeepTime,
        tagDefaultMulti = tagDefaultMulti ?: current.tagDefaultMulti,
        autoDeleteAlbumPhoto = autoDeleteAlbumPhoto ?: current.autoDeleteAlbumPhoto,
        linkPriorityView = linkPriorityView ?: current.linkPriorityView,
    )

    fun mergeIntoReminder(current: ReminderSettings): ReminderSettings = current.copy(
        creditRepayEnabled = creditRepayReminderEnabled ?: current.creditRepayEnabled,
        borrowDueEnabled = borrowDueReminderEnabled ?: current.borrowDueEnabled,
    )

    fun mergeIntoExtension(current: ExtensionSettings): ExtensionSettings = current.copy(
        excludeFromRecents = excludeFromRecents ?: current.excludeFromRecents,
    )

    fun applyTo(prefs: PreferencesStore) {
        if (syncedSettingCount == 0) return
        expenseRedIncomeGreen?.let { flag ->
            prefs.setAppearance(prefs.appearance().copy(expenseRedIncomeGreen = flag))
        }
        prefs.setDisplaySettings(mergeIntoDisplay(prefs.displaySettings()))
        prefs.setAccountingSettings(mergeIntoAccounting(prefs.accountingSettings()))
        prefs.setReminderSettings(mergeIntoReminder(prefs.reminderSettings()))
        prefs.setExtensionSettings(mergeIntoExtension(prefs.extensionSettings()))
    }
}

data class MappedLchData(
    val configEntries: List<AppConfigEntity>,
    val currencies: List<CurrencyEntity>,
    val books: List<BookEntity>,
    val accountGroups: List<AccountGroupEntity>,
    val accounts: List<AccountEntity>,
    val categoryBigs: List<CategoryBigEntity>,
    val categorySmalls: List<CategorySmallEntity>,
    val tagGroups: List<TagGroupEntity>,
    val tags: List<TagEntity>,
    val shopGroups: List<ShopGroupEntity>,
    val shops: List<ShopEntity>,
    val members: List<MemberEntity>,
    val detailLinks: List<DetailLinkEntity>,
    val locations: List<LocationEntity>,
    val details: List<DetailEntity>,
    val budgetGroups: List<BudgetGroupEntity>,
    val budgetItems: List<BudgetItemEntity>,
    val budgetFilters: List<BudgetItemFilterEntity>,
    val templates: List<TemplateEntity>,
    val cyclePlans: List<CyclePlanEntity>,
    val residuals: List<ImportResidualEntity>,
    val autoAccountMaps: List<Pair<String, Long>> = emptyList(),
    val importedSettings: ImportedLchSettings,
    val importLog: ImportLogEntity,
    val totalRecords: Int,
    val mappedRecords: Int,
    val residualRecords: Int,
    val detailTotal: Int,
    val detailActive: Int,
    val relationPairCount: Int,
    val chartSummaryCount: Int,
    val autoRuleRecords: Int,
    val warningCount: Int,
    val warnings: List<String>,
    val legacyLockDiscarded: Boolean,
)

/**
 * Maps an [ObjectBoxSnapshot] (Xiaoxing 4.0.x) onto Starroad Room entities, relations,
 * app_config entries, and user preference patches.
 */
object LchMapper {
    val MAPPED_ENTITIES: Set<String> = setOf(
        "AccountBookEntity",
        "AccountEntity",
        "DetailEntity",
        "MemberEntity",
        "ItemTypeEntity",
        "TypeEntity",
        "ConfigEntity",
        "AccountGroupEntity",
        "TagEntity",
        "BudgetItemEntity",
        "CurrencyEntity",
        "ShopEntity",
        "TagGroupEntity",
        "ShopGroupEntity",
        "DetailLinkEntity",
        "LocationEntity",
        "BudgetGroupEntity",
        "TemplateEntity",
        "CycleEntity",
        "ChartSummaryEntity",
        "CommonRemarkEntity",
        "DetailRestartConfig",
        "AppConfigEntity",
        "SearchHistoryEntity",
        "ItemTypeAccountMapEntity",
        "ItemTypeMemberMapEntity",
        "ItemTypeShopMapEntity",
    )

    val AUTO_ACCOUNTING_ENTITIES: Set<String> = setOf(
        "AutoAccountMapEntity",
        "AutoTypeMapEntity",
        "AutoRemarkMapEntity",
        "AutoBookMapEntity",
        "AutoShopMapEntity",
        "AutoTagMapEntity",
        "AutoMemberMapEntity",
        "AutoDraftEntity",
        "SmsEntity",
    )

    private val SYSTEM_SMALL_NAMES = setOf("账户互转", "信用还款")
    private val LEGACY_LOCK_KEY_PATTERN = Regex("""(lock|gesture|pattern|fingerprint|biometric)""", RegexOption.IGNORE_CASE)
    private val JSON = Json { ignoreUnknownKeys = true }

    // Starroad's built-in currency IDs (0..10); Xiaoxing uses 1..50 without an explicit CNY row.
    private val CANONICAL_CURRENCY_IDS: Map<String, Int> = listOf(
        "CNY", "USD", "HKD", "EUR", "JPY", "GBP", "TWD", "SGD", "AUD", "CAD", "KRW",
    ).withIndex().associate { (index, code) -> code to index }

    private val CURRENCY_FALLBACK_RATES: Map<String, Double> = mapOf(
        "CNY" to 1.0,
        "USD" to 7.20,
        "HKD" to 0.92,
        "EUR" to 7.80,
        "JPY" to 0.048,
        "GBP" to 9.10,
        "TWD" to 0.22,
        "SGD" to 5.35,
        "AUD" to 4.70,
        "CAD" to 5.20,
        "KRW" to 0.0052,
    )

    private val CYCLE_TIME_FORMATTERS = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("MMM dd, yyyy hh:mm:ss a", Locale.US),
        DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm:ss", Locale.US),
    )

    private fun normalizeCurrencyCode(raw: String?): String {
        val code = raw.orEmpty().trim().uppercase()
        return if (code == "KER") "KRW" else code
    }

    private fun canonicalCurrencyName(code: String): String = when (code) {
        "CNY" -> tr("currency.cny")
        "USD" -> tr("currency.usd")
        "HKD" -> tr("currency.hkd")
        "EUR" -> tr("currency.eur")
        "JPY" -> tr("currency.jpy")
        "GBP" -> tr("currency.gbp")
        "TWD" -> tr("currency.twd")
        "SGD" -> tr("currency.sgd")
        "AUD" -> tr("currency.aud")
        "CAD" -> tr("currency.cad")
        "KRW" -> tr("currency.krw")
        else -> code
    }

    private data class CycleTimeOfDay(val hour: Int, val minute: Int, val second: Int)

    private fun parseCycleTimeOfDay(raw: String?): CycleTimeOfDay? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        for (formatter in CYCLE_TIME_FORMATTERS) {
            val dt = runCatching { LocalDateTime.parse(text, formatter) }.getOrNull()
            if (dt != null) return CycleTimeOfDay(dt.hour, dt.minute, dt.second)
        }
        return null
    }

    private fun applyCycleTimeOfDay(epochMs: Long, time: CycleTimeOfDay?): Long {
        if (epochMs <= 0L || time == null) return epochMs
        return runCatching {
            Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
                .withHour(time.hour)
                .withMinute(time.minute)
                .withSecond(time.second)
                .withNano(0)
                .toInstant()
                .toEpochMilli()
        }.getOrDefault(epochMs)
    }

    fun map(
        snapshot: ObjectBoxSnapshot,
        fileName: String,
        sourceVersion: String,
        importedAtMs: Long = System.currentTimeMillis(),
    ): MappedLchData {
        val records = snapshot.recordsByEntity
        val relations = snapshot.relations
        val warnings = mutableListOf<String>()

        val rawCurrencies = records["CurrencyEntity"].orEmpty()
        val currencyIdMap = LinkedHashMap<Int, Int>()
        val currenciesById = LinkedHashMap<Int, CurrencyEntity>()
        currenciesById[0] = CurrencyEntity(
            id = 0L,
            code = "CNY",
            name = canonicalCurrencyName("CNY"),
            rate = 1.0,
            isAuto = 0,
            isCustom = 0,
            isUsed = 1,
            sortOrder = 0L,
            isDeleted = 0,
        )
        currencyIdMap[0] = 0
        val sortedRawCurrencies = rawCurrencies.sortedWith(
            compareBy<JsonObject> { it.long("order").takeIf { order -> order > 0L } ?: Long.MAX_VALUE }
                .thenBy { it.long("id") },
        )
        val extraRawCurrencies = mutableListOf<JsonObject>()
        for (r in sortedRawCurrencies) {
            val oldId = r.long("id").toInt()
            val code = normalizeCurrencyCode(r.str("code"))
            val canonicalId = CANONICAL_CURRENCY_IDS[code]
            if (canonicalId != null) {
                if (oldId != 0) currencyIdMap[oldId] = canonicalId
                if (canonicalId !in currenciesById || canonicalId == 0) {
                    val fallbackRate = CURRENCY_FALLBACK_RATES[code] ?: 1.0
                    val rate = if (canonicalId == 0) {
                        1.0
                    } else {
                        r.double("rate", fallbackRate).takeIf { it.isFinite() && it > 0.0 } ?: fallbackRate
                    }
                    currenciesById[canonicalId] = CurrencyEntity(
                        id = canonicalId.toLong(),
                        code = code,
                        name = r.str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: canonicalCurrencyName(code),
                        rate = rate,
                        isAuto = r.boolInt("auto"),
                        isCustom = 0,
                        isUsed = r.boolInt("use"),
                        sortOrder = canonicalId.toLong(),
                        isDeleted = 0,
                    )
                }
            } else {
                extraRawCurrencies += r
            }
        }
        for ((code, id) in CANONICAL_CURRENCY_IDS) {
            if (id !in currenciesById) {
                currenciesById[id] = CurrencyEntity(
                    id = id.toLong(),
                    code = code,
                    name = canonicalCurrencyName(code),
                    rate = CURRENCY_FALLBACK_RATES[code] ?: 1.0,
                    isAuto = 0,
                    isCustom = 0,
                    isUsed = 1,
                    sortOrder = id.toLong(),
                    isDeleted = 0,
                )
            }
        }
        var nextExtraCurrencyId = 11
        extraRawCurrencies.forEachIndexed { index, r ->
            val oldId = r.long("id").toInt()
            val targetId = nextExtraCurrencyId++
            if (oldId != 0) currencyIdMap[oldId] = targetId
            val code = normalizeCurrencyCode(r.str("code"))
            currenciesById[targetId] = CurrencyEntity(
                id = targetId.toLong(),
                code = code,
                name = r.str("name")?.trim().orEmpty().ifEmpty { code },
                rate = r.double("rate", 1.0).takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
                isAuto = r.boolInt("auto"),
                isCustom = r.boolInt("custom"),
                isUsed = r.boolInt("use"),
                sortOrder = 100L + index,
                isDeleted = 0,
            )
        }
        val currencies = currenciesById.values.sortedBy { it.sortOrder }.toList()
        fun remapCurrencyId(oldId: Int): Int = currencyIdMap[oldId] ?: 0

        val books = records["AccountBookEntity"].orEmpty().map { r ->
            BookEntity(
                id = r.long("id"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                currencyId = remapCurrencyId(r.int("currency")),
                // Starroad manages monthStart globally via app_config (`month_start`),
                // so keep per-book monthStart at 0 to avoid silently overriding ChartSettingsPage.
                monthStart = 0,
                useCount = r.long("useCount"),
                // Xiaoxing initializes default AccountBookEntity.theme = 1 (legacy Xiaoxing theme ID),
                // which is incompatible with Starroad's per-book Monet key color index (0 = follow global).
                theme = 0,
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
                isHidden = r.boolInt("isHide"),
                chartBooks = r.str("chartBooks"),
                dataConfig = r.str("dataConfig"),
                defSpeedingId = r.long("defSpeedingId"),
                defIncomeId = r.long("defIncomeId"),
                createdAtMs = 0L,
            )
        }

        val accountGroups = records["AccountGroupEntity"].orEmpty().map { r ->
            AccountGroupEntity(
                id = r.long("id"),
                name = r.str("name").orEmpty(),
                sortOrder = r.long("order"),
                isClosed = r.boolInt("close"),
                remark = r.str("remark"),
                isDeleted = 0,
            )
        }

        val accounts = records["AccountEntity"].orEmpty().map { r ->
            AccountEntity(
                id = r.long("id"),
                name = r.str("name").orEmpty(),
                type = r.int("type"),
                currencyId = remapCurrencyId(r.int("currency")),
                isRecordNetAssets = r.boolInt("isRecordNetAssets"),
                isHidden = r.boolInt("isHide"),
                hideType = r.int("hideType"),
                remark = r.str("remark"),
                cardNum = r.str("cardNum"),
                otherInfo = r.str("otherInfo"),
                creditLimitCents = r.cents("limit"),
                billingDate = r.int("billingDate"),
                repayDate = r.int("repayDate"),
                repayDayType = r.int("repayDayType"),
                isInclude = r.boolInt("isInclude"),
                icon = r.str("icon"),
                iconRes = r.int("iconRes"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
                deleteState = r.int("deleteState"),
                recentUseAtMs = r.long("recentUseData"),
                canDelete = r.boolInt("canDelete"),
                notifyType = r.int("notifyType"),
                repayMark = r.int("repayMark"),
                isNotRanking = r.boolInt("isNotRanking"),
                shareId = r.long("shareId"),
                books = r.str("books"),
                expireDateMs = r.long("expireDate"),
                expireShowOnly = r.boolInt("expireShowOnly"),
                maxLimitCents = r.cents("maxLimit"),
                showCreditFeeMark = r.boolInt("showCreditFeeMark"),
            )
        }

        val activeUsedCurrencyIds = buildSet {
            add(0)
            books.filter { it.isDeleted == 0 }.forEach { add(it.currencyId) }
            accounts.filter { it.isDeleted == 0 }.forEach { add(it.currencyId) }
        }
        val finalCurrencies = currencies.map { cur ->
            if (cur.id.toInt() in activeUsedCurrencyIds && cur.isUsed == 0) cur.copy(isUsed = 1) else cur
        }
        val activeAccountIds = accounts.filter { it.isDeleted == 0 }.mapTo(HashSet()) { it.id }

        val categoryBigs = records["TypeEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val detailType = r.int("detailType")
            CategoryBigEntity(
                id = id,
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                tint = r.int("tint"),
                detailType = detailType,
                sortOrder = r.long("order"),
                isSystem = if (detailType == 4 || id == 1L) 1 else 0,
                isDeleted = r.boolInt("isDelete"),
            )
        }
        val bigById = categoryBigs.associateBy { it.id }

        val categorySmalls = records["ItemTypeEntity"].orEmpty().map { r ->
            val name = r.str("name").orEmpty()
            val detailType = r.int("detailType")
            CategorySmallEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                bigTypeId = r.long("typeId"),
                name = name,
                icon = r.str("icon"),
                tint = r.int("tint"),
                detailType = detailType,
                useCount = r.long("useCount"),
                commonlyOrder = r.long("commonlyOrder"),
                sortOrder = r.long("order"),
                isSystem = if (detailType == 3 || detailType == 4 || name in SYSTEM_SMALL_NAMES) 1 else 0,
                isDeleted = r.boolInt("isDelete"),
            )
        }
        val smallById = categorySmalls.associateBy { it.id }

        val tagGroups = records["TagGroupEntity"].orEmpty().map { r ->
            TagGroupEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }

        // Backfill TagEntity.groupId from TagGroupEntity.tags (Relation 15) when groupId == 0.
        val tagToGroupFromRel = LinkedHashMap<Long, Long>()
        for ((groupId, tagIds) in relations["TagGroupEntity.tags"].orEmpty()) {
            for (tagId in tagIds) {
                tagToGroupFromRel.putIfAbsent(tagId, groupId)
            }
        }

        val tags = records["TagEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val rawGroupId = r.long("groupId")
            TagEntity(
                id = id,
                bookId = r.long("bookId"),
                groupId = if (rawGroupId != 0L) rawGroupId else (tagToGroupFromRel[id] ?: 0L),
                name = r.str("name").orEmpty(),
                color = r.int("color"),
                isMark = r.boolInt("isMark"),
                markOrder = r.long("markOrder"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }
        val tagById = tags.associateBy { it.id }

        // Best-effort single tag_id lookup: unique active tag name per book.
        val tagLookup: Map<Pair<Long, String>, Long> = tags
            .filter { it.isDeleted == 0 && it.name.isNotBlank() }
            .groupBy { it.bookId to it.name }
            .mapNotNull { (key, list) -> if (list.size == 1) key to list.first().id else null }
            .toMap()

        val shopGroups = records["ShopGroupEntity"].orEmpty().map { r ->
            ShopGroupEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }

        val shops = records["ShopEntity"].orEmpty().map { r ->
            ShopEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                groupId = r.long("groupId"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }
        val shopById = shops.associateBy { it.id }

        val members = records["MemberEntity"].orEmpty().map { r ->
            MemberEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                isDefault = r.boolInt("isDefault"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }
        val defaultMemberIdByBook: Map<Long, Long> = members
            .filter { it.isDeleted == 0 && it.isDefault != 0 }
            .associate { it.bookId to it.id }

        val detailLinks = records["DetailLinkEntity"].orEmpty().map { r ->
            DetailLinkEntity(
                id = r.long("id"),
                name = r.str("name"),
            )
        }

        val locations = records["LocationEntity"].orEmpty().map { r ->
            LocationEntity(
                id = r.long("id"),
                latitude = r.double("latitude"),
                longitude = r.double("longitude"),
                address = r.str("address"),
                addressDetail = r.str("addressDetail"),
            )
        }

        val detailTagRel = relations["DetailEntity.tags"].orEmpty()
        val detailMemberRel = relations["DetailEntity.members"].orEmpty()
        val activeBookIds = books.filter { it.isDeleted == 0 }.map { it.id }.toSet()
        var deletedBookDetailWarned = 0

        val details = records["DetailEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val bookId = r.long("accountBookId")
            if (bookId !in activeBookIds) deletedBookDetailWarned++

            val relTagIds = detailTagRel[id].orEmpty()
            val rawTagName = r.str("tagName")
            val parsedRawNames = TagCodec.splitTagNames(rawTagName)
            val effectiveTagIds = if (relTagIds.isNotEmpty()) {
                relTagIds
            } else {
                parsedRawNames.mapNotNull { n -> tagLookup[bookId to n] }.distinct()
            }
            val resolvedTagId = effectiveTagIds.firstOrNull() ?: 0L
            val resolvedTagName = when {
                parsedRawNames.isNotEmpty() -> parsedRawNames.distinct().joinToString(",")
                effectiveTagIds.isNotEmpty() -> effectiveTagIds
                    .mapNotNull { tid -> tagById[tid]?.name?.takeIf { it.isNotBlank() } }
                    .distinct()
                    .joinToString(",")
                    .ifBlank { null }
                else -> null
            }
            val resolvedTagIdsCsv = TagCodec.encodeTagIds(effectiveTagIds)

            val rawMemberAmount = r.str("memberAmount")
            val relMemberIds = detailMemberRel[id].orEmpty()
            val resolvedMemberAmount = when {
                !rawMemberAmount.isNullOrBlank() -> rawMemberAmount
                relMemberIds.isNotEmpty() -> buildEqualMemberAmountJson(relMemberIds, kotlin.math.abs(r.cents("amount")))
                else -> null
            }

            val dt = r.int("detailType").coerceIn(0, 4)
            val smallId = r.long("itemTypeId")
            val resolvedBigId = r.long("typeId").takeIf { it > 0L } ?: smallById[smallId]?.bigTypeId ?: 0L
            DetailEntity(
                id = id,
                bookId = bookId,
                timeMs = r.long("time"),
                detailType = dt,
                source = r.int("from"),
                amountCents = r.cents("amount"),
                baseCurrencyId = remapCurrencyId(r.int("baseCurrency")),
                currencyId = remapCurrencyId(r.int("currency")),
                currencyAmountCents = r.cents("currencyAmount"),
                accountAmountCents = r.cents("accountAmount"),
                accountAmount2Cents = r.cents("accountAmount2"),
                baseCurrencyAmountCents = r.cents("baseCurrencyAmount"),
                currencyRate = r.double("currencyRate"),
                isReimbursement = r.boolInt("isReimbursement"),
                bx = r.int("bx"),
                remark = r.str("remark"),
                isDeleted = r.boolInt("isDelete"),
                amountDisplay = r.str("amountDisplay"),
                amountRawDisplay = r.str("amountRawDisplay"),
                bigTypeId = resolvedBigId,
                bigTypeName = r.str("typeName"),
                smallTypeId = smallId,
                smallTypeName = r.str("itemTypeName"),
                tagId = resolvedTagId,
                tagName = resolvedTagName,
                tagIds = resolvedTagIdsCsv,
                shopId = r.long("shopId"),
                shopName = r.str("shopName"),
                accountId = r.long("accountId"),
                account2Id = r.long("account2Id"),
                cycleId = r.long("cycleId"),
                installment = r.int("installment"),
                refundAmountCents = r.cents("refundAmount"),
                refundCurrencyAmountCents = r.cents("refundCurrencyAmount"),
                refundAccountId = r.long("refundAccountId"),
                img = r.str("img"),
                isPre = r.boolInt("isPre"),
                isNotInclude = r.boolInt("isNotInclude"),
                preferentialAmountCents = r.cents("preferentialAmount"),
                bxAmountCents = r.cents("bxAmount"),
                bxCurrencyAmountCents = r.cents("bxCurrencyAmount"),
                borrowDateMs = r.long("borrowDate"),
                lastUpdateTimeMs = r.long("lastUpdateTime"),
                memberAmount = resolvedMemberAmount,
                linkId = r.long("linkId"),
                locationId = r.long("locationId"),
                createdAtMs = 0L,
            )
        }
        if (deletedBookDetailWarned > 0) {
            warnings += "有 $deletedBookDetailWarned 条明细关联到已删除或缺失的账本"
        }

        val budgetGroups = records["BudgetGroupEntity"].orEmpty().map { r ->
            BudgetGroupEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }

        val budgetFilters = mutableListOf<BudgetItemFilterEntity>()
        val budgetItems = records["BudgetItemEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val rawMap = linkedMapOf<String, JsonElement>()
            val filterSpecs = listOf(
                "itemTypes" to "small_category",
                "accounts" to "account",
                "members" to "member",
                "shops" to "shop",
                "tags" to "tag",
            )
            for ((srcKey, kind) in filterSpecs) {
                val raw = r.str(srcKey)
                rawMap[srcKey] = if (raw == null) JsonNull else JsonPrimitive(raw)
                val parsed = parseBudgetFilterIds(raw)
                if (parsed == null && !raw.isNullOrBlank()) {
                    warnings += "预算 $id 筛选器 $srcKey 格式无法解析: $raw"
                } else {
                    parsed.orEmpty().forEach { refId ->
                        budgetFilters += BudgetItemFilterEntity(
                            budgetItemId = id,
                            kind = kind,
                            refId = refId,
                        )
                    }
                }
            }
            BudgetItemEntity(
                id = id,
                bookId = r.long("bookId"),
                groupId = r.long("groupId"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                amountCents = r.cents("amount"),
                detailType = r.int("detailType"),
                type = r.int("type"),
                isRepeat = r.boolInt("isRepeat"),
                startDateMs = r.long("startDate"),
                endDateMs = r.long("endDate"),
                isCarryOver = r.boolInt("isCarryOver"),
                nextCarryOverTimeMs = r.long("nextCarryOverTime"),
                carryOverAmountCents = r.cents("carryOverAmount"),
                transferAmountCents = r.cents("transferAmount"),
                transferValidTimeMs = r.long("transferValidTime"),
                isDefault = r.boolInt("isDefault"),
                showHome = r.boolInt("showHome"),
                isHide = r.boolInt("isHide"),
                sortOrder = r.long("order"),
                filtersRaw = JsonObject(rawMap).toString(),
            )
        }

        // TemplateEntity -> template (with ToMany members & tags relations)
        val templateMemberRel = relations["TemplateEntity.members"].orEmpty()
        val templateTagRel = relations["TemplateEntity.tags"].orEmpty()
        val templates = records["TemplateEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val smallId = r.long("itemTypeId")
            val small = smallById[smallId]
            val bigId = small?.bigTypeId ?: 0L
            val big = bigById[bigId]
            val shopId = r.long("shopId")
            val relTagIds = templateTagRel[id].orEmpty()
            val tagId = relTagIds.firstOrNull() ?: 0L
            val tagName = relTagIds
                .mapNotNull { tid -> tagById[tid]?.name?.takeIf { it.isNotBlank() } }
                .joinToString("、")
                .ifBlank { null }
            val memberId = templateMemberRel[id].orEmpty().firstOrNull() ?: 0L
            TemplateEntity(
                id = id,
                bookId = r.long("bookId").takeIf { it > 0L } ?: (activeBookIds.minOrNull() ?: 1L),
                name = r.str("name")?.takeIf { it.isNotBlank() } ?: small?.name ?: "模板",
                detailType = r.int("detailType").coerceIn(0, 3),
                amountCents = r.cents("currencyAmount"),
                currencyId = remapCurrencyId(r.int("currency")),
                bigTypeId = bigId,
                bigTypeName = big?.name,
                smallTypeId = smallId,
                smallTypeName = small?.name,
                accountId = r.long("accountId"),
                account2Id = r.long("account2Id"),
                tagId = tagId,
                tagName = tagName,
                tagIds = relTagIds.joinToString(",").ifEmpty { null },
                shopId = shopId,
                shopName = shopById[shopId]?.name,
                memberId = memberId,
                remark = r.str("remark"),
                preferentialCents = r.cents("preferentialAmount"),
                isPre = r.boolInt("isPre"),
                bx = r.int("bx"),
                isReimbursement = r.boolInt("isReimbursement"),
                isNotInclude = r.boolInt("isNotInclude"),
                isAutoSave = r.boolInt("isAuto"),
                sortOrder = r.long("order"),
                createdAtMs = 0L,
                handlingFeeCents = r.cents("handingFeeAmount"),
                outIncludeHandlingFee = if (r.containsKey("outIncludeHandlingFee")) r.boolInt("outIncludeHandlingFee") else 1,
                interestCents = r.cents("interest"),
            )
        }

        // CycleEntity -> cycle_plan (parsing Gson CycleDetailModel `data` JSON)
        val cyclePlans = records["CycleEntity"].orEmpty().map { r ->
            val id = r.long("id")
            val dataObj = r.str("data")?.let { raw ->
                runCatching { JSON.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            }
            val detailType = dataObj?.int("b") ?: 0
            val smallId = dataObj?.long("d") ?: 0L
            val small = smallById[smallId]
            val bigId = small?.bigTypeId ?: (dataObj?.long("c") ?: 0L)
            val big = bigById[bigId]
            val accountId = dataObj?.long("e")?.takeIf { it > 0L } ?: r.long("accountId")
            val account2Id = dataObj?.long("f") ?: 0L
            val shopId = dataObj?.long("u") ?: 0L
            val tagIds = (dataObj?.get("p") as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }
                .orEmpty()
            val tagId = tagIds.firstOrNull() ?: 0L
            val tagName = tagIds
                .mapNotNull { tid -> tagById[tid]?.name?.takeIf { it.isNotBlank() } }
                .joinToString("、")
                .ifBlank { null }
            val amountYuan = dataObj?.double("q")?.takeIf { it != 0.0 } ?: (dataObj?.double("g") ?: 0.0)
            val remark = dataObj?.str("l")
            val timeOfDay = parseCycleTimeOfDay(dataObj?.str("a"))
            val startTimeMs = applyCycleTimeOfDay(r.long("startTime"), timeOfDay)
            val nextRunTimeMs = applyCycleTimeOfDay(r.long("nextCreateTime"), timeOfDay)
                .takeIf { it > 0L } ?: startTimeMs
            val bookId = r.long("bookId").takeIf { it > 0L }
                ?: dataObj?.long("m")?.takeIf { it > 0L }
                ?: (activeBookIds.minOrNull() ?: 1L)
            val memberIds = (dataObj?.get("k") as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }
                .orEmpty()
            val rawMemberAmount = dataObj?.str("w")?.takeIf { it.isNotBlank() }
            val defaultMemberId = defaultMemberIdByBook[bookId]
            val resolvedMemberAmount = when {
                rawMemberAmount != null -> rawMemberAmount
                memberIds.size > 1 -> buildEqualMemberAmountJson(memberIds)
                memberIds.size == 1 && memberIds[0] != defaultMemberId -> buildEqualMemberAmountJson(memberIds)
                else -> null
            }
            val rawFreq = r.int("type", default = 2)
            val remappedFreq = when (rawFreq) {
                5 -> 6 // Xiaoxing 5=weekdays -> Starroad 6
                6 -> 7 // Xiaoxing 6=legal workday -> Starroad 7
                7 -> 5 // Xiaoxing 7=custom days -> Starroad 5
                else -> rawFreq
            }
            val cycleFeeCents = r.cents("handleFee").takeIf { it != 0L }
                ?: Money.yuanToCents(dataObj?.double("n") ?: 0.0)
            val planName = remark?.takeIf { it.isNotBlank() }
                ?: small?.name?.takeIf { it.isNotBlank() }
                ?: big?.name?.takeIf { it.isNotBlank() }
                ?: "周期计划 #$id"
            CyclePlanEntity(
                id = id,
                bookId = bookId,
                cycleType = r.int("cycleType").coerceIn(0, 3),
                name = planName,
                detailType = detailType.coerceIn(0, 3),
                isNotInclude = dataObj?.boolInt("t") ?: 0,
                amountCents = Money.yuanToCents(amountYuan),
                currencyId = remapCurrencyId(dataObj?.int("h") ?: 0),
                bigTypeId = bigId,
                bigTypeName = big?.name,
                smallTypeId = smallId,
                smallTypeName = small?.name,
                accountId = accountId,
                account2Id = account2Id,
                tagId = tagId,
                tagName = tagName,
                shopId = shopId,
                shopName = shopById[shopId]?.name,
                remark = remark,
                frequencyType = remappedFreq,
                customIntervalDays = r.int("num", default = 1).coerceAtLeast(1),
                startTimeMs = startTimeMs,
                nextRunTimeMs = nextRunTimeMs,
                endMode = r.int("endMode"),
                endTimeMs = r.long("endTime"),
                totalCount = r.int("executeCount"),
                executedCount = r.int("addCount"),
                handlingFeeCents = cycleFeeCents,
                handlingFeeMode = r.int("handleFeeType"),
                feeInCreditLimit = r.boolInt("handleFeeInLimit"),
                includeRemainingInAccount = if (r.boolInt("notIncludeSum") != 0) 0 else 1,
                remainderMode = r.int("recentType"),
                isPaused = r.boolInt("isPause"),
                isDeleted = 0,
                createdAtMs = 0L,
                updatedAtMs = 0L,
                isReimbursement = dataObj?.boolInt("i") ?: 0,
                bx = dataObj?.int("j") ?: 0,
                isPre = dataObj?.boolInt("s") ?: 0,
                interestCents = Money.yuanToCents(dataObj?.double("r") ?: 0.0),
                preferentialCents = Money.yuanToCents(dataObj?.double("v") ?: 0.0),
                memberAmount = resolvedMemberAmount,
                tagIds = tagIds.joinToString(",").ifEmpty { null },
                overrideAccountAmountCents = Money.yuanToCents(dataObj?.double("x") ?: 0.0),
                overrideAccount2AmountCents = Money.yuanToCents(dataObj?.double("y") ?: 0.0),
                outIncludeHandlingFee = if (dataObj?.containsKey("o") == true) dataObj.boolInt("o") else 1,
            )
        }

        // ConfigEntity -> app_config (+ legacy lock detection)
        val configRow = records["ConfigEntity"].orEmpty().firstOrNull()
        val configMap = DatabaseSeeder.defaultConfigEntries()
            .associate { it.key to it.value }
            .toMutableMap()
        configMap[DatabaseSeeder.KEY_DEFAULT_BOOK_SEEDED] = "1"

        var validBookId = activeBookIds.minOrNull() ?: 1L
        if (configRow != null) {
            val defaultBook = configRow.long("defaultBookId")
            validBookId = if (defaultBook > 0L && defaultBook in activeBookIds) {
                defaultBook
            } else {
                activeBookIds.minOrNull() ?: 1L
            }
            val monthStart = configRow.int("monthStart").let { if (it in 1..28) it else 1 }
            // Xiaoxing stores weekStart as 0=Sun, 1=Mon..6=Sat (per xxjz-lch-standard/1.0 §7.1);
            // Starroad uses 1=Mon..7=Sun.
            val rawWeekStart = configRow.int("weekStart")
            val weekStart = when (rawWeekStart) {
                0 -> 7
                in 1..6 -> rawWeekStart
                else -> 1
            }
            configMap[DatabaseSeeder.KEY_CURRENT_BOOK_ID] = validBookId.toString()
            configMap[DatabaseSeeder.KEY_MONTH_START] = monthStart.toString()
            configMap[DatabaseSeeder.KEY_WEEK_START] = weekStart.toString()
            val rawDefaultAccount = configRow.long("defaultAccountId")
            val validDefaultAccount = if (rawDefaultAccount in activeAccountIds) rawDefaultAccount else 0L
            configMap[DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID] = validDefaultAccount.toString()
        }

        // ChartSummaryEntity -> app_config (`chart_summary:<bookId>:<key>`)
        var chartSummaryCount = 0
        for (r in records["ChartSummaryEntity"].orEmpty()) {
            val periodKey = r.str("key")?.trim().orEmpty()
            val text = r.str("value")?.trim().orEmpty()
            val bookId = r.long("bookId").takeIf { it > 0L } ?: validBookId
            if (periodKey.isNotEmpty() && text.isNotEmpty()) {
                val normalized = normalizeChartSummaryKey(periodKey)
                configMap["chart_summary:$bookId:$normalized"] = text
                if (normalized != periodKey) {
                    configMap["chart_summary:$bookId:$periodKey"] = text
                }
                chartSummaryCount++
            }
        }

        // SearchHistoryEntity -> app_config (`search_history_json`)
        val searchHistoryTerms = records["SearchHistoryEntity"].orEmpty()
            .sortedByDescending { it.long("time").takeIf { t -> t > 0L } ?: it.long("id") }
            .mapNotNull { r ->
                (r.str("text") ?: r.str("name") ?: r.str("key") ?: r.str("content"))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            .distinct()
            .take(20)
        if (searchHistoryTerms.isNotEmpty()) {
            configMap[DatabaseSeeder.KEY_SEARCH_HISTORY] = JSON.encodeToString(searchHistoryTerms)
        }

        // ItemTypeAccountMapEntity / ItemTypeMemberMapEntity / ItemTypeShopMapEntity -> app_config (`category_defaults_json`)
        val activeMemberIds = members.filter { it.isDeleted == 0 }.mapTo(HashSet()) { it.id }
        val activeShopIds = shops.filter { it.isDeleted == 0 }.mapTo(HashSet()) { it.id }
        val catDefaultsMap = buildCategoryDefaultsJson(
            accountMaps = records["ItemTypeAccountMapEntity"].orEmpty(),
            memberMaps = records["ItemTypeMemberMapEntity"].orEmpty(),
            memberRels = relations["ItemTypeMemberMapEntity.members"].orEmpty(),
            shopMaps = records["ItemTypeShopMapEntity"].orEmpty(),
            activeAccountIds = activeAccountIds,
            activeMemberIds = activeMemberIds,
            activeShopIds = activeShopIds,
        )
        if (catDefaultsMap.isNotEmpty()) {
            configMap[DatabaseSeeder.KEY_CATEGORY_DEFAULTS] = JsonObject(catDefaultsMap).toString()
        }

        // Detect and discard any legacy gesture-lock / fingerprint settings from ConfigEntity or AppConfigEntity.
        val appConfigRows = records["AppConfigEntity"].orEmpty()
        val legacyLockDiscarded = detectLegacyLock(configRow, appConfigRows)
        if (legacyLockDiscarded) {
            warnings += "检测到旧版九宫格应用锁/指纹配置，已丢弃且未启用"
        }

        // Extract Xiaoxing settings patch for PreferencesStore
        val defaultBookEntity = books.firstOrNull { it.id == validBookId }
        val importedSettings = extractImportedSettings(
            configRow = configRow,
            defaultBook = defaultBookEntity,
            appConfigRows = appConfigRows,
            restartRow = records["DetailRestartConfig"].orEmpty().firstOrNull(),
            commonRemarkRows = records["CommonRemarkEntity"].orEmpty(),
        )
        importedSettings.tagDefaultMulti?.let { flag ->
            configMap[DatabaseSeeder.KEY_TAG_MULTI] = if (flag) "1" else "0"
        }
        if (configRow == null) {
            importedSettings.calendarWeekStart?.let { ws ->
                configMap[DatabaseSeeder.KEY_WEEK_START] = ws.coerceIn(1, 7).toString()
            }
        }

        // Residuals: non-mapped entities (skipping Xiaoxing AutoAccounting rules per Tally migration) + raw ConfigEntity JSON
        val residuals = mutableListOf<ImportResidualEntity>()
        val autoRuleRecords = 0
        for ((entityName, rows) in records) {
            if (entityName in MAPPED_ENTITIES && entityName != "ConfigEntity") continue
            if (entityName in AUTO_ACCOUNTING_ENTITIES) continue
            for (row in rows) {
                val id = row.long("id")
                residuals += ImportResidualEntity(
                    entityName = entityName,
                    recordId = id,
                    payloadJson = row.toString(),
                    importedAtMs = importedAtMs,
                )
            }
        }

        val mappedCount = records.entries
            .filter { it.key in MAPPED_ENTITIES }
            .sumOf { it.value.size }

        val countsJson = buildString {
            append('{')
            val parts = mutableListOf<String>()
            records.forEach { (k, v) -> parts += "\"${escapeJson(k)}\":${v.size}" }
            parts += "\"_relation_pairs\":${snapshot.totalRelationPairs}"
            parts += "\"_templates\":${templates.size}"
            parts += "\"_cycle_plans\":${cyclePlans.size}"
            parts += "\"_chart_summaries\":$chartSummaryCount"
            parts += "\"_synced_settings\":${importedSettings.syncedSettingCount}"
            parts += "\"_auto_rules\":$autoRuleRecords"
            parts += "\"_residual_rows\":${residuals.size}"
            parts += "\"_warnings\":${warnings.size}"
            parts += "\"_legacy_lock_discarded\":$legacyLockDiscarded"
            append(parts.joinToString(","))
            append('}')
        }

        val importLog = ImportLogEntity(
            fileName = fileName,
            sourceVersion = sourceVersion,
            importedAtMs = importedAtMs,
            statsJson = countsJson,
        )

        val autoAccountMaps = records["AutoAccountMapEntity"].orEmpty().mapNotNull { row ->
            val kw = row.str("text")?.trim().orEmpty()
            val accId = row.long("accountId")
            if (kw.isNotEmpty() && accId in activeAccountIds) kw to accId else null
        }

        return MappedLchData(
            configEntries = configMap.entries.map { AppConfigEntity(it.key, it.value) },
            currencies = finalCurrencies,
            books = books,
            accountGroups = accountGroups,
            accounts = accounts,
            categoryBigs = categoryBigs,
            categorySmalls = categorySmalls,
            tagGroups = tagGroups,
            tags = tags,
            shopGroups = shopGroups,
            shops = shops,
            members = members,
            detailLinks = detailLinks,
            locations = locations,
            details = details,
            budgetGroups = budgetGroups,
            budgetItems = budgetItems,
            budgetFilters = budgetFilters,
            templates = templates,
            cyclePlans = cyclePlans,
            residuals = residuals,
            autoAccountMaps = autoAccountMaps,
            importedSettings = importedSettings,
            importLog = importLog,
            totalRecords = snapshot.totalRecords,
            mappedRecords = mappedCount,
            residualRecords = residuals.size,
            detailTotal = details.size,
            detailActive = details.count { it.isDeleted == 0 },
            relationPairCount = snapshot.totalRelationPairs,
            chartSummaryCount = chartSummaryCount,
            autoRuleRecords = autoRuleRecords,
            warningCount = warnings.size,
            warnings = warnings,
            legacyLockDiscarded = legacyLockDiscarded,
        )
    }

    private fun buildEqualMemberAmountJson(memberIds: List<Long>, totalAbsCents: Long = 0L): String {
        val count = memberIds.size.coerceAtLeast(1)
        val each = if (totalAbsCents > 0L) totalAbsCents / count else 0L
        val rem = if (totalAbsCents > 0L) totalAbsCents - each * count else 0L
        val items = memberIds.mapIndexed { idx, mid ->
            val cents = each + if (idx == 0) rem else 0L
            JsonObject(
                mapOf(
                    "memberId" to JsonPrimitive(mid),
                    "amount" to JsonPrimitive(cents / 100.0),
                    "custom" to JsonPrimitive(false),
                ),
            )
        }
        return JsonObject(mapOf("data" to JsonArray(items))).toString()
    }

    private fun attachRelationIds(row: JsonObject, key: String, ids: List<Long>?): JsonObject {
        if (ids.isNullOrEmpty()) return row
        val merged = LinkedHashMap<String, JsonElement>(row.size + 1)
        merged.putAll(row)
        merged[key] = JsonArray(ids.map { JsonPrimitive(it) })
        return JsonObject(merged)
    }

    private fun buildCategoryDefaultsJson(
        accountMaps: List<JsonObject>,
        memberMaps: List<JsonObject>,
        memberRels: Map<Long, List<Long>>,
        shopMaps: List<JsonObject>,
        activeAccountIds: Set<Long>,
        activeMemberIds: Set<Long>,
        activeShopIds: Set<Long>,
    ): Map<String, JsonElement> {
        val byCat = LinkedHashMap<Long, LinkedHashMap<String, JsonElement>>()
        for (r in accountMaps) {
            val catId = r.long("id")
            val accId = r.long("accountId")
            if (catId > 0L && accId > 0L && accId in activeAccountIds) {
                byCat.getOrPut(catId) { LinkedHashMap() }["accountId"] = JsonPrimitive(accId)
            }
        }
        for (r in memberMaps) {
            val catId = r.long("id")
            val mids = memberRels[catId].orEmpty().filter { it in activeMemberIds }
            if (catId > 0L && mids.isNotEmpty()) {
                byCat.getOrPut(catId) { LinkedHashMap() }["memberIds"] = JsonArray(mids.map { JsonPrimitive(it) })
            }
        }
        for ((catId, rawMids) in memberRels) {
            val mids = rawMids.filter { it in activeMemberIds }
            if (catId > 0L && mids.isNotEmpty()) {
                byCat.getOrPut(catId) { LinkedHashMap() }
                    .putIfAbsent("memberIds", JsonArray(mids.map { JsonPrimitive(it) }))
            }
        }
        for (r in shopMaps) {
            val catId = r.long("id")
            val shopId = r.long("shopId")
            if (catId > 0L && shopId > 0L && shopId in activeShopIds) {
                byCat.getOrPut(catId) { LinkedHashMap() }["shopId"] = JsonPrimitive(shopId)
            }
        }
        return byCat.entries.associate { (catId, obj) -> catId.toString() to JsonObject(obj) }
    }

    private fun extractImportedSettings(
        configRow: JsonObject?,
        defaultBook: BookEntity?,
        appConfigRows: List<JsonObject>,
        restartRow: JsonObject?,
        commonRemarkRows: List<JsonObject>,
    ): ImportedLchSettings {
        val kv = LinkedHashMap<String, String>()
        for (r in appConfigRows) {
            val k = r.str("key")?.trim().orEmpty()
            val v = r.str("value")?.trim()
            if (k.isNotEmpty() && v != null && !LEGACY_LOCK_KEY_PATTERN.containsMatchIn(k)) {
                kv[k] = v
            }
        }

        fun kvBool(key: String): Boolean? = when (kv[key]?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }

        fun kvInt(key: String): Int? = kv[key]?.toIntOrNull()

        // Book dataConfig or fallback ConfigEntity.voiceMapData -> h1/h2/h3 (Xiaoxing metric IDs -> Starroad HomeMetric IDs)
        val dataConfigObj = (defaultBook?.dataConfig ?: configRow?.str("voiceMapData"))?.let { raw ->
            runCatching { JSON.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        }
        val m1 = dataConfigObj?.get("h1")?.let { (it as? JsonPrimitive)?.intOrNull }?.let(::mapXiaoxingMetricId)
        val m2 = dataConfigObj?.get("h2")?.let { (it as? JsonPrimitive)?.intOrNull }?.let(::mapXiaoxingMetricId)
        val m3 = dataConfigObj?.get("h3")?.let { (it as? JsonPrimitive)?.intOrNull }?.let(::mapXiaoxingMetricId)

        val homeOrder = configRow?.str("homeOrder")?.let(::parseHomeModuleOrder)
        val chartOrder = configRow?.str("chartOrder")?.let(::parseChartCardOrder)
        val quickEntries = kv["home_quick_entry"]?.let(::parseHomeQuickEntries)
        val actionPair = configRow?.str("detailAction")?.let(::parseDetailActions)

        val restartSet = restartRow?.let { r ->
            buildSet {
                if (r.boolInt("clearAmount") != 0) add(RestartResetKeys.AMOUNT)
                if (r.boolInt("clearRemark") != 0) add(RestartResetKeys.REMARK)
                if (r.boolInt("clearImage") != 0) add(RestartResetKeys.IMAGE)
                if (r.boolInt("clearDate") != 0) add(RestartResetKeys.DATE)
                if (r.boolInt("clearTag") != 0) add(RestartResetKeys.TAG)
                if (r.boolInt("clearMember") != 0) add(RestartResetKeys.MEMBER)
                if (r.boolInt("clearShop") != 0) add(RestartResetKeys.SHOP)
            }
        }

        val commonRemarks = commonRemarkRows
            .sortedBy { it.long("order") }
            .mapNotNull { it.str("remark")?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .distinct()
            .takeIf { it.isNotEmpty() }

        return ImportedLchSettings(
            metric1Id = m1,
            metric2Id = m2,
            metric3Id = m3,
            recentCount = kvInt("home_detail_count")?.takeIf { it in 4..6 },
            pullRefreshAction = configRow?.get("homeRefresh")
                ?.let { (it as? JsonPrimitive)?.intOrNull }
                ?.takeIf { it in 0..4 },
            showBudgetCard = configRow?.get("hideBudgetItem")?.let { configRow.boolInt("hideBudgetItem") == 0 },
            hideBudgetMore = kvBool("hide_budget_more"),
            coverClickToBook = kvBool("click_cover_to_book"),
            showQuickEntry = kvBool("home_show_quick_entry")
                ?: homeOrder?.let { HomeModuleIds.QUICK_ENTRY in it }
                ?: configRow?.get("hideQuickEntry")?.let { configRow.boolInt("hideQuickEntry") == 0 },
            homeModuleOrder = homeOrder,
            homeQuickEntries = quickEntries,
            chartCardOrder = chartOrder,
            chartShowSummary = kvBool("chart_summary"),
            showCheckState = kvBool("item_show_rec"),
            showAccount = kvBool("item_show_account"),
            showRemark = kvBool("item_show_remark"),
            showTag = kvBool("item_show_tag"),
            useThousandSeparator = kvBool("item_show_micrometer"),
            showImage = kvBool("item_show_image"),
            showMember = kvBool("item_show_member"),
            showShop = kvBool("item_show_shop"),
            remarkSingleLine = kvBool("item_remark_single"),
            showBigCategory = kvBool("item_show_type"),
            hideSystemDetails = kvBool("hide_system_type"),
            showRecordTime = kvBool("hide_time")?.let { !it },
            shortDate = kvBool("date_format"),
            expenseRedIncomeGreen = kvBool("theme_amount"),
            navOrderPreset = kvInt("bottom_bar_style")?.takeIf { it in 0..2 },
            incomeBigCategory = kvBool("income_type"),
            accountSortMode = configRow?.get("accountSort")
                ?.let { (it as? JsonPrimitive)?.intOrNull }
                ?.let { raw ->
                    // Xiaoxing: 0=custom, 1=amount_asc, 2=amount_desc
                    // Starroad: 0=custom, 1=balance desc, 2=balance asc
                    when (raw) {
                        0 -> 0
                        1 -> 2
                        2 -> 1
                        else -> null
                    }
                },
            reimburseShowOnAccount = configRow?.get("bxNotShow")?.let { configRow.boolInt("bxNotShow") == 0 },
            reimburseIncludeInNetAssets = configRow?.get("bxNotInclude")?.let { configRow.boolInt("bxNotInclude") == 0 },
            keypadShowOperatorsByDefault = kvBool("keyboard_show_calculate"),
            keypadHaptic = kvBool("haptic"),
            keypadReverseDigits = kvBool("keyboard_desc"),
            keypadSizeLarge = kvBool("keyboard_large"),
            commonCategoryCount = kvInt("type_count")?.takeIf { it in setOf(8, 12, 16) },
            fabPosition = kvInt("fab_position")?.takeIf { it in 0..2 },
            showCommonRemark = kvBool("remark_common"),
            commonRemarks = commonRemarks,
            restartResetItems = restartSet,
            actionOptionsRow1 = actionPair?.first,
            actionOptionsRow2 = actionPair?.second,
            creditRepayReminderEnabled = kvBool("notify_credit"),
            excludeFromRecents = kvBool("remove_recent"),
            tagDefaultMulti = kvBool("tag_multi"),
            copyKeepTime = kvBool("copy_save_time"),
            autoDeleteAlbumPhoto = kvBool("image_auto_delete"),
            hideTagNone = kvBool("hide_tag_none"),
            hideShopNone = kvBool("hide_shop_none"),
            borrowDueReminderEnabled = kvBool("notify_borrow"),
            calendarWeekStart = configRow?.get("weekStart")
                ?.let { (it as? JsonPrimitive)?.intOrNull }
                ?.let { raw ->
                    when (raw) {
                        0 -> 7 // Sunday
                        in 1..6 -> raw // Monday..Saturday
                        else -> null
                    }
                }
                ?: kvInt("calendar_week_start")?.let { raw ->
                    // Xiaoxing DetailCalendarActivity stores ISO weekday 1=Mon, 6=Sat, 7=Sun (0=Sun fallback).
                    when (raw) {
                        0 -> 7
                        in 1..7 -> raw
                        else -> null
                    }
                },
            linkPriorityView = kvBool("click_detail_to_link"),
            autoChannelTag = kvBool("auto_channel_tag"),
        )
    }

    /**
     * Maps Xiaoxing `ConfigEntity` home header metric IDs (0..23) onto Starroad's [HomeMetric.id].
     * Xiaoxing assigns 9..23 in a different order than Starroad's enum (e.g. NET_ASSETS is 13 in
     * Xiaoxing vs 18 in Starroad; WEEK_EXPENSE is 16 in Xiaoxing vs 9 in Starroad).
     */
    internal fun mapXiaoxingMetricId(raw: Int): Int? = when (raw) {
        0 -> HomeMetric.TODAY_EXPENSE.id
        1 -> HomeMetric.TODAY_INCOME.id
        2 -> HomeMetric.TODAY_BALANCE.id
        3 -> HomeMetric.MONTH_EXPENSE.id
        4 -> HomeMetric.MONTH_INCOME.id
        5 -> HomeMetric.MONTH_BALANCE.id
        6 -> HomeMetric.YEAR_EXPENSE.id
        7 -> HomeMetric.YEAR_INCOME.id
        8 -> HomeMetric.YEAR_BALANCE.id
        9 -> HomeMetric.REMAINING_BUDGET.id
        10 -> HomeMetric.REMAINING_DAILY_BUDGET.id
        11 -> HomeMetric.DAILY_AVG_EXPENSE.id
        12 -> HomeMetric.DAILY_AVG_INCOME.id
        13 -> HomeMetric.NET_ASSETS.id
        14 -> HomeMetric.TOTAL_ASSETS.id
        15 -> HomeMetric.TOTAL_LIABILITIES.id
        16 -> HomeMetric.WEEK_EXPENSE.id
        17 -> HomeMetric.WEEK_INCOME.id
        18 -> HomeMetric.WEEK_BALANCE.id
        19 -> HomeMetric.DAILY_AVG_BALANCE.id
        20 -> HomeMetric.ALL_EXPENSE.id
        21 -> HomeMetric.ALL_INCOME.id
        22 -> HomeMetric.ALL_BALANCE.id
        23 -> HomeMetric.TODAY_BUDGET.id
        else -> null
    }

    private val YEAR_KEY_REGEX = Regex("""^(\d{4})$""")
    private val MONTH_KEY_REGEX = Regex("""^(\d{4})-(\d{1,2})$""")

    internal fun normalizeChartSummaryKey(raw: String): String {
        val t = raw.trim()
        YEAR_KEY_REGEX.matchEntire(t)?.let { return "${it.groupValues[1]}年" }
        MONTH_KEY_REGEX.matchEntire(t)?.let { return "${it.groupValues[1]}年${it.groupValues[2].toInt()}月" }
        return t
    }

    private fun parseHomeModuleOrder(raw: String): List<String>? = runCatching {
        val root = JSON.parseToJsonElement(raw) as? JsonObject ?: return null
        val arr = root["list"] as? JsonArray ?: return null
        val mapped = arr
            .mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val type = obj.int("type", default = -1)
                val order = obj.int("order", default = 0)
                val id = when (type) {
                    0 -> HomeModuleIds.DETAIL_LIST
                    2 -> HomeModuleIds.BUDGET
                    3 -> HomeModuleIds.QUICK_ENTRY
                    4 -> HomeModuleIds.EXPENSE_CHART
                    5 -> HomeModuleIds.INCOME_CHART
                    6 -> HomeModuleIds.COMPARE_CHART
                    7 -> HomeModuleIds.REPORT_SUMMARY
                    8 -> HomeModuleIds.TODAY_CALENDAR
                    else -> null
                } ?: return@mapNotNull null
                order to id
            }
            .sortedBy { it.first }
            .map { it.second }
            .filter { it in HomeModuleIds.activeModules }
            .distinct()
        if (mapped.isEmpty()) null else HomeModuleIds.normalizeOrder(mapped)
    }.getOrNull()

    private fun parseChartCardOrder(raw: String): List<String>? = runCatching {
        val root = JSON.parseToJsonElement(raw) as? JsonObject ?: return null
        val arr = root["list"] as? JsonArray ?: return null
        val mapped = arr
            .mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val type = obj.int("type", default = -1)
                val order = obj.int("order", default = 0)
                val id = when (type) {
                    4 -> ChartCardIds.EXPENSE
                    5 -> ChartCardIds.INCOME
                    6 -> ChartCardIds.COMPARE
                    7 -> ChartCardIds.SUMMARY
                    else -> null
                } ?: return@mapNotNull null
                order to id
            }
            .sortedBy { it.first }
            .map { it.second }
            .distinct()
        if (mapped.isEmpty()) null else (mapped + ChartCardIds.defaultOrder).distinct()
    }.getOrNull()

    private fun parseHomeQuickEntries(raw: String): List<String>? = runCatching {
        val el = JSON.parseToJsonElement(raw)
        val arr = when (el) {
            is JsonArray -> el
            is JsonObject -> el["list"] as? JsonArray
            else -> null
        } ?: return null
        val mapped = arr.mapNotNull { item ->
            when (val id = (item as? JsonPrimitive)?.intOrNull) {
                0 -> HomeQuickEntryIds.CALENDAR
                1 -> HomeQuickEntryIds.ADD_DETAIL
                2 -> HomeQuickEntryIds.BUDGET
                3 -> HomeQuickEntryIds.TEMPLATE
                4 -> HomeQuickEntryIds.CYCLE
                5, 6 -> HomeQuickEntryIds.PRE
                7 -> HomeQuickEntryIds.REIMBURSE
                9, 10 -> HomeQuickEntryIds.BACKUP
                11 -> HomeQuickEntryIds.RECYCLE
                103 -> HomeQuickEntryIds.DETAIL_LIST
                in 300..317 -> HomeQuickEntryIds.ACCOUNT_CHART
                else -> null
            }
        }.distinct()
        mapped.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun parseDetailActions(raw: String): Pair<List<DetailActionOption>, List<DetailActionOption>>? = runCatching {
        val root = JSON.parseToJsonElement(raw) as? JsonObject ?: return null
        val groups = root["list"] as? JsonArray ?: return null
        fun mapActionId(type: Int): String? = when (type) {
            0 -> DetailActionIds.DATE
            1 -> DetailActionIds.TIME
            2 -> DetailActionIds.MEMBER
            3 -> DetailActionIds.TAG
            4 -> DetailActionIds.SHOP
            5 -> DetailActionIds.DISCOUNT
            6 -> DetailActionIds.BORROW_DATE
            7 -> DetailActionIds.CURRENCY
            8 -> DetailActionIds.REIMBURSE
            9 -> DetailActionIds.REFUND
            10 -> DetailActionIds.INSTALLMENT
            11 -> DetailActionIds.RECEIVABLE
            12 -> DetailActionIds.NOT_INCLUDE
            else -> null
        }

        val seen = HashSet<String>()
        fun parseGroup(idx: Int, defaults: List<DetailActionOption>): List<DetailActionOption> {
            val g = groups.getOrNull(idx) as? JsonObject
            val items = g?.get("items") as? JsonArray
            val parsed = items?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val id = mapActionId(obj.int("type", default = -1)) ?: return@mapNotNull null
                val order = obj.int("order", default = 0)
                val visible = obj.boolInt("hide") == 0
                order to DetailActionOption(id, visible)
            }?.sortedBy { it.first }
                ?.map { it.second }
                ?.filter { seen.add(it.id) }
                .orEmpty()
            val fallback = defaults.filter { seen.add(it.id) }
            return if (parsed.isEmpty()) fallback else parsed + fallback
        }

        val row1 = parseGroup(0, DetailActionIds.defaultRow1)
        val row2 = parseGroup(1, DetailActionIds.defaultRow2)
        row1 to row2
    }.getOrNull()

    /**
     * Parses ObjectBox `IdListConvert` format (`"[12]#[45]"`).
     * Returns empty list for null/blank, or `null` if malformed.
     */
    internal fun parseBudgetFilterIds(raw: String?): List<Long>? {
        if (raw.isNullOrBlank()) return emptyList()
        val result = LinkedHashSet<Long>()
        val parts = raw.split('#')
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            if (!trimmed.startsWith('[') || !trimmed.endsWith(']')) return null
            val num = trimmed.substring(1, trimmed.length - 1).toLongOrNull() ?: return null
            result += num
        }
        return result.toList()
    }

    private fun detectLegacyLock(
        configRow: JsonObject?,
        appConfigRows: List<JsonObject>,
    ): Boolean {
        if (configRow != null) {
            for ((k, v) in configRow) {
                if (!LEGACY_LOCK_KEY_PATTERN.containsMatchIn(k)) continue
                if (isTruthyOrNonEmpty(v)) return true
            }
        }
        for (row in appConfigRows) {
            val k = row.str("key").orEmpty()
            if (!LEGACY_LOCK_KEY_PATTERN.containsMatchIn(k)) continue
            val v = row["value"]
            if (v != null && isTruthyOrNonEmpty(v)) return true
        }
        return false
    }

    private fun isTruthyOrNonEmpty(el: JsonElement): Boolean = when (el) {
        is JsonNull -> false
        is JsonPrimitive -> {
            val s = el.content.trim()
            s.isNotEmpty() && s != "0" && !s.equals("false", ignoreCase = true)
        }
        is JsonArray -> el.isNotEmpty()
        is JsonObject -> el.isNotEmpty()
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.content
    }

    private fun JsonObject.long(key: String, default: Long = 0L): Long {
        val p = this[key] as? JsonPrimitive ?: return default
        return p.longOrNull ?: p.content.toLongOrNull() ?: default
    }

    private fun JsonObject.int(key: String, default: Int = 0): Int {
        val p = this[key] as? JsonPrimitive ?: return default
        return p.intOrNull ?: p.content.toIntOrNull() ?: default
    }

    private fun JsonObject.double(key: String, default: Double = 0.0): Double {
        val p = this[key] as? JsonPrimitive ?: return default
        return p.doubleOrNull ?: p.content.toDoubleOrNull() ?: default
    }

    private fun JsonObject.boolInt(key: String): Int {
        val p = this[key] as? JsonPrimitive ?: return 0
        p.booleanOrNull?.let { return if (it) 1 else 0 }
        val s = p.content
        return if (s == "1" || s.equals("true", ignoreCase = true)) 1 else 0
    }

    private fun JsonObject.cents(key: String): Long {
        val p = this[key] as? JsonPrimitive ?: return 0L
        val d = p.doubleOrNull ?: p.content.toDoubleOrNull() ?: return 0L
        return Money.yuanToCents(d)
    }

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"")
}
