package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.BudgetGroupEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.BudgetEngine
import com.kelsuita.starroad.domain.BudgetFilterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Transactional repository for budget CRUD, filter rows, transfers, and foreground carry-over settlement.
 */
class BudgetRepository(private val database: StarroadDatabase) {
    suspend fun saveBudget(
        item: BudgetItemEntity,
        filters: BudgetFilterSpec,
        monthStart: Int = 1,
        weekStart: Int = 1,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        require(item.name.isNotBlank() && item.amountCents > 0L) { "Invalid budget parameters" }
        database.withTransaction {
            if (item.isDefault != 0) {
                database.budgetDao().clearDefaultInBook(item.bookId, item.detailType)
            }
            val nextCarry = if (item.isRepeat != 0 && item.isCarryOver != 0) {
                if (item.nextCarryOverTimeMs > nowMs) item.nextCarryOverTimeMs
                else BudgetEngine.currentRange(item, nowMs, monthStart, weekStart).endMs
            } else {
                0L
            }
            val sortOrder = if (item.sortOrder > 0L) {
                item.sortOrder
            } else {
                database.budgetDao().maxItemSortOrder(item.bookId) + 1L
            }
            val normalized = item.copy(
                nextCarryOverTimeMs = nextCarry,
                sortOrder = sortOrder,
            )
            val savedId = if (item.id == 0L) {
                database.budgetDao().insertItem(normalized)
            } else {
                database.budgetDao().updateItem(normalized)
                item.id
            }
            database.budgetDao().deleteFiltersForItem(savedId)
            val filterRows = filters.toEntities(savedId)
            if (filterRows.isNotEmpty()) {
                database.budgetDao().insertFilters(filterRows)
            }
            savedId
        }
    }

    suspend fun deleteBudget(id: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.budgetDao().deleteFiltersForItem(id)
            database.budgetDao().deleteItemById(id)
        }
    }

    suspend fun saveGroup(
        bookId: Long,
        name: String,
        existing: BudgetGroupEntity? = null,
    ): Long = withContext(Dispatchers.IO) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Invalid group name" }
        database.withTransaction {
            if (existing == null) {
                val order = database.budgetDao().maxGroupSortOrder(bookId) + 1L
                database.budgetDao().insertGroup(
                    BudgetGroupEntity(
                        bookId = bookId,
                        name = clean,
                        sortOrder = order,
                    ),
                )
            } else {
                database.budgetDao().updateGroup(existing.copy(name = clean))
                existing.id
            }
        }
    }

    suspend fun deleteGroup(groupId: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.budgetDao().clearItemGroupId(groupId)
            database.budgetDao().softDeleteGroup(groupId)
        }
    }

    suspend fun transferBudget(
        fromId: Long,
        toId: Long,
        amountCents: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val from = database.budgetDao().getItemById(fromId) ?: return@withTransaction false
            val to = database.budgetDao().getItemById(toId) ?: return@withTransaction false
            val (nextFrom, nextTo) = BudgetEngine.planTransfer(
                from = from,
                to = to,
                amountCents = amountCents,
                nowMs = nowMs,
                monthStart = monthStart,
                weekStart = weekStart,
            ) ?: return@withTransaction false
            database.budgetDao().updateItem(nextFrom)
            database.budgetDao().updateItem(nextTo)
            true
        }
    }

    suspend fun runDueCarryOvers(
        monthStart: Int = 1,
        weekStart: Int = 1,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = withContext(Dispatchers.IO) {
        database.withTransaction {
            val items = database.budgetDao().getAllItems()
            val allFilters = database.budgetDao().getAllFilters().groupBy { it.budgetItemId }
            val allDetails = database.detailDao().getAllActive()
            val bookMonthStarts = database.bookDao().getActive().associate { it.id to it.monthStart }
            var settled = 0
            for (item in items) {
                if (item.isRepeat == 0 || item.isCarryOver == 0) continue
                if (item.nextCarryOverTimeMs !in 1..nowMs) continue
                val spec = BudgetFilterSpec.fromEntities(allFilters[item.id].orEmpty())
                val updated = BudgetEngine.settleCarryOver(
                    item = item,
                    filters = spec,
                    details = allDetails,
                    nowMs = nowMs,
                    monthStart = bookMonthStarts[item.bookId]?.takeIf { it in 1..28 } ?: monthStart,
                    weekStart = weekStart,
                )
                if (updated != item) {
                    database.budgetDao().updateItem(updated)
                    settled++
                }
            }
            settled
        }
    }
}
