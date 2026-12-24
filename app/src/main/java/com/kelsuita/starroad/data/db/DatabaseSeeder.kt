package com.kelsuita.starroad.data.db

import androidx.room.withTransaction
import com.kelsuita.starroad.data.tr

/**
 * Idempotent first-launch database seeder.
 * Strictly inserts NO sample accounts or sample details — only default config, built-in
 * currencies (CNY id=0), default book (id=1), default member, and system/default categories.
 */
object DatabaseSeeder {
    const val KEY_SCHEMA_VERSION = "schema_version"
    const val KEY_CURRENT_BOOK_ID = "current_book_id"
    const val KEY_MONTH_START = "month_start"
    const val KEY_WEEK_START = "week_start"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_THEME_AMOUNT = "theme_amount"
    const val KEY_HOME_DETAIL_COUNT = "home_detail_count"
    const val KEY_DEFAULT_ACCOUNT_ID = "default_account_id"
    const val KEY_TAG_MULTI = "tag_multi"
    const val KEY_BUDGET_USE_FILTER = "budget_use_filter"
    const val KEY_SEARCH_HISTORY = "search_history_json"
    const val KEY_CATEGORY_DEFAULTS = "category_defaults_json"

    fun defaultConfigEntries(): List<AppConfigEntity> = listOf(
        AppConfigEntity(KEY_SCHEMA_VERSION, "1"),
        AppConfigEntity(KEY_CURRENT_BOOK_ID, "1"),
        AppConfigEntity(KEY_MONTH_START, "1"),
        AppConfigEntity(KEY_WEEK_START, "1"),
        AppConfigEntity(KEY_THEME_MODE, "0"),
        AppConfigEntity(KEY_THEME_AMOUNT, "1"), // 1 = expense red / income green
        AppConfigEntity(KEY_HOME_DETAIL_COUNT, "4"),
        AppConfigEntity(KEY_DEFAULT_ACCOUNT_ID, "0"),
        AppConfigEntity(KEY_TAG_MULTI, "0"),
        AppConfigEntity(KEY_BUDGET_USE_FILTER, "1"),
    )

    private fun builtInCurrencies(): List<CurrencyEntity> = listOf(
        CurrencyEntity(id = 0, code = "CNY", name = tr("currency.cny"), rate = 1.0, isCustom = 0, isUsed = 1, sortOrder = 0),
        CurrencyEntity(id = 1, code = "USD", name = tr("currency.usd"), rate = 7.20, isCustom = 0, isUsed = 1, sortOrder = 1),
        CurrencyEntity(id = 2, code = "HKD", name = tr("currency.hkd"), rate = 0.92, isCustom = 0, isUsed = 1, sortOrder = 2),
        CurrencyEntity(id = 3, code = "EUR", name = tr("currency.eur"), rate = 7.80, isCustom = 0, isUsed = 1, sortOrder = 3),
        CurrencyEntity(id = 4, code = "JPY", name = tr("currency.jpy"), rate = 0.048, isCustom = 0, isUsed = 1, sortOrder = 4),
        CurrencyEntity(id = 5, code = "GBP", name = tr("currency.gbp"), rate = 9.10, isCustom = 0, isUsed = 1, sortOrder = 5),
        CurrencyEntity(id = 6, code = "TWD", name = tr("currency.twd"), rate = 0.22, isCustom = 0, isUsed = 1, sortOrder = 6),
        CurrencyEntity(id = 7, code = "SGD", name = tr("currency.sgd"), rate = 5.35, isCustom = 0, isUsed = 1, sortOrder = 7),
        CurrencyEntity(id = 8, code = "AUD", name = tr("currency.aud"), rate = 4.70, isCustom = 0, isUsed = 1, sortOrder = 8),
        CurrencyEntity(id = 9, code = "CAD", name = tr("currency.cad"), rate = 5.20, isCustom = 0, isUsed = 1, sortOrder = 9),
        CurrencyEntity(id = 10, code = "KRW", name = tr("currency.krw"), rate = 0.0052, isCustom = 0, isUsed = 1, sortOrder = 10),
    )

