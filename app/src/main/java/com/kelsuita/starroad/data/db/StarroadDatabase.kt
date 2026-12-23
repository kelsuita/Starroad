package com.kelsuita.starroad.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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
    ],
    version = 1,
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

    companion object {
        const val DATABASE_NAME = "starroad.db"

        @Volatile
        private var instance: StarroadDatabase? = null

        fun getInstance(context: Context): StarroadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StarroadDatabase::class.java,
                    DATABASE_NAME,
                )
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
