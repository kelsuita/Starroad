package com.kelsuita.starroad.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppConfigEntity::class,
        BookEntity::class,
        CurrencyEntity::class,
        AccountGroupEntity::class,
        AccountEntity::class,
        CategoryBigEntity::class,
        CategorySmallEntity::class,
        TagGroupEntity::class,
        TagEntity::class,
        ShopGroupEntity::class,
        ShopEntity::class,
        MemberEntity::class,
        DetailLinkEntity::class,
        LocationEntity::class,
        DetailEntity::class,
        BudgetGroupEntity::class,
        BudgetItemEntity::class,
        BudgetItemFilterEntity::class,
        ImportLogEntity::class,
        ImportResidualEntity::class,
        CyclePlanEntity::class,
        TemplateEntity::class,
        CategoryVectorEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class StarroadDatabase : RoomDatabase() {
    abstract fun appConfigDao(): AppConfigDao
    abstract fun bookDao(): BookDao
    abstract fun currencyDao(): CurrencyDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun tagDao(): TagDao
    abstract fun shopDao(): ShopDao
    abstract fun memberDao(): MemberDao
    abstract fun detailDao(): DetailDao
    abstract fun budgetDao(): BudgetDao
    abstract fun importDao(): ImportDao
    abstract fun cyclePlanDao(): CyclePlanDao
    abstract fun templateDao(): TemplateDao
    abstract fun categoryVectorDao(): CategoryVectorDao

    companion object {
        const val DATABASE_NAME = "starroad.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cycle_plan` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `book_id` INTEGER NOT NULL,
                        `cycle_type` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `detail_type` INTEGER NOT NULL,
                        `amount_cents` INTEGER NOT NULL,
                        `currency_id` INTEGER NOT NULL,
                        `big_type_id` INTEGER NOT NULL,
                        `big_type_name` TEXT,
                        `small_type_id` INTEGER NOT NULL,
                        `small_type_name` TEXT,
                        `account_id` INTEGER NOT NULL,
                        `account2_id` INTEGER NOT NULL,
                        `tag_id` INTEGER NOT NULL,
                        `tag_name` TEXT,
                        `shop_id` INTEGER NOT NULL,
                        `shop_name` TEXT,
                        `remark` TEXT,
                        `frequency_type` INTEGER NOT NULL,
                        `custom_interval_days` INTEGER NOT NULL,
                        `start_time_ms` INTEGER NOT NULL,
                        `next_run_time_ms` INTEGER NOT NULL,
                        `end_mode` INTEGER NOT NULL,
                        `end_time_ms` INTEGER NOT NULL,
                        `total_count` INTEGER NOT NULL,
                        `executed_count` INTEGER NOT NULL,
                        `handling_fee_cents` INTEGER NOT NULL,
                        `handling_fee_mode` INTEGER NOT NULL,
                        `fee_in_credit_limit` INTEGER NOT NULL,
                        `include_remaining_in_account` INTEGER NOT NULL,
                        `remainder_mode` INTEGER NOT NULL,
                        `is_paused` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_cycle_plan_book` ON `cycle_plan` (`book_id`, `is_deleted`)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `template` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `book_id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `detail_type` INTEGER NOT NULL,
                        `amount_cents` INTEGER NOT NULL,
                        `currency_id` INTEGER NOT NULL,
                        `big_type_id` INTEGER NOT NULL,
                        `big_type_name` TEXT,
                        `small_type_id` INTEGER NOT NULL,
                        `small_type_name` TEXT,
                        `account_id` INTEGER NOT NULL,
                        `account2_id` INTEGER NOT NULL,
                        `tag_id` INTEGER NOT NULL,
                        `tag_name` TEXT,
                        `shop_id` INTEGER NOT NULL,
                        `shop_name` TEXT,
                        `member_id` INTEGER NOT NULL,
                        `remark` TEXT,
                        `preferential_cents` INTEGER NOT NULL,
                        `is_pre` INTEGER NOT NULL,
                        `bx` INTEGER NOT NULL,
                        `is_reimbursement` INTEGER NOT NULL,
                        `is_not_include` INTEGER NOT NULL,
                        `is_auto_save` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_template_book` ON `template` (`book_id`, `sort_order`)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `category_vectors` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `text_hash` TEXT NOT NULL,
                        `raw_text` TEXT NOT NULL,
                        `core_text` TEXT NOT NULL,
                        `type` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `sub_category` TEXT NOT NULL,
                        `vector` BLOB NOT NULL,
                        `weight` REAL NOT NULL,
                        `hit_count` INTEGER NOT NULL,
                        `source` INTEGER NOT NULL,
                        `detail_id` INTEGER NOT NULL,
                        `model_version` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `last_hit_at` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_vectors_type_category_sub_category` ON `category_vectors` (`type`, `category`, `sub_category`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_vectors_text_hash_type_category_sub_category` ON `category_vectors` (`text_hash`, `type`, `category`, `sub_category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_vectors_detail_id` ON `category_vectors` (`detail_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_vectors_model_version` ON `category_vectors` (`model_version`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `is_not_include` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Account extras imported from LCH
                db.execSQL("ALTER TABLE `account` ADD COLUMN `max_limit_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `account` ADD COLUMN `show_credit_fee_mark` INTEGER NOT NULL DEFAULT 0")
                // Multi-tag support on detail / cycle_plan
                db.execSQL("ALTER TABLE `detail` ADD COLUMN `tag_ids` TEXT")
                db.execSQL("ALTER TABLE `detail` ADD COLUMN `out_include_handling_fee` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `tag_ids` TEXT")
                db.execSQL("ALTER TABLE `template` ADD COLUMN `tag_ids` TEXT")
                // Cycle plan fields from Xiaoxing CycleDetailModel
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `is_reimbursement` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `bx` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `is_pre` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `interest_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `preferential_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `member_amount` TEXT")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `override_account_amount_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `override_account2_amount_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `out_include_handling_fee` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `cycle_plan` ADD COLUMN `custom_schedule_json` TEXT")
                // Template fee/interest fields
                db.execSQL("ALTER TABLE `template` ADD COLUMN `handling_fee_cents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `template` ADD COLUMN `out_include_handling_fee` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `template` ADD COLUMN `interest_cents` INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: StarroadDatabase? = null

        fun getInstance(context: Context): StarroadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StarroadDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(
                        object : Callback() {
                            override fun onOpen(db: SupportSQLiteDatabase) {
                                super.onOpen(db)
                                db.execSQL("PRAGMA foreign_keys = ON")
                            }
                        },
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