    suspend fun seedIfNeeded(db: StarroadDatabase, nowMs: Long = System.currentTimeMillis()) {
        db.withTransaction {
            db.appConfigDao().insertIfAbsent(defaultConfigEntries())
            db.currencyDao().insertIgnoreAll(builtInCurrencies())

            val existingBook = db.bookDao().getById(1L)
            if (existingBook == null) {
                db.bookDao().insertIgnore(
                    BookEntity(
                        id = 1L,
                        name = tr("common.default_book"),
                        currencyId = 0,
                        sortOrder = 1,
                        createdAtMs = nowMs,
                    ),
                )
            }

            if (db.memberDao().countForBook(1L) == 0) {
                db.memberDao().insertIgnore(
                    MemberEntity(
                        id = 1L,
                        bookId = 1L,
                        name = tr("common.default_member"),
                        isDefault = 1,
                        sortOrder = 1,
                    ),
                )
            }

            if (db.categoryDao().countBigForBook(1L) == 0) {
                val (bigList, smallList) = defaultCategoriesForBook(bookId = 1L)
                db.categoryDao().insertBigAll(bigList)
                db.categoryDao().insertSmallAll(smallList)
            }
        }
    }

    fun defaultCategoriesForBook(
        bookId: Long,
        startBigId: Long = 1L,
        startSmallId: Long = 1L,
    ): Pair<List<CategoryBigEntity>, List<CategorySmallEntity>> {
        var bigId = startBigId
        var smallId = startSmallId
        val bigs = mutableListOf<CategoryBigEntity>()
        val smalls = mutableListOf<CategorySmallEntity>()

        fun addBig(name: String, detailType: Int, tint: Int, icon: String, isSystem: Int = 0): Long {
            val id = bigId++
            bigs += CategoryBigEntity(
                id = id,
                bookId = bookId,
                name = name,
                icon = icon,
                tint = tint,
                detailType = detailType,
                sortOrder = id,
                isSystem = isSystem,
            )
            return id
        }

        fun addSmall(big: Long, name: String, detailType: Int, tint: Int, icon: String, isSystem: Int = 0) {
            val id = smallId++
            smalls += CategorySmallEntity(
                id = id,
                bookId = bookId,
                bigTypeId = big,
                name = name,
                icon = icon,
                tint = tint,
                detailType = detailType,
                sortOrder = id,
                isSystem = isSystem,
            )
        }

        // System categories (detail_type = 4, is_system = 1)
        val sys = addBig(tr("category.system_group"), 4, 0, "system", isSystem = 1)
        addSmall(sys, tr("category.system.balance_adjust"), 4, 0, "balance", isSystem = 1)
        addSmall(sys, tr("category.system.refund"), 4, 0, "refund", isSystem = 1)
        addSmall(sys, tr("category.system.installment"), 4, 0, "installment", isSystem = 1)
        addSmall(sys, tr("category.system.transfer"), 2, 0, "transfer", isSystem = 1)
        addSmall(sys, tr("category.system.repay"), 2, 0, "repay", isSystem = 1)

        // Default expense categories
        val food = addBig(tr("category.expense.food"), 0, 1, "food")
        addSmall(food, tr("category.expense.breakfast"), 0, 1, "breakfast")
        addSmall(food, tr("category.expense.lunch"), 0, 1, "lunch")
        addSmall(food, tr("category.expense.dinner"), 0, 1, "dinner")
        addSmall(food, tr("category.expense.snack"), 0, 1, "snack")

        val transport = addBig(tr("category.expense.transport"), 0, 2, "transport")
        addSmall(transport, tr("category.expense.commute"), 0, 2, "commute")
        addSmall(transport, tr("category.expense.taxi"), 0, 2, "taxi")

        val shopping = addBig(tr("category.expense.shopping"), 0, 3, "shopping")
        addSmall(shopping, tr("category.expense.daily"), 0, 3, "daily")
        addSmall(shopping, tr("category.expense.clothing"), 0, 3, "clothing")
        addSmall(shopping, tr("category.expense.digital"), 0, 3, "digital")

        val living = addBig(tr("category.expense.living"), 0, 4, "living")
        addSmall(living, tr("category.expense.rent"), 0, 4, "rent")
        addSmall(living, tr("category.expense.utilities"), 0, 4, "utilities")

        // Default income categories
        val salary = addBig(tr("category.income.salary"), 1, 5, "salary")
        addSmall(salary, tr("category.income.paycheck"), 1, 5, "paycheck")
        addSmall(salary, tr("category.income.bonus"), 1, 5, "bonus")

        val otherIncome = addBig(tr("category.income.other"), 1, 6, "income")
        addSmall(otherIncome, tr("category.income.part_time"), 1, 6, "part_time")
        addSmall(otherIncome, tr("category.income.interest"), 1, 6, "interest")

        return bigs to smalls
    }
}
