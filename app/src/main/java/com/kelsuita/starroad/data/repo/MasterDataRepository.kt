package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.ShopGroupEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountCurrencyRules
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.RecycleBinRules
import com.kelsuita.starroad.domain.TagCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Pure domain guards reusable by unit tests and [MasterDataRepository].
 */
object MasterDataRules {
    const val CUSTOM_CURRENCY_ID_BASE = 10_000L

    fun nextCustomCurrencyId(currentMaxCustomId: Long): Long =
        maxOf(CUSTOM_CURRENCY_ID_BASE, currentMaxCustomId + 1L)

    fun canDeleteBook(activeBookCount: Int): Boolean = activeBookCount > 1

    fun canDeleteMember(member: MemberEntity): Boolean = member.isDefault == 0

    fun canDeleteCurrency(currency: CurrencyEntity): Boolean = currency.isCustom != 0 && currency.id != 0L

    /**
     * Returns active currencies eligible for selection in account/book/detail pickers:
     * CNY (id=0), any currency marked as enabled (`isUsed != 0`), and the currently
     * selected currency (so editing an item using a disabled currency never drops it).
     */
    fun selectableCurrencies(
        currencies: Collection<CurrencyEntity>,
        selectedCurrencyId: Int? = null,
    ): List<CurrencyEntity> = currencies
        .filter {
            it.isDeleted == 0 && (
                it.id == 0L ||
                    it.isUsed != 0 ||
                    (selectedCurrencyId != null && it.id.toInt() == selectedCurrencyId)
                )
        }
        .sortedWith(compareBy<CurrencyEntity> { it.sortOrder }.thenBy { it.id })

    val LOCKED_TRANSFER_CATEGORY_NAMES: Set<String> = setOf("账户互转", "信用还款")

    fun canDeleteOrRenameCategory(isSystem: Int): Boolean = isSystem == 0

    fun isLockedCategory(isSystem: Int, detailType: Int, name: String): Boolean =
        isSystem != 0 || (detailType == 2 && name in LOCKED_TRANSFER_CATEGORY_NAMES)

    fun formatBlockingAccounts(names: List<String>): String =
        names.mapIndexed { idx, name -> "${idx + 1}. $name" }.joinToString("\n")

    fun balanceAdjustmentDelta(targetCents: Long, currentCents: Long): Long = targetCents - currentCents

    fun bookCoverConfigKey(bookId: Long): String = "book_cover_$bookId"

    val bookTemplateLabels: List<String>
        get() = listOf(
            com.kelsuita.starroad.data.tr("book.template.default"),
            com.kelsuita.starroad.data.tr("book.template.travel"),
            com.kelsuita.starroad.data.tr("book.template.renovation"),
            com.kelsuita.starroad.data.tr("book.template.baby"),
            com.kelsuita.starroad.data.tr("book.template.finance"),
            com.kelsuita.starroad.data.tr("book.template.social"),
        )

    fun templateCategories(templateId: Int): Pair<List<Pair<String, List<String>>>, List<Pair<String, List<String>>>>? =
        when (templateId) {
            1 -> Pair(
                listOf(
                    "交通出行" to listOf("机票火车", "打车租车", "市内交通", "油费过路"),
                    "住宿酒店" to listOf("酒店民宿", "青旅露营"),
                    "餐饮美食" to listOf("当地美食", "饮品甜点", "零食补给"),
                    "游玩门票" to listOf("景点门票", "演出体验", "向导跟团"),
                    "旅行购物" to listOf("伴手礼", "日用装备", "免税购物"),
                    "行前准备" to listOf("签证保险", "通讯漫游"),
                ),
                listOf(
                    "旅行收入" to listOf("同行AA", "退票退款", "报销补贴"),
                ),
            )
            2 -> Pair(
                listOf(
                    "硬装工程" to listOf("水电改造", "泥瓦木工", "油漆腻子", "全屋定制"),
                    "主材建材" to listOf("瓷砖地板", "门窗卫浴", "灯具开关", "五金辅料"),
                    "家具软装" to listOf("客厅家具", "卧室家具", "窗帘地毯", "装饰摆件"),
                    "家电厨卫" to listOf("大家电", "小家电", "厨卫电器"),
                    "服务杂费" to listOf("设计监理", "物业垃圾清运", "搬家保洁"),
                ),
                listOf(
                    "装修收入" to listOf("退货退款", "补贴返现", "家人赞助"),
                ),
            )
            3 -> Pair(
                listOf(
                    "饮食营养" to listOf("奶粉", "辅食零食", "营养保健"),
                    "日常洗护" to listOf("纸尿裤", "洗护用品", "湿巾棉柔"),
                    "服饰出行" to listOf("童装鞋帽", "推车安全座椅"),
                    "教育娱乐" to listOf("早教托育", "绘本玩具", "游乐摄影"),
                    "医疗健康" to listOf("疫苗体检", "门诊医药", "儿童保险"),
                ),
                listOf(
                    "育儿收入" to listOf("压岁钱", "长辈红包", "生育津贴"),
                ),
            )
            4 -> Pair(
                listOf(
                    "投资成本" to listOf("申购手续费", "交易佣金", "印花税", "投资亏损"),
                    "保险保障" to listOf("重疾医疗", "意外寿险", "年金险"),
                ),
                listOf(
                    "理财收益" to listOf("存款利息", "基金分红", "股票盈利", "债券收益", "货币基金"),
                    "被动收入" to listOf("房租收入", "版权分红", "返现羊毛"),
                ),
            )
            5 -> Pair(
                listOf(
                    "随礼支出" to listOf("结婚礼金", "满月百日", "乔迁之喜", "生日祝寿", "白事奠仪"),
                    "节日红包" to listOf("春节压岁", "节日送礼", "长辈孝敬", "请客吃饭"),
                ),
                listOf(
                    "收礼收入" to listOf("结婚收礼", "满月收礼", "乔迁收礼", "节日红包", "其他礼金"),
                ),
            )
            else -> null
        }
}

object CategoryDefaultsRules {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseAccountIds(raw: String?): Map<Long, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            buildMap {
                for ((k, v) in root) {
                    val catId = k.toLongOrNull() ?: continue
                    val obj = v as? JsonObject ?: continue
                    val accId = (obj["accountId"] as? JsonPrimitive)?.longOrNull ?: 0L
                    if (accId > 0L) put(catId, accId)
                }
            }
        }.getOrDefault(emptyMap())
    }

    /**
     * Updates the `accountId` for [smallCategoryId] inside `category_defaults_json` while
     * preserving existing `shopId` / `memberIds` fields on that category and all other categories.
     */
    fun updateAccountIdJson(raw: String?, smallCategoryId: Long, accountId: Long): String {
        val existingRoot = raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        } ?: JsonObject(emptyMap())
        val key = smallCategoryId.toString()
        val updated = buildJsonObject {
            for ((k, v) in existingRoot) {
                if (k != key) put(k, v)
            }
            val oldEntry = existingRoot[key] as? JsonObject
            val newEntry = buildJsonObject {
                if (oldEntry != null) {
                    for ((ek, ev) in oldEntry) {
                        if (ek != "accountId") put(ek, ev)
                    }
                }
                if (accountId > 0L) {
                    put("accountId", accountId)
                }
            }
            if (newEntry.isNotEmpty()) {
                put(key, newEntry)
            }
        }
        return updated.toString()
    }
}

/**
 * Transactional repository covering books, accounts, categories, tags, shops, members, and currencies.
 */
