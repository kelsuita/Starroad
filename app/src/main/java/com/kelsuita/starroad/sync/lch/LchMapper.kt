package com.kelsuita.starroad.sync.lch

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
import com.kelsuita.starroad.domain.Money
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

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
    val residuals: List<ImportResidualEntity>,
    val importLog: ImportLogEntity,
    val totalRecords: Int,
    val mappedRecords: Int,
    val residualRecords: Int,
    val detailTotal: Int,
    val detailActive: Int,
    val warningCount: Int,
    val warnings: List<String>,
    val legacyLockDiscarded: Boolean,
)

/**
 * Maps an [ObjectBoxSnapshot] (Xiaoxing 4.0.8) onto Starroad Room entities,
 * strictly following `replica/04_导入映射_小星到新库.md`.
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
    )

    private val SYSTEM_SMALL_NAMES = setOf("账户互转", "信用还款")
    private val LEGACY_LOCK_KEY_PATTERN = Regex("""(lock|gesture|pattern|fingerprint|biometric)""", RegexOption.IGNORE_CASE)

    fun map(
        snapshot: ObjectBoxSnapshot,
        fileName: String,
        sourceVersion: String,
        importedAtMs: Long = System.currentTimeMillis(),
    ): MappedLchData {
        val records = snapshot.recordsByEntity
        val warnings = mutableListOf<String>()

        val books = records["AccountBookEntity"].orEmpty().map { r ->
            BookEntity(
                id = r.long("id"),
                name = r.str("name").orEmpty(),
                icon = r.str("icon"),
                currencyId = r.int("currency"),
                monthStart = r.int("monthStart"),
                useCount = r.long("useCount"),
                theme = r.int("theme"),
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

        val currencies = records["CurrencyEntity"].orEmpty().map { r ->
            CurrencyEntity(
                id = r.long("id"),
                code = r.str("code").orEmpty(),
                name = r.str("name").orEmpty(),
                rate = r.double("rate", default = 1.0),
                isAuto = r.boolInt("auto"),
                isCustom = r.boolInt("custom"),
                isUsed = r.boolInt("use"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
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
                currencyId = r.int("currency"),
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
            )
        }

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

        val tagGroups = records["TagGroupEntity"].orEmpty().map { r ->
            TagGroupEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                name = r.str("name").orEmpty(),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }

        val tags = records["TagEntity"].orEmpty().map { r ->
            TagEntity(
                id = r.long("id"),
                bookId = r.long("bookId"),
                groupId = r.long("groupId"),
                name = r.str("name").orEmpty(),
                color = r.int("color"),
                isMark = r.boolInt("isMark"),
                markOrder = r.long("markOrder"),
                sortOrder = r.long("order"),
                isDeleted = r.boolInt("isDelete"),
            )
        }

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

        val activeBookIds = books.filter { it.isDeleted == 0 }.map { it.id }.toSet()
        var deletedBookDetailWarned = 0

        val details = records["DetailEntity"].orEmpty().map { r ->
            val bookId = r.long("accountBookId")
            if (bookId !in activeBookIds) deletedBookDetailWarned++
            val tagName = r.str("tagName")
            val resolvedTagId = if (!tagName.isNullOrBlank()) tagLookup[bookId to tagName] ?: 0L else 0L
            val dt = r.int("detailType").coerceIn(0, 4)
            DetailEntity(
                id = r.long("id"),
                bookId = bookId,
                timeMs = r.long("time"),
                detailType = dt,
                source = r.int("from"),
                amountCents = r.cents("amount"),
                baseCurrencyId = r.int("baseCurrency"),
                currencyId = r.int("currency"),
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
                bigTypeId = r.long("typeId"),
                bigTypeName = r.str("typeName"),
                smallTypeId = r.long("itemTypeId"),
                smallTypeName = r.str("itemTypeName"),
                tagId = resolvedTagId,
                tagName = tagName,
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
                memberAmount = r.str("memberAmount"),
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

        // ConfigEntity -> app_config (+ legacy lock detection)
        val configRow = records["ConfigEntity"].orEmpty().firstOrNull()
        val configMap = DatabaseSeeder.defaultConfigEntries()
            .associate { it.key to it.value }
            .toMutableMap()

        if (configRow != null) {
            val defaultBook = configRow.long("defaultBookId")
            val validBookId = if (defaultBook > 0L && defaultBook in activeBookIds) {
                defaultBook
            } else {
                activeBookIds.minOrNull() ?: 1L
            }
            val monthStart = configRow.int("monthStart").let { if (it in 1..28) it else 1 }
            // Xiaoxing stores weekStart as 0=Mon..6=Sun; Starroad uses 1=Mon..7=Sun.
            val rawWeekStart = configRow.int("weekStart")
            val weekStart = if (rawWeekStart in 0..6) rawWeekStart + 1 else 1
            configMap[DatabaseSeeder.KEY_CURRENT_BOOK_ID] = validBookId.toString()
            configMap[DatabaseSeeder.KEY_MONTH_START] = monthStart.toString()
            configMap[DatabaseSeeder.KEY_WEEK_START] = weekStart.toString()
            configMap[DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID] = configRow.long("defaultAccountId").toString()
        }

        // Detect and discard any legacy gesture-lock / fingerprint settings from ConfigEntity or AppConfigEntity.
        val legacyLockDiscarded = detectLegacyLock(configRow, records["AppConfigEntity"].orEmpty())
        if (legacyLockDiscarded) {
            warnings += "检测到旧版九宫格应用锁/指纹配置，已丢弃且未启用"
        }

        // Residuals: all non-mapped entities + raw ConfigEntity JSON
        val residuals = mutableListOf<ImportResidualEntity>()
        for ((entityName, rows) in records) {
            if (entityName in MAPPED_ENTITIES && entityName != "ConfigEntity") continue
            for (row in rows) {
                residuals += ImportResidualEntity(
                    entityName = entityName,
                    recordId = row.long("id"),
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

        return MappedLchData(
            configEntries = configMap.entries.map { AppConfigEntity(it.key, it.value) },
            currencies = currencies,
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
            residuals = residuals,
            importLog = importLog,
            totalRecords = snapshot.totalRecords,
            mappedRecords = mappedCount,
            residualRecords = residuals.size,
            detailTotal = details.size,
            detailActive = details.count { it.isDeleted == 0 },
            warningCount = warnings.size,
            warnings = warnings,
            legacyLockDiscarded = legacyLockDiscarded,
        )
    }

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
