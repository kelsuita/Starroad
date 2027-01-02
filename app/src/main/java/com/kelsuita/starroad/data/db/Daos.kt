package com.kelsuita.starroad.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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

    @Query("DELETE FROM app_config WHERE key = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM app_config")
    suspend fun clearAll()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM book ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT * FROM book WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActive(): List<BookEntity>

    @Query("SELECT * FROM book WHERE is_deleted = 1 ORDER BY sort_order ASC, id ASC")
    fun observeDeleted(): Flow<List<BookEntity>>

    @Query("UPDATE book SET is_deleted = 0 WHERE id = :id")
    suspend fun restoreBook(id: Long)

    @Query("DELETE FROM book WHERE id = :id")
    suspend fun hardDeleteBook(id: Long)

    @Query("SELECT * FROM book WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookEntity?

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM book")
    suspend fun maxSortOrder(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(item: BookEntity): Long

    @Update
    suspend fun updateBook(item: BookEntity)

    @Query("UPDATE book SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteBook(id: Long)

    @Query("UPDATE book SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Query("UPDATE book SET chart_books = :chartBooks WHERE id = :bookId")
    suspend fun updateChartBooks(bookId: Long, chartBooks: String?)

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

    @Query("SELECT * FROM currency ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<CurrencyEntity>

    @Query("SELECT * FROM currency WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CurrencyEntity?

    @Query("SELECT COALESCE(MAX(id), 0) FROM currency WHERE is_custom = 1")
    suspend fun maxCustomId(): Long

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM currency")
    suspend fun maxSortOrder(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCurrency(item: CurrencyEntity): Long

    @Update
    suspend fun updateCurrency(item: CurrencyEntity)

    @Query("UPDATE currency SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteCurrency(id: Long)

    @Query("UPDATE currency SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CurrencyEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(items: List<CurrencyEntity>)

    // Room treats id == 0L as unset for @PrimaryKey(autoGenerate = true), turning CNY (id = 0)
    // into an auto-generated ID that gets overwritten by USD (id = 1) or misplaced. Explicit SQL
    // INSERT binds literal 0 so CNY always keeps id = 0.
    @Query(
        """
        INSERT OR REPLACE INTO currency (id, code, name, rate, is_auto, is_custom, is_used, sort_order, is_deleted)
        VALUES (:id, :code, :name, :rate, :isAuto, :isCustom, :isUsed, :sortOrder, :isDeleted)
        """,
    )
    suspend fun upsertExact(
        id: Long,
        code: String,
        name: String,
        rate: Double,
        isAuto: Int,
        isCustom: Int,
        isUsed: Int,
        sortOrder: Long,
        isDeleted: Int,
    )

    @Query(
        """
        INSERT OR IGNORE INTO currency (id, code, name, rate, is_auto, is_custom, is_used, sort_order, is_deleted)
        VALUES (:id, :code, :name, :rate, :isAuto, :isCustom, :isUsed, :sortOrder, :isDeleted)
        """,
    )
    suspend fun insertIgnoreExact(
        id: Long,
        code: String,
        name: String,
        rate: Double,
        isAuto: Int,
        isCustom: Int,
        isUsed: Int,
        sortOrder: Long,
        isDeleted: Int,
    )

    @Query("DELETE FROM currency WHERE code = 'CNY' AND id != 0")
    suspend fun deleteMisplacedCnyRows()

    @Transaction
    suspend fun insertAllPreservingIds(items: List<CurrencyEntity>) {
        for (item in items) {
            upsertExact(
                id = item.id,
                code = item.code,
                name = item.name,
                rate = item.rate,
                isAuto = item.isAuto,
                isCustom = item.isCustom,
                isUsed = item.isUsed,
                sortOrder = item.sortOrder,
                isDeleted = item.isDeleted,
            )
        }
    }

    @Transaction
    suspend fun insertIgnoreAllPreservingIds(items: List<CurrencyEntity>) {
        for (item in items) {
            insertIgnoreExact(
                id = item.id,
                code = item.code,
                name = item.name,
                rate = item.rate,
                isAuto = item.isAuto,
                isCustom = item.isCustom,
                isUsed = item.isUsed,
                sortOrder = item.sortOrder,
                isDeleted = item.isDeleted,
            )
        }
    }

    @Query("DELETE FROM currency")
    suspend fun clearAll()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM account WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveAccounts(): List<AccountEntity>

    @Query("SELECT * FROM account ORDER BY sort_order ASC, id ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account ORDER BY sort_order ASC, id ASC")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Query("SELECT * FROM account WHERE is_deleted = 1 AND delete_state != 2 ORDER BY sort_order ASC, id ASC")
    fun observeDeletedAccounts(): Flow<List<AccountEntity>>

    @Query("UPDATE account SET is_deleted = 0, delete_state = 0 WHERE id = :id")
    suspend fun restoreAccount(id: Long)

    @Query("UPDATE account SET is_deleted = 1, delete_state = 2 WHERE id = :id")
    suspend fun hardDeleteAccount(id: Long)

    @Query("SELECT * FROM account WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM account")
    suspend fun maxAccountSortOrder(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(item: AccountEntity): Long

    @Update
    suspend fun updateAccount(item: AccountEntity)

    @Query("UPDATE account SET is_deleted = 1, delete_state = 1 WHERE id = :id")
    suspend fun softDeleteAccount(id: Long)

    @Query("UPDATE account SET sort_order = :order WHERE id = :id")
    suspend fun updateAccountSortOrder(id: Long, order: Long)

    @Query("UPDATE account SET recent_use_at_ms = :timeMs WHERE id = :accountId")
    suspend fun updateRecentUse(accountId: Long, timeMs: Long)

    @Query("SELECT * FROM account_group WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveGroups(): Flow<List<AccountGroupEntity>>

    @Query("SELECT * FROM account_group WHERE is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveGroups(): List<AccountGroupEntity>

    @Query("SELECT * FROM account_group ORDER BY sort_order ASC, id ASC")
    suspend fun getAllGroups(): List<AccountGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(item: AccountGroupEntity): Long

    @Update
    suspend fun updateGroup(item: AccountGroupEntity)

    @Query("DELETE FROM account_group WHERE id = :id")
    suspend fun hardDeleteGroup(id: Long)

    @Query("SELECT * FROM account WHERE type = :type AND (is_deleted = 0 OR (is_deleted = 1 AND delete_state != 2)) ORDER BY sort_order ASC, id ASC")
    suspend fun getAccountsByTypeIncludingRecycled(type: Int): List<AccountEntity>

    @Query("UPDATE account_group SET sort_order = :order WHERE id = :id")
    suspend fun updateGroupSortOrder(id: Long, order: Long)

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
    @Query("SELECT * FROM category_big ORDER BY id ASC")
    fun observeAllBig(): Flow<List<CategoryBigEntity>>

    @Query("SELECT * FROM category_small ORDER BY id ASC")
    fun observeAllSmall(): Flow<List<CategorySmallEntity>>

    @Query("SELECT * FROM category_big WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeBig(bookId: Long): Flow<List<CategoryBigEntity>>

    @Query("SELECT * FROM category_big WHERE book_id = :bookId AND detail_type = :detailType AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeBigByType(bookId: Long, detailType: Int): Flow<List<CategoryBigEntity>>

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeSmall(bookId: Long): Flow<List<CategorySmallEntity>>

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND detail_type = :detailType AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeSmallByType(bookId: Long, detailType: Int): Flow<List<CategorySmallEntity>>

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND name = :name AND is_system = 1 AND is_deleted = 0 LIMIT 1")
    suspend fun getSystemSmallByName(bookId: Long, name: String): CategorySmallEntity?

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND name = :name AND detail_type = :detailType AND is_deleted = 0 LIMIT 1")
    suspend fun getSmallByNameAndType(bookId: Long, name: String, detailType: Int): CategorySmallEntity?

    @Query("SELECT * FROM category_big WHERE id = :id LIMIT 1")
    suspend fun getBigById(id: Long): CategoryBigEntity?

    @Query("SELECT * FROM category_small WHERE id = :id LIMIT 1")
    suspend fun getSmallById(id: Long): CategorySmallEntity?

    @Query("SELECT COALESCE(MAX(id), 0) FROM category_big")
    suspend fun maxBigId(): Long

    @Query("SELECT COALESCE(MAX(id), 0) FROM category_small")
    suspend fun maxSmallId(): Long

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM category_big WHERE book_id = :bookId")
    suspend fun maxBigSortOrder(bookId: Long): Long

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM category_small WHERE book_id = :bookId")
    suspend fun maxSmallSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBig(item: CategoryBigEntity): Long

    @Update
    suspend fun updateBig(item: CategoryBigEntity)

    @Query("UPDATE category_big SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteBig(id: Long)

    @Query("UPDATE category_small SET is_deleted = 1 WHERE big_type_id = :bigId")
    suspend fun softDeleteSmallsByBig(bigId: Long)

    @Query("UPDATE category_small SET tint = :tint WHERE big_type_id = :bigId")
    suspend fun syncSmallTintByBig(bigId: Long, tint: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmall(item: CategorySmallEntity): Long

    @Update
    suspend fun updateSmall(item: CategorySmallEntity)

    @Query("UPDATE category_small SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteSmall(id: Long)

    @Query("UPDATE category_big SET sort_order = :order WHERE id = :id")
    suspend fun updateBigSortOrder(id: Long, order: Long)

    @Query("UPDATE category_small SET sort_order = :order WHERE id = :id")
    suspend fun updateSmallSortOrder(id: Long, order: Long)

    @Query("UPDATE category_small SET use_count = use_count + 1 WHERE id = :smallId")
    suspend fun incrementUseCount(smallId: Long)

    @Query("UPDATE category_small SET commonly_order = :order WHERE id = :id")
    suspend fun updateCommonlyOrder(id: Long, order: Long)

    @Query("SELECT COUNT(*) FROM category_big WHERE book_id = :bookId")
    suspend fun countBigForBook(bookId: Long): Int

    @Query("DELETE FROM category_small WHERE book_id = :bookId")
    suspend fun deleteSmallByBook(bookId: Long)

    @Query("DELETE FROM category_big WHERE book_id = :bookId")
    suspend fun deleteBigByBook(bookId: Long)

    @Query("SELECT * FROM category_big WHERE book_id = :bookId AND detail_type = :detailType AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveBigByBookAndType(bookId: Long, detailType: Int): List<CategoryBigEntity>

    @Query("SELECT * FROM category_small WHERE book_id = :bookId AND detail_type = :detailType AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveSmallByBookAndType(bookId: Long, detailType: Int): List<CategorySmallEntity>

    @Query("UPDATE category_big SET is_deleted = 1 WHERE book_id = :bookId AND detail_type = :detailType AND is_system = 0")
    suspend fun softDeleteBigByBookAndType(bookId: Long, detailType: Int)

    @Query("UPDATE category_small SET is_deleted = 1 WHERE book_id = :bookId AND detail_type = :detailType AND is_system = 0")
    suspend fun softDeleteSmallByBookAndType(bookId: Long, detailType: Int)

    @Query("SELECT * FROM category_big ORDER BY sort_order ASC, id ASC")
    suspend fun getAllBig(): List<CategoryBigEntity>

    @Query("SELECT * FROM category_small ORDER BY sort_order ASC, id ASC")
    suspend fun getAllSmall(): List<CategorySmallEntity>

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
    @Query("SELECT * FROM tag_group WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveGroups(bookId: Long): Flow<List<TagGroupEntity>>

    @Query("SELECT * FROM tag WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(bookId: Long): Flow<List<TagEntity>>

    @Query("SELECT * FROM tag ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tag WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TagEntity?

    @Query("SELECT * FROM tag_group ORDER BY sort_order ASC, id ASC")
    suspend fun getAllGroups(): List<TagGroupEntity>

    @Query("SELECT * FROM tag ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM tag WHERE book_id = :bookId")
    suspend fun maxSortOrder(bookId: Long): Long

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM tag_group WHERE book_id = :bookId")
    suspend fun maxGroupSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(item: TagGroupEntity): Long

    @Update
    suspend fun updateGroup(item: TagGroupEntity)

    @Query("UPDATE tag_group SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteGroup(id: Long)

    @Query("UPDATE tag_group SET sort_order = :order WHERE id = :id")
    suspend fun updateGroupSortOrder(id: Long, order: Long)

    @Query("SELECT * FROM tag_group WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveGroups(bookId: Long): List<TagGroupEntity>

    @Query("SELECT * FROM tag WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveByBook(bookId: Long): List<TagEntity>

    @Query("UPDATE tag SET group_id = :groupId WHERE id IN (:ids)")
    suspend fun updateTagGroup(ids: List<Long>, groupId: Long)

    @Query("UPDATE tag SET group_id = :targetGroupId WHERE group_id = :fromGroupId")
    suspend fun moveTagsFromGroup(fromGroupId: Long, targetGroupId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(item: TagEntity): Long

    @Update
    suspend fun updateTag(item: TagEntity)

    @Query("UPDATE tag SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteTag(id: Long)

    @Query("UPDATE tag SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<TagGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TagEntity>)

    @Query("DELETE FROM tag WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM tag_group WHERE book_id = :bookId")
    suspend fun deleteGroupsByBook(bookId: Long)

    @Query("DELETE FROM tag")
    suspend fun clearAll()

    @Query("DELETE FROM tag_group")
    suspend fun clearGroups()
}

@Dao
interface ShopDao {
    @Query("SELECT * FROM shop_group WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveGroups(bookId: Long): Flow<List<ShopGroupEntity>>

    @Query("SELECT * FROM shop WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(bookId: Long): Flow<List<ShopEntity>>

    @Query("SELECT * FROM shop WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ShopEntity?

    @Query("SELECT * FROM shop_group ORDER BY sort_order ASC, id ASC")
    suspend fun getAllGroups(): List<ShopGroupEntity>

    @Query("SELECT * FROM shop ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<ShopEntity>

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM shop WHERE book_id = :bookId")
    suspend fun maxSortOrder(bookId: Long): Long

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM shop_group WHERE book_id = :bookId")
    suspend fun maxGroupSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(item: ShopGroupEntity): Long

    @Update
    suspend fun updateGroup(item: ShopGroupEntity)

    @Query("UPDATE shop_group SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteGroup(id: Long)

    @Query("UPDATE shop_group SET sort_order = :order WHERE id = :id")
    suspend fun updateGroupSortOrder(id: Long, order: Long)

    @Query("SELECT * FROM shop_group WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveGroups(bookId: Long): List<ShopGroupEntity>

    @Query("SELECT * FROM shop WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveByBook(bookId: Long): List<ShopEntity>

    @Query("UPDATE shop SET group_id = :groupId WHERE id IN (:ids)")
    suspend fun updateShopGroup(ids: List<Long>, groupId: Long)

    @Query("UPDATE shop SET group_id = :targetGroupId WHERE group_id = :fromGroupId")
    suspend fun moveShopsFromGroup(fromGroupId: Long, targetGroupId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShop(item: ShopEntity): Long

    @Update
    suspend fun updateShop(item: ShopEntity)

    @Query("UPDATE shop SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteShop(id: Long)

    @Query("UPDATE shop SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<ShopGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShopEntity>)

    @Query("DELETE FROM shop WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM shop_group WHERE book_id = :bookId")
    suspend fun deleteGroupsByBook(bookId: Long)

    @Query("DELETE FROM shop")
    suspend fun clearAll()

    @Query("DELETE FROM shop_group")
    suspend fun clearGroups()
}

@Dao
interface MemberDao {
    @Query("SELECT * FROM member WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActive(bookId: Long): Flow<List<MemberEntity>>

    @Query("SELECT * FROM member WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MemberEntity?

    @Query("SELECT * FROM member WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    suspend fun getActiveByBook(bookId: Long): List<MemberEntity>

    @Query("SELECT * FROM member ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<MemberEntity>

    @Query("SELECT COUNT(*) FROM member WHERE book_id = :bookId")
    suspend fun countForBook(bookId: Long): Int

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM member WHERE book_id = :bookId")
    suspend fun maxSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(item: MemberEntity): Long

    @Update
    suspend fun updateMember(item: MemberEntity)

    @Query("UPDATE member SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteMember(id: Long)

    @Query("UPDATE member SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Query("UPDATE member SET is_default = 0 WHERE book_id = :bookId AND is_default != 0")
    suspend fun clearDefaultForBook(bookId: Long)

    @Query("UPDATE member SET is_default = 1 WHERE id = :id")
    suspend fun setDefaultById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: MemberEntity): Long

    @Query("DELETE FROM member WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: Long)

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

    @Query("SELECT * FROM detail WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DetailEntity?

    @Query("SELECT * FROM detail WHERE id IN (:ids) ORDER BY time_ms ASC, id ASC")
    suspend fun getByIds(ids: List<Long>): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE cycle_id = :cycleId AND source = 3 AND is_deleted = 0 ORDER BY time_ms DESC, id DESC")
    suspend fun getByCycleId(cycleId: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE book_id = :bookId AND is_deleted = 0")
    suspend fun getActiveByBook(bookId: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE account_id = :accountId OR account2_id = :accountId ORDER BY id ASC")
    suspend fun getAllByAccount(accountId: Long): List<DetailEntity>

    @Query("SELECT COUNT(*) FROM detail WHERE account_id = :accountId OR account2_id = :accountId")
    suspend fun countByAccount(accountId: Long): Int

    @Query("SELECT * FROM detail WHERE is_deleted = 0 ORDER BY time_ms DESC, id DESC")
    suspend fun getAllActive(): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE is_deleted = 0 AND detail_type = :detailType AND amount_cents = :amountCents AND time_ms BETWEEN :startMs AND :endMs ORDER BY time_ms DESC")
    suspend fun findPotentialDuplicates(detailType: Int, amountCents: Long, startMs: Long, endMs: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE is_deleted = 0 AND source = 1 AND detail_type = :detailType AND amount_cents = :amountCents AND time_ms BETWEEN :startMs AND :endMs ORDER BY time_ms DESC")
    suspend fun findAutoSourceDuplicates(detailType: Int, amountCents: Long, startMs: Long, endMs: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE is_deleted = 0 AND time_ms BETWEEN :startMs AND :endMs ORDER BY time_ms DESC")
    suspend fun findActiveInTimeRange(startMs: Long, endMs: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE account_id = :accountId AND detail_type = :detailType AND source = 7 AND is_deleted = 0 ORDER BY id DESC LIMIT 1")
    suspend fun getLatestBalanceDeltaDetail(accountId: Long, detailType: Int): DetailEntity?

    @Query("SELECT * FROM detail WHERE book_id = :bookId AND detail_type = :detailType AND currency_rate = :rate AND is_deleted = 0 ORDER BY time_ms DESC, id DESC LIMIT 1")
    suspend fun findLatestCompanion(bookId: Long, detailType: Int, rate: Double): DetailEntity?

    @Query("SELECT * FROM detail WHERE link_id = :linkId AND is_deleted = 0 ORDER BY id ASC")
    suspend fun getActiveByLinkId(linkId: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE link_id = :linkId ORDER BY id ASC")
    suspend fun getAllByLinkId(linkId: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE link_id = :linkId AND is_deleted = 0 ORDER BY time_ms DESC, id DESC")
    fun observeActiveByLinkId(linkId: Long): Flow<List<DetailEntity>>

    @Query("SELECT link_id FROM detail WHERE link_id > 0 AND is_deleted = 0 GROUP BY link_id HAVING COUNT(*) >= 2")
    fun observeValidLinkIds(): Flow<List<Long>>

    @Query("SELECT * FROM detail ORDER BY id ASC")
    suspend fun getAllDetails(): List<DetailEntity>

    @Query("SELECT * FROM detail_link ORDER BY id ASC")
    suspend fun getAllLinks(): List<DetailLinkEntity>

    @Query("SELECT * FROM detail_link WHERE id = :id LIMIT 1")
    suspend fun getLinkById(id: Long): DetailLinkEntity?

    @Query("SELECT * FROM detail_link WHERE id = :id LIMIT 1")
    fun observeLinkById(id: Long): Flow<DetailLinkEntity?>

    @Query("UPDATE detail_link SET name = :name WHERE id = :id")
    suspend fun updateLinkName(id: Long, name: String)

    @Query("DELETE FROM detail_link WHERE id = :id")
    suspend fun deleteLinkById(id: Long)

    @Query("UPDATE detail SET link_id = 0, last_update_time_ms = :nowMs WHERE id IN (:ids)")
    suspend fun clearLinkIdForIds(ids: List<Long>, nowMs: Long)

    @Query("UPDATE detail SET link_id = 0, last_update_time_ms = :nowMs WHERE link_id = :linkId AND is_deleted = 0")
    suspend fun clearLinkIdByLink(linkId: Long, nowMs: Long)

    @Query("SELECT * FROM location ORDER BY id ASC")
    suspend fun getAllLocations(): List<LocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetail(item: DetailEntity): Long

    @Update
    suspend fun updateDetail(item: DetailEntity)

    @Update
    suspend fun updateDetails(items: List<DetailEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetails(items: List<DetailEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: DetailLinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(items: List<DetailLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocations(items: List<LocationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(item: LocationEntity): Long

    @Query("SELECT * FROM location WHERE id = :id LIMIT 1")
    suspend fun getLocationById(id: Long): LocationEntity?

    @Query("SELECT * FROM detail WHERE detail_type = 4 AND source = 5 AND cycle_id = :parentId AND is_deleted = 0 ORDER BY time_ms ASC, id ASC")
    suspend fun getActiveRefundChildren(parentId: Long): List<DetailEntity>

    @Query("SELECT * FROM detail WHERE detail_type IN (0, 1) AND source = 5 AND cycle_id = :parentId AND currency_rate = -4.0 AND is_deleted = 0 ORDER BY time_ms ASC, id ASC")
    suspend fun getActiveRefundDiffChildren(parentId: Long): List<DetailEntity>

    @Query("DELETE FROM detail WHERE detail_type = 4 AND source = 5 AND cycle_id = :parentId AND is_deleted = 0")
    suspend fun deleteActiveRefundChildren(parentId: Long)

    @Query("DELETE FROM detail WHERE detail_type = 4 AND source = 5 AND cycle_id = :parentId")
    suspend fun deleteAllRefundChildren(parentId: Long)

    @Query("UPDATE detail SET is_deleted = 0, last_update_time_ms = :nowMs WHERE detail_type = 4 AND source = 5 AND cycle_id = :parentId AND is_deleted = 1")
    suspend fun restoreRefundChildrenForParent(parentId: Long, nowMs: Long)

    @Query("UPDATE detail SET is_deleted = 0, last_update_time_ms = :nowMs WHERE detail_type IN (0, 1) AND source = 5 AND cycle_id = :parentId AND currency_rate = -4.0 AND is_deleted = 1")
    suspend fun restoreRefundDiffChildrenForParent(parentId: Long, nowMs: Long)

    @Query("UPDATE detail SET is_deleted = 0, last_update_time_ms = :nowMs WHERE link_id = :linkId AND (currency_rate = -1.0 OR currency_rate = -2.0) AND is_deleted = 1")
    suspend fun restoreCompanionsForLink(linkId: Long, nowMs: Long)

    @Query("DELETE FROM detail WHERE link_id = :linkId AND (currency_rate = -1.0 OR currency_rate = -2.0)")
    suspend fun deleteCompanionsForLink(linkId: Long)

    @Query("UPDATE detail SET is_deleted = 1, last_update_time_ms = :nowMs WHERE book_id = :bookId AND is_deleted = 0")
    suspend fun softDeleteAllByBook(bookId: Long, nowMs: Long)

    @Query("UPDATE detail SET is_deleted = 0, last_update_time_ms = :nowMs WHERE book_id = :bookId AND is_deleted = 1")
    suspend fun restoreAllByBook(bookId: Long, nowMs: Long)

    @Query("DELETE FROM detail WHERE book_id = :bookId")
    suspend fun hardDeleteByBook(bookId: Long)

    @Query("DELETE FROM location WHERE id = :locationId AND NOT EXISTS (SELECT 1 FROM detail WHERE location_id = :locationId)")
    suspend fun deleteLocationIfUnused(locationId: Long)

    @Query("DELETE FROM detail_link WHERE id = :linkId AND NOT EXISTS (SELECT 1 FROM detail WHERE link_id = :linkId)")
    suspend fun deleteLinkIfUnused(linkId: Long)

    @Query("DELETE FROM detail_link WHERE id NOT IN (SELECT DISTINCT link_id FROM detail WHERE link_id > 0)")
    suspend fun deleteOrphanLinks()

    @Query("DELETE FROM location WHERE id NOT IN (SELECT DISTINCT location_id FROM detail WHERE location_id > 0)")
    suspend fun deleteOrphanLocations()

    @Query("UPDATE detail SET big_type_id = :targetBigId, big_type_name = :targetBigName, last_update_time_ms = :nowMs WHERE small_type_id = :smallId AND is_deleted = 0")
    suspend fun updateBigCategoryForSmall(smallId: Long, targetBigId: Long, targetBigName: String, nowMs: Long)

    @Query("UPDATE detail SET big_type_id = :toBigId, big_type_name = :toBigName, small_type_id = :toSmallId, small_type_name = :toSmallName, last_update_time_ms = :nowMs WHERE small_type_id = :fromSmallId AND is_deleted = 0")
    suspend fun migrateSmallCategory(fromSmallId: Long, toBigId: Long, toBigName: String, toSmallId: Long, toSmallName: String, nowMs: Long)

    @Query("UPDATE detail SET shop_id = :toShopId, shop_name = :toShopName, last_update_time_ms = :nowMs WHERE shop_id = :fromShopId AND is_deleted = 0")
    suspend fun migrateShop(fromShopId: Long, toShopId: Long, toShopName: String, nowMs: Long)

    @Query("UPDATE detail SET is_deleted = 1, last_update_time_ms = :nowMs WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<Long>, nowMs: Long)

    @Query("UPDATE detail SET is_deleted = 1, last_update_time_ms = :nowMs WHERE detail_type = 4 AND source = 5 AND cycle_id IN (:parentIds) AND is_deleted = 0")
    suspend fun softDeleteRefundChildrenForParents(parentIds: List<Long>, nowMs: Long)

    @Query("UPDATE detail SET cycle_id = :toParentId WHERE detail_type = 4 AND source = 5 AND cycle_id IN (:fromParents) AND is_deleted = 0")
    suspend fun reassignRefundChildren(fromParents: List<Long>, toParentId: Long)

    @Query("UPDATE detail SET cycle_id = :toParentId WHERE detail_type IN (0, 1) AND source = 5 AND cycle_id IN (:fromParents) AND currency_rate = -4.0 AND is_deleted = 0")
    suspend fun reassignRefundDiffChildren(fromParents: List<Long>, toParentId: Long)

    @Query("DELETE FROM detail WHERE detail_type IN (0, 1) AND source = 5 AND cycle_id = :parentId AND currency_rate = -4.0")
    suspend fun deleteRefundDiffChildren(parentId: Long)

    @Query("UPDATE detail SET is_deleted = 1, last_update_time_ms = :nowMs WHERE detail_type IN (0, 1) AND source = 5 AND cycle_id IN (:parentIds) AND currency_rate = -4.0 AND is_deleted = 0")
    suspend fun softDeleteRefundDiffChildrenForParents(parentIds: List<Long>, nowMs: Long)

    @Query("UPDATE detail SET book_id = :targetBookId, last_update_time_ms = :nowMs WHERE id IN (:ids)")
    suspend fun moveBookForIds(ids: List<Long>, targetBookId: Long, nowMs: Long)

    @Query(
        "SELECT * FROM detail WHERE is_deleted = 1 " +
            "AND NOT (detail_type = 4 AND source = 5) " +
            "AND NOT (source = 5 AND cycle_id > 0 AND currency_rate = -4.0) " +
            "AND currency_rate != -1.0 AND currency_rate != -2.0 " +
            "ORDER BY last_update_time_ms DESC, id DESC",
    )
    fun observeDeleted(): Flow<List<DetailEntity>>

    @Query("UPDATE detail SET is_deleted = 0, last_update_time_ms = :nowMs WHERE id = :id")
    suspend fun restoreById(id: Long, nowMs: Long)

    @Query("DELETE FROM detail WHERE id = :id")
    suspend fun hardDeleteById(id: Long)

    @Query("DELETE FROM detail WHERE id IN (:ids)")
    suspend fun hardDeleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM detail")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM detail WHERE is_deleted = 0 AND is_pre = 0 AND detail_type != 4 AND time_ms >= :startMs AND time_ms < :endMs")
    suspend fun countActiveInRange(startMs: Long, endMs: Long): Int

    @Query("SELECT * FROM detail WHERE is_deleted = 0 AND detail_type = 3 AND borrow_date_ms >= :startMs AND borrow_date_ms < :endMs ORDER BY borrow_date_ms ASC, id ASC")
    suspend fun getActiveBorrowDueInRange(startMs: Long, endMs: Long): List<DetailEntity>

    @Query("DELETE FROM detail")
    suspend fun clearDetails()

    @Query("DELETE FROM detail_link")
    suspend fun clearLinks()

    @Query("DELETE FROM location")
    suspend fun clearLocations()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budget_group WHERE book_id = :bookId AND is_deleted = 0 ORDER BY sort_order ASC, id ASC")
    fun observeGroupsByBook(bookId: Long): Flow<List<BudgetGroupEntity>>

    @Query("SELECT * FROM budget_item WHERE book_id = :bookId AND is_hide = 0 ORDER BY is_default DESC, sort_order ASC, id ASC")
    fun observeItemsByBook(bookId: Long): Flow<List<BudgetItemEntity>>

    @Query("SELECT * FROM budget_item ORDER BY is_default DESC, sort_order ASC, id ASC")
    fun observeAllItems(): Flow<List<BudgetItemEntity>>

    @Query("SELECT * FROM budget_item_filter ORDER BY id ASC")
    fun observeAllFilters(): Flow<List<BudgetItemFilterEntity>>

    @Query("SELECT * FROM budget_item WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Long): BudgetItemEntity?

    @Query("SELECT * FROM budget_item_filter WHERE budget_item_id = :itemId ORDER BY id ASC")
    suspend fun getFiltersForItem(itemId: Long): List<BudgetItemFilterEntity>

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM budget_item WHERE book_id = :bookId")
    suspend fun maxItemSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(item: BudgetGroupEntity): Long

    @Update
    suspend fun updateGroup(item: BudgetGroupEntity)

    @Query("UPDATE budget_group SET is_deleted = 1 WHERE id = :id")
    suspend fun softDeleteGroup(id: Long)

    @Query("UPDATE budget_item SET group_id = 0 WHERE group_id = :groupId")
    suspend fun clearItemGroupId(groupId: Long)

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM budget_group WHERE book_id = :bookId")
    suspend fun maxGroupSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: BudgetItemEntity): Long

    @Update
    suspend fun updateItem(item: BudgetItemEntity)

    @Query("UPDATE budget_item SET is_default = 0 WHERE book_id = :bookId AND detail_type = :detailType")
    suspend fun clearDefaultInBook(bookId: Long, detailType: Int)

    @Query("DELETE FROM budget_item_filter WHERE budget_item_id = :itemId")
    suspend fun deleteFiltersForItem(itemId: Long)

    @Query("DELETE FROM budget_item WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("SELECT * FROM budget_group ORDER BY sort_order ASC, id ASC")
    suspend fun getAllGroups(): List<BudgetGroupEntity>

    @Query("SELECT * FROM budget_item ORDER BY sort_order ASC, id ASC")
    suspend fun getAllItems(): List<BudgetItemEntity>

    @Query("SELECT * FROM budget_item_filter ORDER BY id ASC")
    suspend fun getAllFilters(): List<BudgetItemFilterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<BudgetGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<BudgetItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilters(items: List<BudgetItemFilterEntity>)

    @Query("DELETE FROM budget_item_filter WHERE budget_item_id IN (SELECT id FROM budget_item WHERE book_id = :bookId)")
    suspend fun deleteFiltersByBook(bookId: Long)

    @Query("DELETE FROM budget_item WHERE book_id = :bookId")
    suspend fun deleteItemsByBook(bookId: Long)

    @Query("DELETE FROM budget_group WHERE book_id = :bookId")
    suspend fun deleteGroupsByBook(bookId: Long)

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

    @Query("SELECT * FROM import_log ORDER BY id ASC")
    suspend fun getAllLogs(): List<ImportLogEntity>

    @Query("SELECT * FROM import_residual ORDER BY id ASC")
    fun observeResiduals(): Flow<List<ImportResidualEntity>>

    @Query("SELECT * FROM import_residual ORDER BY id ASC")
    suspend fun getAllResiduals(): List<ImportResidualEntity>

    @Query("DELETE FROM import_residual WHERE entity_name = :entityName")
    suspend fun deleteResidualsByEntity(entityName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ImportLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResiduals(items: List<ImportResidualEntity>)

    @Query("DELETE FROM import_log")
    suspend fun clearLogs()

    @Query("DELETE FROM import_residual")
    suspend fun clearResiduals()
}

@Dao
interface CyclePlanDao {
    @Query("SELECT * FROM cycle_plan WHERE is_deleted = 0 ORDER BY is_paused ASC, next_run_time_ms ASC, id DESC")
    fun observeActive(): Flow<List<CyclePlanEntity>>

    @Query("SELECT * FROM cycle_plan WHERE is_deleted = 0 ORDER BY is_paused ASC, next_run_time_ms ASC, id DESC")
    suspend fun getActive(): List<CyclePlanEntity>

    @Query("SELECT * FROM cycle_plan ORDER BY id ASC")
    suspend fun getAll(): List<CyclePlanEntity>

    @Query("SELECT * FROM cycle_plan WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CyclePlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CyclePlanEntity): Long

    @Update
    suspend fun update(item: CyclePlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CyclePlanEntity>)

    @Query("UPDATE cycle_plan SET is_deleted = 1, updated_at_ms = :nowMs WHERE id = :id")
    suspend fun softDelete(id: Long, nowMs: Long)

    @Query("UPDATE cycle_plan SET is_paused = :paused, updated_at_ms = :nowMs WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Int, nowMs: Long)

    @Query("DELETE FROM cycle_plan WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM cycle_plan")
    suspend fun clearAll()
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM template WHERE book_id = :bookId ORDER BY sort_order ASC, id ASC")
    fun observeByBook(bookId: Long): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM template ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<TemplateEntity>

    @Query("SELECT * FROM template WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TemplateEntity?

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM template WHERE book_id = :bookId")
    suspend fun maxSortOrder(bookId: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TemplateEntity): Long

    @Update
    suspend fun update(item: TemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TemplateEntity>)

    @Query("UPDATE template SET sort_order = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Long)

    @Query("DELETE FROM template WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM template WHERE book_id = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM template")
    suspend fun clearAll()
}
