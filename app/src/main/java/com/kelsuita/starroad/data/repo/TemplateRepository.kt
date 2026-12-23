package com.kelsuita.starroad.data.repo

import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.domain.DetailForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Transactional repository for accounting templates, drag-reordering, and one-tap auto-save (`source = 6`).
 */
class TemplateRepository(private val database: StarroadDatabase) {
    suspend fun saveTemplate(
        template: TemplateEntity,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        require(template.name.isNotBlank()) { "Template name required" }
        database.withTransaction {
            val order = if (template.sortOrder > 0L) {
                template.sortOrder
            } else {
                database.templateDao().maxSortOrder(template.bookId) + 1L
            }
            val normalized = template.copy(
                sortOrder = order,
                createdAtMs = if (template.createdAtMs > 0L) template.createdAtMs else nowMs,
            )
            if (template.id == 0L) {
                database.templateDao().insert(normalized)
            } else {
                database.templateDao().update(normalized)
                template.id
            }
        }
    }

    suspend fun deleteTemplate(id: Long) = withContext(Dispatchers.IO) {
        database.templateDao().deleteById(id)
    }

    suspend fun reorderTemplates(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                database.templateDao().updateSortOrder(id, idx.toLong() + 1L)
            }
        }
    }

    suspend fun saveAutoTemplateDetail(
        template: TemplateEntity,
        detailRepository: DetailRepository,
        activeAccountIds: Set<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): SaveDetailResult {
        val form = DetailForm(
            bookId = template.bookId,
            detailType = template.detailType,
            source = 6,
            amountCents = template.amountCents,
            currencyId = template.currencyId,
            timeMs = nowMs,
            bigTypeId = template.bigTypeId,
            smallTypeId = template.smallTypeId,
            accountId = template.accountId,
            account2Id = template.account2Id,
            tagId = template.tagId,
            shopId = template.shopId,
            memberId = template.memberId,
            remark = template.remark.orEmpty(),
            preferentialCents = template.preferentialCents,
            isPre = template.isPre != 0,
            bx = if (template.detailType == 0 && template.isPre == 0) template.bx else 0,
            isReimbursement = template.isReimbursement != 0,
            isNotInclude = template.isNotInclude != 0,
            activeAccountIds = activeAccountIds,
        )
        return detailRepository.saveDetail(form, nowMs)
    }
}
