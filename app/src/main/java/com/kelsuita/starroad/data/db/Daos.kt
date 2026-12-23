package com.kelsuita.starroad.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppConfigDao {
    @Query("SELECT * FROM app_config")
    fun observeAll(): Flow<List<AppConfigEntity>>

    @Query("SELECT * FROM app_config")
    suspend fun getAll(): List<AppConfigEntity>

    @Query("SELECT value FROM app_config WHERE key = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: AppConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(entries: List<AppConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entries: List<AppConfigEntity>)

    @Query("DELETE FROM app_config")
    suspend fun clearAll()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM book WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActive(): List<BookEntity>

    @Query("SELECT * FROM book WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: BookEntity): Long

    @Query("DELETE FROM book")
    suspend fun clearAll()
}

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM currency WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(): Flow<List<CurrencyEntity>>

    @Query("SELECT * FROM currency WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActive(): List<CurrencyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CurrencyEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(items: List<CurrencyEntity>)

    @Query("DELETE FROM currency")
    suspend fun clearAll()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM account WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveAccounts(): List<AccountEntity>

    @Query("SELECT * FROM account_group WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveGroups(): Flow<List<AccountGroupEntity>>

    @Query("SELECT * FROM account_group WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveGroups(): List<AccountGroupEntity>

    @Query("UPDATE account_group SET is_closed = :isClosed WHERE id = :groupId")
    suspend fun setGroupClosed(groupId: Long, isClosed: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(items: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<AccountGroupEntity>)

    @Query("DELETE FROM account")
    suspend fun clearAccounts()

    @Query("DELETE FROM account_group")
    suspend fun clearGroups()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category_big WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeBig(bookId: Long): Flow<List<CategoryBigEntity>>

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeSmall(bookId: Long): Flow<List<CategorySmallEntity>>

    @Query("SELECT COUNT(*) FROM category_big WHERE book_id = :bookId")
    suspend fun countBigForBook(bookId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBigAll(items: List<CategoryBigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmallAll(items: List<CategorySmallEntity>)

    @Query("DELETE FROM category_small")
    suspend fun clearSmall()

    @Query("DELETE FROM category_big")
    suspend fun clearBig()
}

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<TagGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TagEntity>)

    @Query("DELETE FROM tag")
    suspend fun clearAll()

    @Query("DELETE FROM tag_group")
    suspend fun clearGroups()
}

@Dao
interface ShopDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<ShopGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShopEntity>)

    @Query("DELETE FROM shop")
    suspend fun clearAll()

    @Query("DELETE FROM shop_group")
    suspend fun clearGroups()
}

@Dao
interface MemberDao {
    @Query("SELECT COUNT(*) FROM member WHERE book_id = :bookId")
    suspend fun countForBook(bookId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: MemberEntity): Long

    @Query("DELETE FROM member")
    suspend fun clearAll()
}

@Dao
interface DetailDao {
    @Query("SELECT * FROM detail WHERE is_deleted = 0 ORDER BY time_ms DESC, id DESC")
    fun observeAllActive(): Flow<List<DetailEntity>>

    @Query("SELECT * FROM detail WHERE book_id = :bookId AND is_deleted = 0 ORDER BY time_ms DESC, id DESC")
    fun observeActiveByBook(bookId: Long): Flow<List<DetailEntity>>

    @Query("SELECT * FROM detail WHERE book_id = :bookId AND is_deleted = 0 AND is_pre = 0 ORDER BY time_ms DESC, id DESC LIMIT :limit")
    fun observeRecentByBook(bookId: Long, limit: Int): Flow<List<DetailEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetails(items: List<DetailEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(items: List<DetailLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocations(items: List<LocationEntity>)

    @Query("DELETE FROM detail")
    suspend fun clearDetails()

    @Query("DELETE FROM detail_link")
    suspend fun clearLinks()

    @Query("DELETE FROM location")
    suspend fun clearLocations()
}

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<BudgetGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<BudgetItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilters(items: List<BudgetItemFilterEntity>)

    @Query("DELETE FROM budget_item_filter")
    suspend fun clearFilters()

    @Query("DELETE FROM budget_item")
    suspend fun clearItems()

    @Query("DELETE FROM budget_group")
    suspend fun clearGroups()
}

@Dao
interface ImportDao {
    @Query("SELECT * FROM import_log ORDER BY imported_at_ms DESC, id DESC LIMIT 10")
    fun observeLogs(): Flow<List<ImportLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ImportLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResiduals(items: List<ImportResidualEntity>)

    @Query("DELETE FROM import_log")
    suspend fun clearLogs()

    @Query("DELETE FROM import_residual")
    suspend fun clearResiduals()
}
