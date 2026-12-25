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
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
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

    fun canDeleteOrRenameCategory(isSystem: Int): Boolean = isSystem == 0

    fun balanceAdjustmentDelta(targetCents: Long, currentCents: Long): Long = targetCents - currentCents

    fun bookCoverConfigKey(bookId: Long): String = "book_cover_$bookId"

    val bookTemplateLabels: List<String> = listOf(
        "日常账本（默认分类）",
        "旅行出游",
        "房屋装修",
        "宝宝成长",
        "个人理财",
        "人情往来",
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
            // Seed default member for this book
            database.memberDao().insertMember(
                MemberEntity(
                    bookId = bookId,
                    name = tr("common.default_member"),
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
                for (d in details) {
                    val convertedAmt = Money.convert(d.amountCents, oldRate, newRate)
                    val convertedRefund = Money.convert(d.refundAmountCents, oldRate, newRate)
                    database.detailDao().updateDetail(
                        d.copy(
                            baseCurrencyId = book.currencyId,
                            amountCents = convertedAmt,
                            baseCurrencyAmountCents = convertedAmt,
                            refundAmountCents = convertedRefund,
                            lastUpdateTimeMs = nowMs,
                        ),
                    )
                }
            }
            database.bookDao().updateBook(book.copy(name = book.name.trim()))
        }
    }

    /** Returns false when refusing to delete the last remaining active book. */
    suspend fun softDeleteBook(bookId: Long): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val active = database.bookDao().getActive()
            if (!MasterDataRules.canDeleteBook(active.size)) return@withTransaction false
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

    // ---------------------------------------------------------------- Accounts
    suspend fun saveAccount(
        account: AccountEntity,
        initialBalanceCents: Long = 0L,
        currentBookId: Long = 1L,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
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
            savedId
        }
    }

    suspend fun adjustAccountBalance(
        accountId: Long,
        currencyId: Int,
        targetCents: Long,
        currentCents: Long,
        bookId: Long,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        val delta = MasterDataRules.balanceAdjustmentDelta(targetCents, currentCents)
        if (delta == 0L) return@withContext
        database.withTransaction {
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
        database.accountDao().softDeleteAccount(accountId)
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

    suspend fun createCustomAccountGroup(name: String): Long = withContext(Dispatchers.IO) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Invalid group name" }
        database.withTransaction {
            val all = database.accountDao().getAllGroups()
            val nextId = maxOf(100L, (all.maxOfOrNull { it.id } ?: 99L) + 1L)
            val nextOrder = (all.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
            database.accountDao().insertGroup(
                AccountGroupEntity(
                    id = nextId,
                    name = clean,
                    sortOrder = nextOrder,
                ),
            )
            nextId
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
                val final = if (!MasterDataRules.canDeleteOrRenameCategory(old.isSystem)) {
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
                val final = if (!MasterDataRules.canDeleteOrRenameCategory(old.isSystem)) {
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
        if (!MasterDataRules.canDeleteOrRenameCategory(old.isSystem)) return@withContext false
        database.categoryDao().softDeleteSmall(smallId)
        true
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

    suspend fun reorderShops(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id -> database.shopDao().updateSortOrder(id, idx.toLong()) }
        }
    }

    // ---------------------------------------------------------------- Members
    suspend fun saveMember(member: MemberEntity): Long = withContext(Dispatchers.IO) {
        if (member.id == 0L) {
            database.memberDao().insertMember(member.copy(name = member.name.trim(), sortOrder = database.memberDao().maxSortOrder(member.bookId) + 1L))
        } else {
            database.memberDao().updateMember(member.copy(name = member.name.trim()))
            member.id
        }
    }

    suspend fun softDeleteMember(memberId: Long): Boolean = withContext(Dispatchers.IO) {
        val m = database.memberDao().getById(memberId) ?: return@withContext false
        if (!MasterDataRules.canDeleteMember(m)) return@withContext false
        database.memberDao().softDeleteMember(memberId)
        true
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

    // ---------------------------------------------------------------- Recycle Bin
    suspend fun restoreDetail(id: Long, nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.detailDao().restoreById(id, nowMs)
            database.detailDao().restoreRefundChildrenForParent(id, nowMs)
        }
    }

    suspend fun hardDeleteDetail(id: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.detailDao().deleteAllRefundChildren(id)
            database.detailDao().hardDeleteById(id)
        }
    }

    suspend fun restoreAccount(id: Long) = withContext(Dispatchers.IO) {
        database.accountDao().restoreAccount(id)
    }

    suspend fun hardDeleteAccount(id: Long) = withContext(Dispatchers.IO) {
        database.accountDao().hardDeleteAccount(id)
    }

    suspend fun restoreBook(id: Long) = withContext(Dispatchers.IO) {
        database.bookDao().restoreBook(id)
    }

    suspend fun hardDeleteBook(id: Long) = withContext(Dispatchers.IO) {
        database.bookDao().hardDeleteBook(id)
    }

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
        val key = "detail_reconciled_ids"
        val existing = database.appConfigDao().get(key)
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?.toMutableSet()
            ?: mutableSetOf()
        if (!existing.remove(detailId)) existing.add(detailId)
        database.appConfigDao().put(AppConfigEntity(key, existing.sorted().joinToString(",")))
    }

    suspend fun markAccountReconciled(accountId: Long): Int = withContext(Dispatchers.IO) {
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
        if (toAdd.isEmpty()) return@withContext 0
        existing.addAll(toAdd)
        database.appConfigDao().put(AppConfigEntity(key, existing.sorted().joinToString(",")))
        toAdd.size
    }
}
