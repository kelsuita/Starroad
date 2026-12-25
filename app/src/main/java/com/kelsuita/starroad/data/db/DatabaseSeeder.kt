package com.kelsuita.starroad.data.db

import androidx.room.withTransaction
import com.kelsuita.starroad.data.tr

/**
 * Idempotent first-launch database seeder.
 * Strictly inserts NO sample accounts or sample details — only default config, built-in
 * currencies (CNY id=0), default book (id=1), default member, and Xiaoxing's complete
 * built-in category catalog (14 big categories, 168 small categories).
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
            db.currencyDao().deleteMisplacedCnyRows()
            db.currencyDao().insertIgnoreAllPreservingIds(builtInCurrencies())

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

            val bigCount = db.categoryDao().countBigForBook(1L)
            val shouldUpgradeLegacySeed = bigCount in 1..7 && db.detailDao().countAll() == 0
            if (bigCount == 0 || shouldUpgradeLegacySeed) {
                if (shouldUpgradeLegacySeed) {
                    db.categoryDao().deleteSmallByBook(1L)
                    db.categoryDao().deleteBigByBook(1L)
                }
                val (bigList, smallList) = defaultCategoriesForBook(bookId = 1L)
                db.categoryDao().insertBigAll(bigList)
                db.categoryDao().insertSmallAll(smallList)
            }
        }
    }

    private data class SmallSeed(
        val name: String,
        val icon: String = name,
        val useCount: Long = 0L,
    )

    /**
     * Generates Xiaoxing's complete built-in category catalog (14 big categories, 168 small
     * categories) matching original `DataStore.D / A / G / y / E`:
     * - Expense (0): 10 big groups, 136 small categories
     * - Income (1): 1 big group, 21 small categories
     * - Transfer (2): 1 big group, 4 small categories
     * - Borrow (3): 1 big group, 4 small categories
     * - System (4): 1 big group, 3 small categories
     */
    fun defaultCategoriesForBook(
        bookId: Long,
        startBigId: Long = 1L,
        startSmallId: Long = 1L,
    ): Pair<List<CategoryBigEntity>, List<CategorySmallEntity>> {
        var bigId = startBigId
        var smallId = startSmallId
        val bigs = mutableListOf<CategoryBigEntity>()
        val smalls = mutableListOf<CategorySmallEntity>()

        fun addGroup(
            bigName: String,
            detailType: Int,
            tint: Int,
            bigIcon: String,
            items: List<SmallSeed>,
            isSystem: Int = 0,
        ) {
            val bId = bigId++
            bigs += CategoryBigEntity(
                id = bId,
                bookId = bookId,
                name = bigName,
                icon = bigIcon,
                tint = tint,
                detailType = detailType,
                sortOrder = bId,
                isSystem = isSystem,
            )
            items.forEach { item ->
                val sId = smallId++
                smalls += CategorySmallEntity(
                    id = sId,
                    bookId = bookId,
                    bigTypeId = bId,
                    name = item.name,
                    icon = item.icon,
                    tint = tint,
                    detailType = detailType,
                    useCount = item.useCount,
                    sortOrder = sId,
                    isSystem = isSystem,
                )
            }
        }

        // System categories (detail_type = 4, is_system = 1)
        addGroup(
            bigName = "系统",
            detailType = 4,
            tint = 0,
            bigIcon = "Borrow",
            isSystem = 1,
            items = listOf(
                SmallSeed("余额变更", "balance"),
                SmallSeed("退款", "refund"),
                SmallSeed("账单分期", "installment"),
            ),
        )

        // Expense categories (detail_type = 0, 10 big groups, 136 small categories)
        addGroup(
            bigName = "餐饮",
            detailType = 0,
            tint = 1,
            bigIcon = "Food",
            items = listOf(
                SmallSeed("早餐", useCount = 9_999_999_999L),
                SmallSeed("午餐", useCount = 999_999_999L),
                SmallSeed("晚餐", useCount = 99_999_999L),
                SmallSeed("夜宵", useCount = 9_999_999L),
                SmallSeed("买菜原料", useCount = 2L),
                SmallSeed("饮料", useCount = 1L),
                SmallSeed("水果", useCount = 1L),
                SmallSeed("下午茶"),
                SmallSeed("零食"),
                SmallSeed("油盐酱醋"),
                SmallSeed("餐卡充值"),
                SmallSeed("伙食费"),
                SmallSeed("外卖会员"),
                SmallSeed("小吃"),
                SmallSeed("酒水"),
                SmallSeed("餐饮其它"),
            ),
        )

        addGroup(
            bigName = "交通",
            detailType = 0,
            tint = 2,
            bigIcon = "Car",
            items = listOf(
                SmallSeed("公交", useCount = 1L),
                SmallSeed("打车", useCount = 1L),
                SmallSeed("加油"),
                SmallSeed("充电"),
                SmallSeed("停车费"),
                SmallSeed("地铁"),
                SmallSeed("火车"),
                SmallSeed("长途汽车"),
                SmallSeed("飞机"),
                SmallSeed("自行车"),
                SmallSeed("船舶"),
                SmallSeed("保养维修"),
                SmallSeed("过路过桥"),
                SmallSeed("罚款赔偿"),
                SmallSeed("车款车贷"),
                SmallSeed("车险"),
                SmallSeed("洗车"),
                SmallSeed("公交卡充值"),
                SmallSeed("交通其它"),
            ),
        )

        addGroup(
            bigName = "购物",
            detailType = 0,
            tint = 3,
            bigIcon = "Shopping",
            items = listOf(
                SmallSeed("服饰鞋包"),
                SmallSeed("家居百货"),
                SmallSeed("电器"),
                SmallSeed("生活用品", useCount = 1L),
                SmallSeed("宝宝用品"),
                SmallSeed("化妆护肤"),
                SmallSeed("烟酒"),
                SmallSeed("电子数码"),
                SmallSeed("软件会员"),
                SmallSeed("虚拟充值"),
                SmallSeed("文具玩具"),
                SmallSeed("报刊书籍"),
                SmallSeed("珠宝首饰"),
                SmallSeed("家具家纺"),
                SmallSeed("保健用品"),
                SmallSeed("摄影文印"),
                SmallSeed("配眼镜"),
                SmallSeed("购物其它"),
            ),
        )

        addGroup(
            bigName = "娱乐",
            detailType = 0,
            tint = 6,
            bigIcon = "Play",
            items = listOf(
                SmallSeed("电影"),
                SmallSeed("旅游度假"),
                SmallSeed("网游电玩"),
                SmallSeed("影视会员"),
                SmallSeed("麻将棋牌"),
                SmallSeed("洗浴足浴"),
                SmallSeed("运动健身"),
                SmallSeed("花鸟宠物"),
                SmallSeed("聚会玩乐"),
                SmallSeed("茶酒咖啡"),
                SmallSeed("KTV", icon = "卡拉OK"),
                SmallSeed("歌舞演出"),
                SmallSeed("亲子活动"),
                SmallSeed("娱乐其它"),
            ),
        )

        addGroup(
            bigName = "居家",
            detailType = 0,
            tint = 4,
            bigIcon = "Home",
            items = listOf(
                SmallSeed("水电燃气", useCount = 1L),
                SmallSeed("住宿房租", useCount = 1L),
                SmallSeed("话费", useCount = 1L),
                SmallSeed("美发美容"),
                SmallSeed("材料建材"),
                SmallSeed("房款房贷"),
                SmallSeed("快递邮政"),
                SmallSeed("电脑宽带"),
                SmallSeed("家政服务"),
                SmallSeed("物业费"),
                SmallSeed("婚纱摄影"),
                SmallSeed("运货搬家"),
                SmallSeed("手续费"),
                SmallSeed("漏记款"),
                SmallSeed("居家其它"),
            ),
        )

        addGroup(
            bigName = "医疗",
            detailType = 0,
            tint = 8,
            bigIcon = "Medical",
            items = listOf(
                SmallSeed("医疗药品"),
                SmallSeed("挂号门诊"),
                SmallSeed("养身保健"),
                SmallSeed("疫苗费"),
                SmallSeed("住院费"),
                SmallSeed("体检费"),
                SmallSeed("产检费"),
                SmallSeed("养老院"),
                SmallSeed("洗牙补牙"),
                SmallSeed("医疗其它"),
            ),
        )

        addGroup(
            bigName = "教育",
            detailType = 0,
            tint = 7,
            bigIcon = "School",
            items = listOf(
                SmallSeed("学杂教材"),
                SmallSeed("学费"),
                SmallSeed("培训考试"),
                SmallSeed("幼儿教育"),
                SmallSeed("家教补习"),
                SmallSeed("出国留学"),
                SmallSeed("助学贷款"),
                SmallSeed("教育其它"),
            ),
        )

        addGroup(
            bigName = "投资",
            detailType = 0,
            tint = 9,
            bigIcon = "Investment",
            items = listOf(
                SmallSeed("利息支出"),
                SmallSeed("保险"),
                SmallSeed("出资"),
                SmallSeed("基金"),
                SmallSeed("股票"),
                SmallSeed("P2P"),
                SmallSeed("数字货币"),
                SmallSeed("不动产"),
                SmallSeed("理财产品"),
                SmallSeed("投资贷款"),
                SmallSeed("银行存款"),
                SmallSeed("证券期货"),
                SmallSeed("外汇"),
                SmallSeed("贵金属"),
                SmallSeed("收藏品"),
                SmallSeed("投资其它"),
            ),
        )

        addGroup(
            bigName = "人情",
            detailType = 0,
            tint = 10,
            bigIcon = "Money",
            items = listOf(
                SmallSeed("礼金红包"),
                SmallSeed("物品"),
                SmallSeed("孝敬"),
                SmallSeed("请客"),
                SmallSeed("给予"),
                SmallSeed("代付款"),
                SmallSeed("慈善捐款"),
                SmallSeed("人情其它"),
            ),
        )

        addGroup(
            bigName = "生意",
            detailType = 0,
            tint = 11,
            bigIcon = "Store",
            items = listOf(
                SmallSeed("进货采购"),
                SmallSeed("人工支出"),
                SmallSeed("材料辅助"),
                SmallSeed("办公费用"),
                SmallSeed("交通运输"),
                SmallSeed("工程付款"),
                SmallSeed("运营费"),
                SmallSeed("会务费"),
                SmallSeed("营销广告"),
                SmallSeed("店面租金"),
                SmallSeed("注册登记"),
                SmallSeed("生意其它"),
            ),
        )

        // Income categories (detail_type = 1, 1 big group, 21 small categories)
        addGroup(
            bigName = "收入",
            detailType = 1,
            tint = 5,
            bigIcon = "Income",
            items = listOf(
                SmallSeed("工资薪水", useCount = 10L),
                SmallSeed("兼职外快"),
                SmallSeed("营业收入"),
                SmallSeed("红包", useCount = 2L),
                SmallSeed("利息", useCount = 2L),
                SmallSeed("销售款"),
                SmallSeed("退款返款", useCount = 2L),
                SmallSeed("报销款", useCount = 2L),
                SmallSeed("福利补贴", useCount = 1L),
                SmallSeed("应收款"),
                SmallSeed("生活费", useCount = 1L),
                SmallSeed("奖金", useCount = 1L),
                SmallSeed("基金", useCount = 1L),
                SmallSeed("礼金"),
                SmallSeed("租金", useCount = 1L),
                SmallSeed("股票", useCount = 1L),
                SmallSeed("保险"),
                SmallSeed("工程款"),
                SmallSeed("赔付款"),
                SmallSeed("漏记款", useCount = 1L),
                SmallSeed("其它"),
            ),
        )

        // Transfer categories (detail_type = 2, 1 big group, 4 small categories)
        addGroup(
            bigName = "转账",
            detailType = 2,
            tint = 2,
            bigIcon = "Transfer",
            items = listOf(
                SmallSeed("账户互转", useCount = 9_999_999_999L),
                SmallSeed("信用还款", useCount = 999_999_999L),
                SmallSeed("理财买入", useCount = 99_999_999L),
                SmallSeed("理财赎回", useCount = 9_999_999L),
            ),
        )

        // Borrow categories (detail_type = 3, 1 big group, 4 small categories)
        addGroup(
            bigName = "借贷",
            detailType = 3,
            tint = 6,
            bigIcon = "Borrow",
            items = listOf(
                SmallSeed("借入", useCount = 9_999_999_999L),
                SmallSeed("借出", useCount = 999_999_999L),
                SmallSeed("还款"),
                SmallSeed("收款"),
            ),
        )

        return bigs to smalls
    }
}