class MasterDataRepository(private val database: StarroadDatabase) {
    // ---------------------------------------------------------------- Books
    suspend fun createBook(
        name: String,
        currencyId: Int = 0,
        icon: String? = null,
        theme: Int = 0,
        templateId: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty())
        database.withTransaction {
            val nextOrder = database.bookDao().maxSortOrder() + 1L
            val bookId = database.bookDao().insertBook(
                BookEntity(
                    name = cleanName,
                    icon = icon,
                    currencyId = currencyId,
                    theme = theme,
                    sortOrder = nextOrder,
                    createdAtMs = nowMs,
                ),
            )
            // Seed categories with non-colliding ID offsets (template or default)
            val startBig = database.categoryDao().maxBigId() + 1L
            val startSmall = database.categoryDao().maxSmallId() + 1L
            val tpl = MasterDataRules.templateCategories(templateId)
            if (tpl == null) {
                val (bigs, smalls) = DatabaseSeeder.defaultCategoriesForBook(
                    bookId = bookId,
                    startBigId = startBig,
                    startSmallId = startSmall,
                )
                database.categoryDao().insertBigAll(bigs)
                database.categoryDao().insertSmallAll(smalls)
            } else {
                val (defaultBigs, defaultSmalls) = DatabaseSeeder.defaultCategoriesForBook(
                    bookId = bookId,
                    startBigId = startBig,
                    startSmallId = startSmall,
                )
                // Keep transfer / borrow / system categories from default seed, replace expense & income with template
                val keptBigs = defaultBigs.filter { it.detailType !in 0..1 }
                val keptBigIds = keptBigs.mapTo(HashSet()) { it.id }
                val keptSmalls = defaultSmalls.filter { it.bigTypeId in keptBigIds }

                var nextBigId = (keptBigs.maxOfOrNull { it.id } ?: startBig) + 1L
                var nextSmallId = (keptSmalls.maxOfOrNull { it.id } ?: startSmall) + 1L
                val tplBigs = mutableListOf<CategoryBigEntity>()
                val tplSmalls = mutableListOf<CategorySmallEntity>()

                fun addGroupList(detailType: Int, groups: List<Pair<String, List<String>>>) {
                    groups.forEachIndexed { bIdx, (bigName, children) ->
                        val bId = nextBigId++
                        val tint = (bIdx % 8) + 1
                        tplBigs += CategoryBigEntity(
                            id = bId,
                            bookId = bookId,
                            name = bigName,
                            detailType = detailType,
                            tint = tint,
                            sortOrder = (bIdx + 1).toLong(),
                        )
                        children.forEachIndexed { sIdx, smallName ->
                            tplSmalls += CategorySmallEntity(
                                id = nextSmallId++,
                                bookId = bookId,
                                bigTypeId = bId,
                                name = smallName,
                                detailType = detailType,
                                tint = tint,
                                sortOrder = (sIdx + 1).toLong(),
                            )
                        }
                    }
                }
                addGroupList(0, tpl.first)
                addGroupList(1, tpl.second)
                database.categoryDao().insertBigAll(tplBigs + keptBigs)
                database.categoryDao().insertSmallAll(tplSmalls + keptSmalls)
            }
            // Seed default member for this book (aligned with Xiaoxing default avatar "m3")
            database.memberDao().insertMember(
                MemberEntity(
                    bookId = bookId,
                    name = tr("common.default_member"),
                    icon = "m3",
                    isDefault = 1,
                    sortOrder = 1L,
                ),
            )
            bookId
        }
    }

    suspend fun updateBook(
        book: BookEntity,
        convertDetailsIfCurrencyChanged: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val old = database.bookDao().getById(book.id) ?: return@withTransaction
            if (convertDetailsIfCurrencyChanged && old.currencyId != book.currencyId) {
                val oldRate = database.currencyDao().getById(old.currencyId.toLong())?.rate ?: 1.0
                val newRate = database.currencyDao().getById(book.currencyId.toLong())?.rate ?: 1.0
                val details = database.detailDao().getActiveByBook(book.id)
                val updated = details.map { d ->
                    val convertedAmt = Money.convert(d.amountCents, oldRate, newRate)
                    val convertedRefund = Money.convert(d.refundAmountCents, oldRate, newRate)
                    val convertedPreferential = Money.convert(d.preferentialAmountCents, oldRate, newRate)
                    val convertedBx = Money.convert(d.bxAmountCents, oldRate, newRate)
                    d.copy(
                        baseCurrencyId = book.currencyId,
                        amountCents = convertedAmt,
                        baseCurrencyAmountCents = convertedAmt,
                        refundAmountCents = convertedRefund,
                        preferentialAmountCents = convertedPreferential,
                        bxAmountCents = convertedBx,
                        lastUpdateTimeMs = nowMs,
                    )
                }
                if (updated.isNotEmpty()) {
                    database.detailDao().updateDetails(updated)
                }
            }
            database.bookDao().updateBook(book.copy(name = book.name.trim()))
        }
    }

    /** Returns false when refusing to delete the last remaining active book. */
    suspend fun softDeleteBook(bookId: Long, nowMs: Long = System.currentTimeMillis()): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val active = database.bookDao().getActive()
            if (!MasterDataRules.canDeleteBook(active.size)) return@withTransaction false
            database.detailDao().softDeleteAllByBook(bookId, nowMs)
            for (acc in database.accountDao().getAllAccounts()) {
                when (val action = RecycleBinRules.accountActionOnBookDelete(acc, bookId)) {
                    is RecycleBinRules.BookDeleteAccountAction.SoftDelete -> {
                        database.accountDao().softDeleteAccount(acc.id)
                        clearDefaultAccountIfMatches(acc.id)
                    }
                    is RecycleBinRules.BookDeleteAccountAction.RemoveBook -> {
                        database.accountDao().updateAccount(acc.copy(books = action.updatedBooks))
                    }
                    RecycleBinRules.BookDeleteAccountAction.Keep -> Unit
                }
            }
            for (book in database.bookDao().getAll()) {
                if (book.id == bookId) continue
                val next = RecycleBinRules.chartBooksAfterBookDelete(book.id, book.chartBooks, bookId)
                if (next != book.chartBooks) {
                    database.bookDao().updateChartBooks(book.id, next)
                }
            }
            database.bookDao().softDeleteBook(bookId)
            val currentId = database.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull()
            if (currentId == bookId) {
                val fallback = active.filter { it.id != bookId }.minByOrNull { it.id }
                if (fallback != null) {
                    database.appConfigDao().put(
                        AppConfigEntity(DatabaseSeeder.KEY_CURRENT_BOOK_ID, fallback.id.toString()),
                    )
                }
            }
            true
        }
    }

    suspend fun reorderBooks(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.bookDao().updateSortOrder(id, idx.toLong())
            }
        }
    }

    suspend fun setBookCoverPath(bookId: Long, relativePath: String?) = withContext(Dispatchers.IO) {
        database.appConfigDao().put(
            AppConfigEntity(MasterDataRules.bookCoverConfigKey(bookId), relativePath.orEmpty()),
        )
    }

    suspend fun clearBookDetails(bookId: Long, nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        database.detailDao().softDeleteAllByBook(bookId, nowMs)
    }

    // ---------------------------------------------------------------- Accounts
    suspend fun accountHasDetails(accountId: Long): Boolean = withContext(Dispatchers.IO) {
        accountId > 0L && database.detailDao().countByAccount(accountId) > 0
    }

    data class AccountBalanceAdjustment(
        val currentBalanceCents: Long,
        val targetBalanceCents: Long,
        val balanceFieldEdited: Boolean,
    )

    suspend fun saveAccount(
        account: AccountEntity,
        initialBalanceCents: Long = 0L,
        currentBookId: Long = 1L,
        nowMs: Long = System.currentTimeMillis(),
        balanceAdjustment: AccountBalanceAdjustment? = null,
    ): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val old = if (account.id == 0L) null else database.accountDao().getById(account.id)
            val savedId = if (account.id == 0L) {
                val nextOrder = database.accountDao().maxAccountSortOrder() + 1L
                database.accountDao().insertAccount(account.copy(name = account.name.trim(), sortOrder = nextOrder))
            } else {
                database.accountDao().updateAccount(account.copy(name = account.name.trim()))
                account.id
            }
            if (account.id == 0L && initialBalanceCents != 0L) {
                insertBalanceAdjustment(
                    accountId = savedId,
                    currencyId = account.currencyId,
                    deltaCents = initialBalanceCents,
                    bookId = currentBookId,
                    source = 7,
                    remark = tr("account.initial_balance"),
                    nowMs = nowMs,
                )
            }
            val currencyChanged = old != null && old.currencyId != account.currencyId
            var currenciesByInt: Map<Int, com.kelsuita.starroad.data.db.CurrencyEntity> = emptyMap()
            if (old != null && (currencyChanged || balanceAdjustment != null)) {
                currenciesByInt = database.currencyDao().getAll().associateBy { it.id.toInt() }
            }
            if (old != null && currencyChanged) {
                val rates = currenciesByInt.mapValues { (_, c) -> c.rate }
                val affectedDetails = database.detailDao().getAllByAccount(savedId)
                for (detail in affectedDetails) {
                    var next = detail
                    if (detail.accountId == savedId) {
                        next = next.copy(
                            accountAmountCents = AccountCurrencyRules.convertAccountAmountToCurrency(
                                detail,
                                account.currencyId,
                                rates,
                            ),
                        )
                    }
                    if (detail.account2Id == savedId) {
                        next = next.copy(
                            accountAmount2Cents = AccountCurrencyRules.convertAccountAmountToCurrency(
                                detail,
                                account.currencyId,
                                rates,
                            ),
                        )
                    }
                    if (next != detail) {
                        database.detailDao().updateDetail(next)
                    }
                }
            }
            if (old != null && balanceAdjustment != null) {
                when {
                    currencyChanged && !balanceAdjustment.balanceFieldEdited -> Unit
                    else -> {
                        val effectiveCurrent = if (currencyChanged) {
                            val updatedAccount = account.copy(id = savedId, name = account.name.trim())
                            val balances = BalanceCalculator.computeBalances(
                                accounts = listOf(updatedAccount),
                                details = database.detailDao().getAllActive(),
                                cyclePlans = database.cyclePlanDao().getActive(),
                                currencies = currenciesByInt,
                            )
                            balances[savedId] ?: 0L
                        } else {
                            balanceAdjustment.currentBalanceCents
                        }
                        val delta = MasterDataRules.balanceAdjustmentDelta(
                            balanceAdjustment.targetBalanceCents,
                            effectiveCurrent,
                        )
                        if (delta != 0L) {
                            insertBalanceAdjustment(
                                accountId = savedId,
                                currencyId = account.currencyId,
                                deltaCents = delta,
                                bookId = currentBookId,
                                source = 0,
                                remark = tr("account.balance_adjust_remark"),
                                nowMs = nowMs,
                            )
                        }
                    }
                }
            }
            savedId
        }
    }

    suspend fun adjustAccountBalance(
        accountId: Long,
        currencyId: Int,
        targetCents: Long,
        currentCents: Long,
        bookId: Long,
        recordAsIncomeExpense: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        val delta = MasterDataRules.balanceAdjustmentDelta(targetCents, currentCents)
        if (delta == 0L) return@withContext
        database.withTransaction {
            if (recordAsIncomeExpense) {
                insertBalanceDeltaAsIncomeExpense(
                    accountId = accountId,
                    currencyId = currencyId,
                    deltaCents = delta,
                    bookId = bookId,
                    nowMs = nowMs,
                )
            } else {
                insertBalanceAdjustment(
                    accountId = accountId,
                    currencyId = currencyId,
                    deltaCents = delta,
                    bookId = bookId,
                    source = 0,
                    remark = tr("account.balance_adjust_remark"),
                    nowMs = nowMs,
                )
            }
        }
    }

    /**
     * Records a balance adjustment delta as a real expense (`delta < 0`) or income (`delta > 0`)
     * transaction (`source = 7`, matching Xiaoxing `DetailEntity.FROM_ACCOUNT_CHANGE`).
     * Reuses the account's most recent `source = 7` record of the same direction if available;
     * otherwise looks up or auto-creates `居家/漏记款` (expense) or `收入/漏记款` (income).
     */
    private suspend fun insertBalanceDeltaAsIncomeExpense(
        accountId: Long,
        currencyId: Int,
        deltaCents: Long,
        bookId: Long,
        nowMs: Long,
    ) {
        val detailType = if (deltaCents < 0L) 0 else 1
        val absAccDelta = kotlin.math.abs(deltaCents)
        val accRate = database.currencyDao().getById(currencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
        val prev = database.detailDao().getLatestBalanceDeltaDetail(accountId, detailType)
        val prevBook = prev?.bookId?.takeIf { it > 0L }?.let { database.bookDao().getById(it) }

        if (prev != null && prevBook != null && prevBook.isDeleted == 0) {
            val targetBookId = prevBook.id
            val baseCurrencyId = prevBook.currencyId
            val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
            val recordCurrencyId = prev.currencyId
            val recordRate = database.currencyDao().getById(recordCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: accRate
            val currencyAmt = if (recordCurrencyId == currencyId) {
                absAccDelta
            } else {
                Money.convert(absAccDelta, accRate, recordRate)
            }
            val bookAmt = Money.convert(absAccDelta, accRate, baseRate)
            database.detailDao().insertDetail(
                prev.copy(
                    id = 0L,
                    bookId = targetBookId,
                    timeMs = nowMs,
                    detailType = detailType,
                    source = 7,
                    amountCents = bookAmt,
                    baseCurrencyId = baseCurrencyId,
                    currencyId = recordCurrencyId,
                    currencyAmountCents = currencyAmt,
                    currencyRate = if (baseRate > 0.0) recordRate / baseRate else 1.0,
                    amountDisplay = null,
                    amountRawDisplay = null,
                    accountId = accountId,
                    account2Id = 0L,
                    accountAmountCents = absAccDelta,
                    accountAmount2Cents = absAccDelta,
                    baseCurrencyAmountCents = bookAmt,
                    isReimbursement = 0,
                    bx = 0,
                    bxAmountCents = 0L,
                    bxCurrencyAmountCents = 0L,
                    refundAmountCents = 0L,
                    refundCurrencyAmountCents = 0L,
                    refundAccountId = 0L,
                    preferentialAmountCents = 0L,
                    img = null,
                    memberAmount = null,
                    installment = 0,
                    borrowDateMs = 0L,
                    locationId = 0L,
                    remark = null,
                    isNotInclude = 0,
                    isPre = 0,
                    isDeleted = 0,
                    cycleId = 0L,
                    linkId = 0L,
                    lastUpdateTimeMs = nowMs,
                    createdAtMs = nowMs,
                ),
            )
            return
        }

        val book = database.bookDao().getById(bookId)
        val baseCurrencyId = book?.currencyId ?: 0
        val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate?.takeIf { it > 0.0 } ?: 1.0
        val bookAmt = Money.convert(absAccDelta, accRate, baseRate)
        val smallName = "漏记款"
        val bigName = if (detailType == 0) "居家" else "收入"
        val catDao = database.categoryDao()
        var small = catDao.getSmallByNameAndType(bookId, smallName, detailType)
        var big: CategoryBigEntity? = small?.let { catDao.getBigById(it.bigTypeId) }
        if (small == null) {
            big = catDao.getActiveBigByBookAndType(bookId, detailType)
                .firstOrNull { it.name == bigName }
                ?: run {
                    val newBigId = catDao.insertBig(
                        CategoryBigEntity(
                            bookId = bookId,
                            name = bigName,
                            detailType = detailType,
                            icon = if (detailType == 0) "Money" else "Income",
                            sortOrder = catDao.maxBigSortOrder(bookId) + 1L,
                        ),
                    )
                    catDao.getBigById(newBigId)
                }
            val resolvedBigId = big?.id ?: 0L
            val newSmallId = catDao.insertSmall(
                CategorySmallEntity(
                    bookId = bookId,
                    bigTypeId = resolvedBigId,
                    name = smallName,
                    detailType = detailType,
                    icon = if (detailType == 0) "Money" else "Income",
                    tint = big?.tint ?: 0,
                    sortOrder = catDao.maxSmallSortOrder(bookId) + 1L,
                ),
            )
            small = catDao.getSmallById(newSmallId)
        }
        database.detailDao().insertDetail(
            DetailEntity(
                bookId = bookId,
                timeMs = nowMs,
                detailType = detailType,
                source = 7,
                amountCents = bookAmt,
                baseCurrencyId = baseCurrencyId,
                currencyId = currencyId,
                currencyAmountCents = absAccDelta,
                currencyRate = if (baseRate > 0.0) accRate / baseRate else 1.0,
                bigTypeId = big?.id ?: small?.bigTypeId ?: 0L,
                bigTypeName = big?.name ?: bigName,
                smallTypeId = small?.id ?: 0L,
                smallTypeName = small?.name ?: smallName,
                accountId = accountId,
                accountAmountCents = absAccDelta,
                accountAmount2Cents = absAccDelta,
                baseCurrencyAmountCents = bookAmt,
                remark = null,
                isNotInclude = 0,
                lastUpdateTimeMs = nowMs,
                createdAtMs = nowMs,
            ),
        )
    }

    private suspend fun insertBalanceAdjustment(
        accountId: Long,
        currencyId: Int,
        deltaCents: Long,
        bookId: Long,
        source: Int,
        remark: String,
        nowMs: Long,
    ) {
        val book = database.bookDao().getById(bookId)
        val baseCurrencyId = book?.currencyId ?: 0
        val accRate = database.currencyDao().getById(currencyId.toLong())?.rate ?: 1.0
        val baseRate = database.currencyDao().getById(baseCurrencyId.toLong())?.rate ?: 1.0
        val bookDelta = Money.convert(deltaCents, accRate, baseRate)
        val sysSmall = database.categoryDao().getSystemSmallByName(bookId, "余额变更")
        database.detailDao().insertDetail(
            DetailEntity(
                bookId = bookId,
                timeMs = nowMs,
                detailType = 4,
                source = source,
                amountCents = bookDelta,
                baseCurrencyId = baseCurrencyId,
                currencyId = currencyId,
                currencyAmountCents = deltaCents,
                accountAmountCents = deltaCents,
                accountAmount2Cents = deltaCents,
                baseCurrencyAmountCents = bookDelta,
                bigTypeId = sysSmall?.bigTypeId ?: 0L,
                bigTypeName = "系统",
                smallTypeId = sysSmall?.id ?: 0L,
                smallTypeName = "余额变更",
                accountId = accountId,
                remark = remark,
                isNotInclude = 1,
                lastUpdateTimeMs = nowMs,
                createdAtMs = nowMs,
            ),
        )
    }

    suspend fun softDeleteAccount(accountId: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.accountDao().softDeleteAccount(accountId)
            clearDefaultAccountIfMatches(accountId)
        }
    }

    suspend fun setAccountHidden(accountId: Long, hidden: Boolean) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val acc = database.accountDao().getById(accountId) ?: return@withTransaction
            database.accountDao().updateAccount(acc.copy(isHidden = if (hidden) 1 else 0))
        }
    }

    suspend fun updateAccountExpire(
        accountId: Long,
        expireDateMs: Long,
        expireShowOnly: Boolean,
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val acc = database.accountDao().getById(accountId) ?: return@withTransaction
            database.accountDao().updateAccount(
                acc.copy(
                    expireDateMs = expireDateMs.coerceAtLeast(0L),
                    expireShowOnly = if (expireShowOnly) 1 else 0,
                ),
            )
        }
    }

    suspend fun setAccountRepayMark(accountId: Long, mark: Int) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val acc = database.accountDao().getById(accountId) ?: return@withTransaction
            database.accountDao().updateAccount(acc.copy(repayMark = mark))
        }
    }

    private suspend fun clearDefaultAccountIfMatches(accountId: Long) {
        val currentDefault = database.appConfigDao().get(DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID)?.toLongOrNull()
        if (currentDefault == accountId) {
            database.appConfigDao().put(AppConfigEntity(DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID, "0"))
        }
    }

    suspend fun reorderAccounts(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.accountDao().updateAccountSortOrder(id, idx.toLong())
            }
        }
    }

    suspend fun reorderAccountGroups(orderedGroups: List<AccountGroupEntity>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existingIds = database.accountDao().getAllGroups().mapTo(HashSet()) { it.id }
            orderedGroups.forEachIndexed { idx, group ->
                val order = idx.toLong()
                if (group.id in existingIds) {
                    database.accountDao().updateGroupSortOrder(group.id, order)
                } else {
                    database.accountDao().insertGroup(group.copy(sortOrder = order))
                }
            }
        }
    }

    suspend fun createCustomAccountGroup(name: String, remark: String? = null): Long = withContext(Dispatchers.IO) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Invalid group name" }
        database.withTransaction {
            val all = database.accountDao().getAllGroups()
            // Match Xiaoxing AccountTypeCreateViewModel: custom account type IDs start at 101 (> 100).
            val nextId = maxOf(101L, (all.maxOfOrNull { it.id } ?: 100L) + 1L)
            val nextOrder = (all.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
            database.accountDao().insertGroup(
                AccountGroupEntity(
                    id = nextId,
                    name = clean,
                    remark = remark?.trim()?.ifEmpty { null },
                    sortOrder = nextOrder,
                ),
            )
            nextId
        }
    }

    suspend fun updateCustomAccountGroup(id: Long, name: String, remark: String? = null) = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (id < 100L || clean.isEmpty()) return@withContext
        database.withTransaction {
            val existing = database.accountDao().getAllGroups().firstOrNull { it.id == id } ?: return@withTransaction
            database.accountDao().updateGroup(
                existing.copy(
                    name = clean,
                    remark = remark?.trim()?.ifEmpty { null },
                ),
            )
        }
    }

    suspend fun getAccountsUsingCustomGroup(groupId: Long): List<AccountEntity> = withContext(Dispatchers.IO) {
        if (groupId < 100L) return@withContext emptyList()
        database.accountDao().getAccountsByTypeIncludingRecycled(groupId.toInt())
    }

    /**
     * Deletes a custom account type (`id >= 100`) if no account (active or recycled) still references it.
     * Returns `null` on success (physically deleting the `account_group` row, matching Xiaoxing
     * `AccountTypeSelectViewModel.deleteTag`), or a numbered newline-separated list of blocking
     * account names when refused. Never modifies `detail` rows.
     */
    suspend fun deleteCustomAccountGroup(id: Long): String? = withContext(Dispatchers.IO) {
        if (id < 100L) return@withContext ""
        database.withTransaction {
            val using = database.accountDao().getAccountsByTypeIncludingRecycled(id.toInt())
            if (using.isNotEmpty()) {
                return@withTransaction MasterDataRules.formatBlockingAccounts(using.map { it.name })
            }
            database.accountDao().hardDeleteGroup(id)
            null
        }
    }

    // ---------------------------------------------------------------- Categories
    suspend fun saveBigCategory(
        entity: CategoryBigEntity,
        syncChildrenTint: Boolean = false,
    ): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (entity.id == 0L) {
                val order = database.categoryDao().maxBigSortOrder(entity.bookId) + 1L
                database.categoryDao().insertBig(entity.copy(name = entity.name.trim(), sortOrder = order))
            } else {
                val old = database.categoryDao().getBigById(entity.id) ?: return@withTransaction entity.id
                val final = if (MasterDataRules.isLockedCategory(old.isSystem, old.detailType, old.name)) {
                    old.copy(icon = entity.icon, tint = entity.tint)
                } else {
                    entity.copy(name = entity.name.trim())
                }
                database.categoryDao().updateBig(final)
                if (syncChildrenTint) database.categoryDao().syncSmallTintByBig(entity.id, entity.tint)
                entity.id
            }
        }
    }

    suspend fun softDeleteBigCategory(bigId: Long): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val old = database.categoryDao().getBigById(bigId) ?: return@withTransaction false
            if (!MasterDataRules.canDeleteOrRenameCategory(old.isSystem)) return@withTransaction false
            database.categoryDao().softDeleteBig(bigId)
            database.categoryDao().softDeleteSmallsByBig(bigId)
            true
        }
    }

    suspend fun saveSmallCategory(entity: CategorySmallEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (entity.id == 0L) {
                val order = database.categoryDao().maxSmallSortOrder(entity.bookId) + 1L
                database.categoryDao().insertSmall(entity.copy(name = entity.name.trim(), sortOrder = order))
            } else {
                val old = database.categoryDao().getSmallById(entity.id) ?: return@withTransaction entity.id
                val final = if (MasterDataRules.isLockedCategory(old.isSystem, old.detailType, old.name)) {
                    old.copy(icon = entity.icon, tint = entity.tint)
                } else {
                    entity.copy(name = entity.name.trim())
                }
                database.categoryDao().updateSmall(final)
                entity.id
            }
        }
    }

    suspend fun softDeleteSmallCategory(smallId: Long): Boolean = withContext(Dispatchers.IO) {
        val old = database.categoryDao().getSmallById(smallId) ?: return@withContext false
        if (MasterDataRules.isLockedCategory(old.isSystem, old.detailType, old.name)) return@withContext false
        database.categoryDao().softDeleteSmall(smallId)
        true
    }

    suspend fun reorderBigCategories(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.categoryDao().updateBigSortOrder(id, idx.toLong())
            }
        }
    }

    suspend fun moveSmallCategoryToBig(
        smallId: Long,
        targetBigId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val small = database.categoryDao().getSmallById(smallId) ?: return@withTransaction
            val targetBig = database.categoryDao().getBigById(targetBigId) ?: return@withTransaction
            if (small.bigTypeId == targetBigId) return@withTransaction
            database.categoryDao().updateSmall(small.copy(bigTypeId = targetBigId))
            database.detailDao().updateBigCategoryForSmall(smallId, targetBigId, targetBig.name, nowMs)
        }
    }

    suspend fun migrateSmallCategoryDetails(
        fromSmallId: Long,
        toSmallId: Long,
        deleteSource: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (fromSmallId == toSmallId) return@withContext false
        database.withTransaction {
            val from = database.categoryDao().getSmallById(fromSmallId) ?: return@withTransaction false
            val to = database.categoryDao().getSmallById(toSmallId) ?: return@withTransaction false
            val toBig = database.categoryDao().getBigById(to.bigTypeId)
            database.detailDao().migrateSmallCategory(
                fromSmallId = fromSmallId,
                toBigId = to.bigTypeId,
                toBigName = toBig?.name.orEmpty(),
                toSmallId = to.id,
                toSmallName = to.name,
                nowMs = nowMs,
            )
            if (deleteSource && !MasterDataRules.isLockedCategory(from.isSystem, from.detailType, from.name)) {
                database.categoryDao().softDeleteSmall(fromSmallId)
            }
            true
        }
    }

    suspend fun batchSoftDeleteSmallCategories(smallIds: Collection<Long>): Int = withContext(Dispatchers.IO) {
        var count = 0
        database.withTransaction {
            for (id in smallIds) {
                val old = database.categoryDao().getSmallById(id) ?: continue
                if (MasterDataRules.isLockedCategory(old.isSystem, old.detailType, old.name)) continue
                database.categoryDao().softDeleteSmall(id)
                count++
            }
        }
        count
    }

    suspend fun copySmallCategoriesToBook(
        smallIds: Collection<Long>,
        targetBookId: Long,
    ): Int = withContext(Dispatchers.IO) {
        if (smallIds.isEmpty()) return@withContext 0
        var copied = 0
        database.withTransaction {
            val targetBigs = database.categoryDao().getAllBig()
                .filter { it.bookId == targetBookId && it.isDeleted == 0 }
                .toMutableList()
            val targetSmalls = database.categoryDao().getAllSmall()
                .filter { it.bookId == targetBookId && it.isDeleted == 0 }
                .toMutableList()
            var nextBigOrder = database.categoryDao().maxBigSortOrder(targetBookId) + 1L
            var nextSmallOrder = database.categoryDao().maxSmallSortOrder(targetBookId) + 1L
            for (sid in smallIds) {
                val srcSmall = database.categoryDao().getSmallById(sid) ?: continue
                val srcBig = database.categoryDao().getBigById(srcSmall.bigTypeId)
                var destBig = targetBigs.firstOrNull {
                    it.detailType == srcSmall.detailType && it.name == srcBig?.name
                }
                if (destBig == null && srcBig != null) {
                    val newBigId = database.categoryDao().insertBig(
                        srcBig.copy(
                            id = 0L,
                            bookId = targetBookId,
                            sortOrder = nextBigOrder++,
                            isSystem = 0,
                            isDeleted = 0,
                        ),
                    )
                    destBig = srcBig.copy(id = newBigId, bookId = targetBookId)
                    targetBigs += destBig
                }
                val destBigId = destBig?.id ?: continue
                val existingSmall = targetSmalls.firstOrNull {
                    it.detailType == srcSmall.detailType && it.name == srcSmall.name
                }
                if (existingSmall != null) {
                    val updated = existingSmall.copy(
                        bigTypeId = destBigId,
                        icon = srcSmall.icon,
                        tint = srcSmall.tint,
                    )
                    database.categoryDao().updateSmall(updated)
                } else {
                    val newSmallId = database.categoryDao().insertSmall(
                        srcSmall.copy(
                            id = 0L,
                            bookId = targetBookId,
                            bigTypeId = destBigId,
                            sortOrder = nextSmallOrder++,
                            useCount = 0L,
                            isSystem = 0,
                            isDeleted = 0,
                        ),
                    )
                    targetSmalls += srcSmall.copy(id = newSmallId, bookId = targetBookId, bigTypeId = destBigId)
                }
                copied++
            }
        }
        copied
    }

    /**
     * Resets Expense (0) or Income (1) categories for [bookId] back to defaults and automatically
     * re-links existing details whose subcategory name matches a newly created default subcategory
     * (matching Xiaoxing `TypeManageViewModel.resetDefault`).
     */
    suspend fun resetDefaultCategoriesForType(
        bookId: Long,
        detailType: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (detailType != 0 && detailType != 1) return@withContext 0
        database.withTransaction {
            val oldSmalls = database.categoryDao().getActiveSmallByBookAndType(bookId, detailType)
            database.categoryDao().softDeleteSmallByBookAndType(bookId, detailType)
            database.categoryDao().softDeleteBigByBookAndType(bookId, detailType)

            val startBig = database.categoryDao().maxBigId() + 1L
            val startSmall = database.categoryDao().maxSmallId() + 1L
            val (defaultBigs, defaultSmalls) = DatabaseSeeder.defaultCategoriesForBook(
                bookId = bookId,
                startBigId = startBig,
                startSmallId = startSmall,
            )
            val newBigs = defaultBigs.filter { it.detailType == detailType }
            val newBigMap = newBigs.associateBy { it.id }
            val newSmalls = defaultSmalls.filter { it.detailType == detailType }
            database.categoryDao().insertBigAll(newBigs)
            database.categoryDao().insertSmallAll(newSmalls)

            val newSmallByName = newSmalls.associateBy { it.name }
            var migrated = 0
            for (old in oldSmalls) {
                val match = newSmallByName[old.name] ?: continue
                val newBig = newBigMap[match.bigTypeId]
                database.detailDao().migrateSmallCategory(
                    fromSmallId = old.id,
                    toBigId = match.bigTypeId,
                    toBigName = newBig?.name.orEmpty(),
                    toSmallId = match.id,
                    toSmallName = match.name,
                    nowMs = nowMs,
                )
                migrated++
            }
            migrated
        }
    }

    suspend fun reorderSmallCategories(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.categoryDao().updateSmallSortOrder(id, idx.toLong())
            }
        }
    }

    suspend fun reorderCommonSmallCategories(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.categoryDao().updateCommonlyOrder(id, idx.toLong() + 1L)
            }
        }
    }

    // ---------------------------------------------------------------- Tags
    suspend fun saveTagGroup(group: TagGroupEntity): Long = withContext(Dispatchers.IO) {
        if (group.id == 0L) {
            database.tagDao().insertGroup(group.copy(name = group.name.trim(), sortOrder = database.tagDao().maxGroupSortOrder(group.bookId) + 1L))
        } else {
            database.tagDao().updateGroup(group.copy(name = group.name.trim()))
            group.id
        }
    }

    suspend fun saveTag(tag: TagEntity): Long = withContext(Dispatchers.IO) {
        if (tag.id == 0L) {
            database.tagDao().insertTag(tag.copy(name = tag.name.trim(), sortOrder = database.tagDao().maxSortOrder(tag.bookId) + 1L))
        } else {
            database.tagDao().updateTag(tag.copy(name = tag.name.trim()))
            tag.id
        }
    }

    suspend fun softDeleteTag(tagId: Long) = withContext(Dispatchers.IO) {
        database.tagDao().softDeleteTag(tagId)
    }

    suspend fun softDeleteTagGroup(groupId: Long, fallbackGroupId: Long = 0L) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.tagDao().moveTagsFromGroup(groupId, fallbackGroupId)
            database.tagDao().softDeleteGroup(groupId)
        }
    }

    suspend fun reorderTagGroups(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.tagDao().updateGroupSortOrder(id, idx.toLong()) }
        }
    }

    suspend fun batchMoveTagsToGroup(tagIds: Collection<Long>, targetGroupId: Long) = withContext(Dispatchers.IO) {
        if (tagIds.isEmpty()) return@withContext
        database.tagDao().updateTagGroup(tagIds.toList(), targetGroupId)
    }

    suspend fun batchSoftDeleteTags(tagIds: Collection<Long>) = withContext(Dispatchers.IO) {
        if (tagIds.isEmpty()) return@withContext
        database.withTransaction {
            tagIds.forEach { database.tagDao().softDeleteTag(it) }
        }
    }

    suspend fun copyTagsToBook(tagIds: Collection<Long>, targetBookId: Long): Int = withContext(Dispatchers.IO) {
        if (tagIds.isEmpty()) return@withContext 0
        var copied = 0
        database.withTransaction {
            val allGroups = database.tagDao().getAllGroups()
            val targetGroups = allGroups.filter { it.bookId == targetBookId && it.isDeleted == 0 }.toMutableList()
            val targetTags = database.tagDao().getActiveByBook(targetBookId).toMutableList()
            var nextGroupOrder = database.tagDao().maxGroupSortOrder(targetBookId) + 1L
            var nextTagOrder = database.tagDao().maxSortOrder(targetBookId) + 1L
            for (tid in tagIds) {
                val src = database.tagDao().getById(tid) ?: continue
                val srcGroup = allGroups.firstOrNull { it.id == src.groupId && it.isDeleted == 0 }
                val destGroupId = if (srcGroup != null) {
                    val existingG = targetGroups.firstOrNull { it.name == srcGroup.name }
                    if (existingG != null) {
                        existingG.id
                    } else {
                        val gid = database.tagDao().insertGroup(
                            TagGroupEntity(bookId = targetBookId, name = srcGroup.name, sortOrder = nextGroupOrder++),
                        )
                        targetGroups += TagGroupEntity(id = gid, bookId = targetBookId, name = srcGroup.name)
                        gid
                    }
                } else {
                    0L
                }
                val existingTag = targetTags.firstOrNull { it.name == src.name }
                if (existingTag != null) {
                    database.tagDao().updateTag(existingTag.copy(groupId = destGroupId, color = src.color))
                } else {
                    val nid = database.tagDao().insertTag(
                        src.copy(id = 0L, bookId = targetBookId, groupId = destGroupId, sortOrder = nextTagOrder++, isDeleted = 0),
                    )
                    targetTags += src.copy(id = nid, bookId = targetBookId, groupId = destGroupId)
                }
                copied++
            }
        }
        copied
    }

    suspend fun migrateTagDetails(
        fromTagId: Long,
        toTagId: Long,
        deleteSource: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (fromTagId == toTagId) return@withContext 0
        database.withTransaction {
            val fromTag = database.tagDao().getById(fromTagId) ?: return@withTransaction 0
            val toTag = database.tagDao().getById(toTagId) ?: return@withTransaction 0
            val allBookTags = database.tagDao().getActiveByBook(fromTag.bookId).associateBy { it.id }
            val details = database.detailDao().getActiveByBook(fromTag.bookId)
            var updatedCount = 0
            for (d in details) {
                val ids = TagCodec.detailTagIds(d)
                if (fromTagId !in ids) continue
                val nextIds = ids.map { if (it == fromTagId) toTagId else it }.distinct()
                val nextName = nextIds.mapNotNull { id ->
                    if (id == toTagId) toTag.name else allBookTags[id]?.name
                }.joinToString("、").ifBlank { toTag.name }
                database.detailDao().updateDetail(
                    d.copy(
                        tagId = nextIds.firstOrNull() ?: toTagId,
                        tagIds = TagCodec.encodeTagIds(nextIds),
                        tagName = nextName,
                        lastUpdateTimeMs = nowMs,
                    ),
                )
                updatedCount++
            }
            if (deleteSource) database.tagDao().softDeleteTag(fromTagId)
            updatedCount
        }
    }

    suspend fun reorderTags(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.tagDao().updateSortOrder(id, idx.toLong()) }
        }
    }

    // ---------------------------------------------------------------- Shops
    suspend fun saveShopGroup(group: ShopGroupEntity): Long = withContext(Dispatchers.IO) {
        if (group.id == 0L) {
            database.shopDao().insertGroup(group.copy(name = group.name.trim(), sortOrder = database.shopDao().maxGroupSortOrder(group.bookId) + 1L))
        } else {
            database.shopDao().updateGroup(group.copy(name = group.name.trim()))
            group.id
        }
    }

    suspend fun saveShop(shop: ShopEntity): Long = withContext(Dispatchers.IO) {
        if (shop.id == 0L) {
            database.shopDao().insertShop(shop.copy(name = shop.name.trim(), sortOrder = database.shopDao().maxSortOrder(shop.bookId) + 1L))
        } else {
            database.shopDao().updateShop(shop.copy(name = shop.name.trim()))
            shop.id
        }
    }

    suspend fun softDeleteShop(shopId: Long) = withContext(Dispatchers.IO) {
        database.shopDao().softDeleteShop(shopId)
    }

    suspend fun softDeleteShopGroup(groupId: Long, fallbackGroupId: Long = 0L) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.shopDao().moveShopsFromGroup(groupId, fallbackGroupId)
            database.shopDao().softDeleteGroup(groupId)
        }
    }

    suspend fun reorderShopGroups(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.shopDao().updateGroupSortOrder(id, idx.toLong()) }
        }
    }

    suspend fun batchMoveShopsToGroup(shopIds: Collection<Long>, targetGroupId: Long) = withContext(Dispatchers.IO) {
        if (shopIds.isEmpty()) return@withContext
        database.shopDao().updateShopGroup(shopIds.toList(), targetGroupId)
    }

    suspend fun batchSoftDeleteShops(shopIds: Collection<Long>) = withContext(Dispatchers.IO) {
        if (shopIds.isEmpty()) return@withContext
        database.withTransaction {
            shopIds.forEach { database.shopDao().softDeleteShop(it) }
        }
    }

    suspend fun copyShopsToBook(shopIds: Collection<Long>, targetBookId: Long): Int = withContext(Dispatchers.IO) {
        if (shopIds.isEmpty()) return@withContext 0
        var copied = 0
        database.withTransaction {
            val allGroups = database.shopDao().getAllGroups()
            val targetGroups = allGroups.filter { it.bookId == targetBookId && it.isDeleted == 0 }.toMutableList()
            val targetShops = database.shopDao().getActiveByBook(targetBookId).toMutableList()
            var nextGroupOrder = database.shopDao().maxGroupSortOrder(targetBookId) + 1L
            var nextShopOrder = database.shopDao().maxSortOrder(targetBookId) + 1L
            for (sid in shopIds) {
                val src = database.shopDao().getById(sid) ?: continue
                val srcGroup = allGroups.firstOrNull { it.id == src.groupId && it.isDeleted == 0 }
                val destGroupId = if (srcGroup != null) {
                    val existingG = targetGroups.firstOrNull { it.name == srcGroup.name }
                    if (existingG != null) {
                        existingG.id
                    } else {
                        val gid = database.shopDao().insertGroup(
                            ShopGroupEntity(bookId = targetBookId, name = srcGroup.name, sortOrder = nextGroupOrder++),
                        )
                        targetGroups += ShopGroupEntity(id = gid, bookId = targetBookId, name = srcGroup.name)
                        gid
                    }
                } else {
                    0L
                }
                val existingShop = targetShops.firstOrNull { it.name == src.name }
                if (existingShop != null) {
                    database.shopDao().updateShop(existingShop.copy(groupId = destGroupId, icon = src.icon))
                } else {
                    val nid = database.shopDao().insertShop(
                        src.copy(id = 0L, bookId = targetBookId, groupId = destGroupId, sortOrder = nextShopOrder++, isDeleted = 0),
                    )
                    targetShops += src.copy(id = nid, bookId = targetBookId, groupId = destGroupId)
                }
                copied++
            }
        }
        copied
    }

    suspend fun migrateShopDetails(
        fromShopId: Long,
        toShopId: Long,
        deleteSource: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (fromShopId == toShopId) return@withContext false
        database.withTransaction {
            val toShop = database.shopDao().getById(toShopId) ?: return@withTransaction false
            database.detailDao().migrateShop(fromShopId, toShopId, toShop.name, nowMs)
            if (deleteSource) database.shopDao().softDeleteShop(fromShopId)
            true
        }
    }

    suspend fun reorderShops(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.shopDao().updateSortOrder(id, idx.toLong()) }
        }
    }

    // ---------------------------------------------------------------- Members
    suspend fun saveMember(member: MemberEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val clean = member.copy(name = member.name.trim())
            if (clean.isDefault != 0) {
                database.memberDao().clearDefaultForBook(clean.bookId)
            }
            if (clean.id == 0L) {
                database.memberDao().insertMember(
                    clean.copy(sortOrder = database.memberDao().maxSortOrder(clean.bookId) + 1L),
                )
            } else {
                database.memberDao().updateMember(clean)
                clean.id
            }
        }
    }

    suspend fun setDefaultMember(bookId: Long, memberId: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.memberDao().clearDefaultForBook(bookId)
            database.memberDao().setDefaultById(memberId)
        }
    }

    suspend fun softDeleteMember(memberId: Long): Boolean = withContext(Dispatchers.IO) {
        val m = database.memberDao().getById(memberId) ?: return@withContext false
        if (!MasterDataRules.canDeleteMember(m)) return@withContext false
        database.memberDao().softDeleteMember(memberId)
        true
    }

    suspend fun batchSoftDeleteMembers(memberIds: Collection<Long>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        database.withTransaction {
            for (id in memberIds) {
                val m = database.memberDao().getById(id) ?: continue
                if (!MasterDataRules.canDeleteMember(m)) continue
                database.memberDao().softDeleteMember(id)
                deleted++
            }
        }
        deleted
    }

    suspend fun copyMembersToBook(memberIds: Collection<Long>, targetBookId: Long): Int = withContext(Dispatchers.IO) {
        if (memberIds.isEmpty()) return@withContext 0
        var copied = 0
        database.withTransaction {
            val targetMembers = database.memberDao().getActiveByBook(targetBookId).toMutableList()
            var nextOrder = database.memberDao().maxSortOrder(targetBookId) + 1L
            for (mid in memberIds) {
                val src = database.memberDao().getById(mid) ?: continue
                val existing = targetMembers.firstOrNull { it.name == src.name }
                if (existing != null) {
                    database.memberDao().updateMember(existing.copy(icon = src.icon))
                } else {
                    val nid = database.memberDao().insertMember(
                        src.copy(id = 0L, bookId = targetBookId, isDefault = 0, sortOrder = nextOrder++, isDeleted = 0),
                    )
                    targetMembers += src.copy(id = nid, bookId = targetBookId, isDefault = 0)
                }
                copied++
            }
        }
        copied
    }

    suspend fun migrateMemberDetails(
        fromMemberId: Long,
        toMemberId: Long,
        deleteSource: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        if (fromMemberId == toMemberId) return@withContext 0
        database.withTransaction {
            val fromMember = database.memberDao().getById(fromMemberId) ?: return@withTransaction 0
            database.memberDao().getById(toMemberId) ?: return@withTransaction 0
            val details = database.detailDao().getActiveByBook(fromMember.bookId)
            var migrated = 0
            for (d in details) {
                val ids = DetailFilterEngine.extractDetailMemberIds(d.memberAmount)
                if (fromMemberId !in ids) continue
                val idMap = ids.associateWith { id -> if (id == fromMemberId) toMemberId else id }
                val nextMemberAmount = com.kelsuita.starroad.domain.MemberSplitCodec.remap(
                    raw = d.memberAmount,
                    memberIdMap = idMap,
                ) ?: d.memberAmount
                database.detailDao().updateDetail(
                    d.copy(memberAmount = nextMemberAmount, lastUpdateTimeMs = nowMs),
                )
                migrated++
            }
            if (deleteSource && MasterDataRules.canDeleteMember(fromMember)) {
                database.memberDao().softDeleteMember(fromMemberId)
            }
            migrated
        }
    }

    suspend fun reorderMembers(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.memberDao().updateSortOrder(id, idx.toLong()) }
        }
    }

    // ---------------------------------------------------------------- Currencies
    suspend fun saveCurrency(
        code: String,
        name: String,
        rate: Double,
        existing: CurrencyEntity? = null,
        isUsed: Boolean = true,
    ): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (existing == null) {
                val id = MasterDataRules.nextCustomCurrencyId(database.currencyDao().maxCustomId())
                val order = database.currencyDao().maxSortOrder() + 1L
                database.currencyDao().insertCurrency(
                    CurrencyEntity(
                        id = id,
                        code = code.trim().uppercase(),
                        name = name.trim(),
                        rate = rate.takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
                        isCustom = 1,
                        isUsed = if (isUsed) 1 else 0,
                        sortOrder = order,
                    ),
                )
                id
            } else {
                val finalCode = if (existing.isCustom == 0) existing.code else code.trim().uppercase()
                val finalName = if (existing.isCustom == 0) existing.name else name.trim()
                val finalRate = if (existing.id == 0L) 1.0 else rate.takeIf { it.isFinite() && it > 0.0 } ?: existing.rate
                val finalUsed = if (existing.id == 0L) 1 else if (isUsed) 1 else 0
                database.currencyDao().updateCurrency(
                    existing.copy(code = finalCode, name = finalName, rate = finalRate, isUsed = finalUsed),
                )
                existing.id
            }
        }
    }

    suspend fun setCurrencyUsed(id: Long, used: Boolean) = withContext(Dispatchers.IO) {
        if (id == 0L) return@withContext
        val old = database.currencyDao().getById(id) ?: return@withContext
        val nextUsed = if (used) 1 else 0
        if (old.isUsed != nextUsed) {
            database.currencyDao().updateCurrency(old.copy(isUsed = nextUsed))
        }
    }

    suspend fun softDeleteCurrency(id: Long): Boolean = withContext(Dispatchers.IO) {
        val old = database.currencyDao().getById(id) ?: return@withContext false
        if (!MasterDataRules.canDeleteCurrency(old)) return@withContext false
        database.currencyDao().softDeleteCurrency(id)
        true
    }

    suspend fun reorderCurrencies(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.currencyDao().updateSortOrder(id, idx.toLong())
            }
        }
    }

    // ---------------------------------------------------------------- Recycle Bin
    private suspend fun restoreDetailInTx(id: Long, nowMs: Long) {
        val detail = database.detailDao().getById(id)
        database.detailDao().restoreById(id, nowMs)
        database.detailDao().restoreRefundChildrenForParent(id, nowMs)
        database.detailDao().restoreRefundDiffChildrenForParent(id, nowMs)
        if (detail != null && detail.linkId > 0L) {
            database.detailDao().restoreCompanionsForLink(detail.linkId, nowMs)
        }
    }

    suspend fun restoreDetails(ids: Collection<Long>, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val unique = ids.distinct()
            database.withTransaction {
                unique.forEach { restoreDetailInTx(it, nowMs) }
            }
        }

    suspend fun restoreDetail(id: Long, nowMs: Long = System.currentTimeMillis()) =
        restoreDetails(listOf(id), nowMs)

    private fun isCompanionRate(rate: Double): Boolean =
        kotlin.math.abs(rate - DetailRepository.RATE_TRANSFER_FEE) < 0.001 ||
            kotlin.math.abs(rate - DetailRepository.RATE_LOAN_INTEREST) < 0.001

    private suspend fun hardDeleteDetailInTx(id: Long, expandedRows: Map<Long, com.kelsuita.starroad.data.db.DetailEntity>? = null) {
        val detail = expandedRows?.get(id) ?: database.detailDao().getById(id)
        database.detailDao().deleteAllRefundChildren(id)
        database.detailDao().deleteRefundDiffChildren(id)
        database.categoryVectorDao().deleteByDetailId(id)
        database.detailDao().hardDeleteById(id)
        if (detail != null) {
            if (detail.linkId > 0L && isCompanionRate(detail.currencyRate)) {
                database.detailDao().deleteCompanionsForLink(detail.linkId)
            }
            if (detail.locationId > 0L) {
                database.detailDao().deleteLocationIfUnused(detail.locationId)
            }
            if (detail.linkId > 0L) {
                database.detailDao().deleteLinkIfUnused(detail.linkId)
            }
        }
    }

    suspend fun hardDeleteDetails(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val unique = ids.distinct()
        database.withTransaction {
            val expanded = LinkedHashMap<Long, com.kelsuita.starroad.data.db.DetailEntity>()
            val rows = database.detailDao().getByIds(unique)
            rows.forEach { expanded[it.id] = it }
            // Include linked companion rows (transfer fee / installment fee / loan interest) with their parent row.
            rows.forEach { row ->
                if (row.linkId <= 0L) return@forEach
                if (isCompanionRate(row.currencyRate)) {
                    database.detailDao().getAllByLinkId(row.linkId)
                        .filter { it.id != row.id && !isCompanionRate(it.currencyRate) }
                        .forEach { expanded[it.id] = it }
                } else {
                    database.detailDao().getAllByLinkId(row.linkId)
                        .filter { it.id != row.id && isCompanionRate(it.currencyRate) }
                        .forEach { expanded[it.id] = it }
                }
            }
            expanded.keys.forEach { id -> hardDeleteDetailInTx(id, expanded) }
        }
    }

    suspend fun hardDeleteDetail(id: Long) = hardDeleteDetails(listOf(id))

    suspend fun restoreAccounts(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val unique = ids.distinct()
        database.withTransaction {
            unique.forEach { database.accountDao().restoreAccount(it) }
        }
    }

    suspend fun restoreAccount(id: Long) = restoreAccounts(listOf(id))

    suspend fun hardDeleteAccounts(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val unique = ids.distinct()
        database.withTransaction {
            unique.forEach {
                database.accountDao().hardDeleteAccount(it)
                clearDefaultAccountIfMatches(it)
            }
        }
    }

    suspend fun hardDeleteAccount(id: Long) = hardDeleteAccounts(listOf(id))

    suspend fun restoreBooks(ids: Collection<Long>, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val unique = ids.distinct()
            database.withTransaction {
                unique.forEach {
                    database.bookDao().restoreBook(it)
                    database.detailDao().restoreAllByBook(it, nowMs)
                }
            }
        }

    suspend fun restoreBook(id: Long, nowMs: Long = System.currentTimeMillis()) =
        restoreBooks(listOf(id), nowMs)

    private suspend fun hardDeleteBookInTx(id: Long) {
        // Delete vectors before details so the detail subquery still resolves this book's rows.
        database.categoryVectorDao().deleteByBook(id)
        database.detailDao().hardDeleteByBook(id)
        database.detailDao().deleteOrphanLinks()
        database.detailDao().deleteOrphanLocations()
        database.budgetDao().deleteFiltersByBook(id)
        database.budgetDao().deleteItemsByBook(id)
        database.budgetDao().deleteGroupsByBook(id)
        database.categoryDao().deleteSmallByBook(id)
        database.categoryDao().deleteBigByBook(id)
        database.tagDao().deleteByBook(id)
        database.tagDao().deleteGroupsByBook(id)
        database.shopDao().deleteByBook(id)
        database.shopDao().deleteGroupsByBook(id)
        database.memberDao().deleteByBook(id)
        database.cyclePlanDao().deleteByBook(id)
        database.templateDao().deleteByBook(id)
        val chartSummaryPrefix = "chart_summary:$id:"
        val coverKey = MasterDataRules.bookCoverConfigKey(id)
        for (cfg in database.appConfigDao().getAll()) {
            if (cfg.key == coverKey || cfg.key.startsWith(chartSummaryPrefix)) {
                database.appConfigDao().delete(cfg.key)
            }
        }
        database.bookDao().hardDeleteBook(id)
    }

    suspend fun hardDeleteBooks(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val unique = ids.distinct()
        database.withTransaction {
            unique.forEach { hardDeleteBookInTx(it) }
        }
    }

    suspend fun hardDeleteBook(id: Long) = hardDeleteBooks(listOf(id))

    // ---------------------------------------------------------------- Category Defaults
    suspend fun saveCategoryDefaultAccount(
        smallCategoryId: Long,
        accountId: Long,
    ) = withContext(Dispatchers.IO) {
        if (smallCategoryId <= 0L) return@withContext
        database.withTransaction {
            val existing = database.appConfigDao().get(DatabaseSeeder.KEY_CATEGORY_DEFAULTS)
            val updated = CategoryDefaultsRules.updateAccountIdJson(existing, smallCategoryId, accountId)
            database.appConfigDao().put(
                AppConfigEntity(
                    key = DatabaseSeeder.KEY_CATEGORY_DEFAULTS,
                    value = updated,
                ),
            )
        }
    }

    suspend fun toggleDetailReconciled(detailId: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val key = "detail_reconciled_ids"
            val existing = database.appConfigDao().get(key)
                ?.split(",")
                ?.mapNotNull { it.toLongOrNull() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (!existing.remove(detailId)) existing.add(detailId)
            database.appConfigDao().put(AppConfigEntity(key, existing.sorted().joinToString(",")))
        }
    }

    suspend fun markAccountReconciled(accountId: Long): Int = withContext(Dispatchers.IO) {
        database.withTransaction {
            val key = "detail_reconciled_ids"
            val existing = database.appConfigDao().get(key)
                ?.split(",")
                ?.mapNotNull { it.toLongOrNull() }
                ?.toMutableSet()
                ?: mutableSetOf()
            val accIds = database.detailDao().getAllActive()
                .filter { it.accountId == accountId || it.account2Id == accountId }
                .map { it.id }
            val toAdd = accIds.filter { it !in existing }
            if (toAdd.isNotEmpty()) {
                existing.addAll(toAdd)
                database.appConfigDao().put(AppConfigEntity(key, existing.sorted().joinToString(",")))
            }
            toAdd.size
        }
    }
}
