package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.AccountEntity

data class CreditShareSummary(
    val isShared: Boolean,
    val isSharedByOthers: Boolean,
    val rootAccountId: Long,
    val rootAccountName: String?,
    val partnerNames: List<String>,
    val effectiveLimitCents: Long,
    val availableLimitCents: Long,
)

/**
 * Pure domain rules matching Xiaoxing 4.0.8 for:
 * - Credit card shared credit limit (`AccountEntity.shareId`)
 * - Account applicable books (`AccountEntity.books`, IdListConvert `[1]#[2]` format)
 */
object AccountLinkRules {
    /**
     * Whether any other active credit account shares this account's credit limit.
     * Mirrors Xiaoxing `AccountEditViewModel.isLimitShared()`.
     */
    fun isSharedByOthers(accountId: Long, allAccounts: List<AccountEntity>): Boolean {
        if (accountId <= 0L) return false
        return allAccounts.any { it.isDeleted == 0 && it.type == 2 && it.id != accountId && it.shareId == accountId }
    }

    /**
     * Candidate root credit accounts that can be selected as a share target.
     * Mirrors Xiaoxing `AccountEditViewModel.getShareAccountList()`:
     * active credit accounts, excluding self, and excluding accounts that themselves share another card.
     */
    fun creditShareCandidates(
        currentAccountId: Long?,
        allAccounts: List<AccountEntity>,
    ): List<AccountEntity> = allAccounts
        .filter { acc ->
            acc.isDeleted == 0 &&
                acc.type == 2 &&
                acc.id != currentAccountId &&
                acc.shareId == 0L
        }
        .sortedBy { it.sortOrder }

    /**
     * Computes effective & available credit limit for a credit account (`type == 2`).
     * Mirrors Xiaoxing `AccountEntity.i()`:
     * - Shared group consists of the root credit card and all active credit cards whose `shareId == root.id`.
     * - `effectiveLimitCents` is the max `creditLimitCents` across the group.
     * - `availableLimitCents = effectiveLimitCents + sum(balanceCents across group)`.
     */
    fun computeCreditShare(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        balances: Map<Long, Long>,
    ): CreditShareSummary? {
        if (account.type != 2) return null
        val activeCredits = allAccounts.filter { it.isDeleted == 0 && it.type == 2 }
        val rootAccount = if (account.shareId > 0L) {
            activeCredits.firstOrNull { it.id == account.shareId }
        } else {
            null
        }
        val group = if (rootAccount != null) {
            activeCredits.filter { it.id == rootAccount.id || it.shareId == rootAccount.id }
        } else {
            activeCredits.filter { it.id == account.id || it.shareId == account.id }
        }.let { list ->
            if (list.any { it.id == account.id }) list else list + account
        }

        val isShared = group.size > 1
        val isSharedByOthers = rootAccount == null && group.any { it.id != account.id }
        val effectiveLimit = group.maxOfOrNull { it.creditLimitCents }
            ?.coerceAtLeast(account.creditLimitCents)
            ?: account.creditLimitCents
        val totalBalance = group.sumOf { balances[it.id] ?: 0L }
        val available = effectiveLimit + totalBalance
        val partners = group.filter { it.id != account.id }.map { it.name }

        return CreditShareSummary(
            isShared = isShared,
            isSharedByOthers = isSharedByOthers,
            rootAccountId = rootAccount?.id ?: account.id,
            rootAccountName = rootAccount?.name,
            partnerNames = partners,
            effectiveLimitCents = effectiveLimit,
            availableLimitCents = available,
        )
    }

    /**
     * Parses `AccountEntity.books` stored in Xiaoxing's `IdListConvert` format (`"[1]#[2]"`)
     * as well as tolerant comma/bracket variants. Returns empty set when unrestricted (all books).
     */
    fun parseApplicableBookIds(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split('#', ',')
            .mapNotNull { token ->
                token.trim().removePrefix("[").removeSuffix("]").trim().toLongOrNull()
            }
            .filter { it > 0L }
            .toCollection(LinkedHashSet())
    }

    /**
     * Serializes applicable book IDs back to Xiaoxing's exact `IdListConvert` format (`"[1]#[2]"`).
     * Returns `null` when empty (meaning applicable to all books).
     */
    fun formatApplicableBookIds(bookIds: Collection<Long>): String? {
        val normalized = bookIds.filter { it > 0L }.distinct().sorted()
        if (normalized.isEmpty()) return null
        return normalized.joinToString("#") { "[$it]" }
    }

    /**
     * Returns whether [account] is applicable to [bookId].
     * Unrestricted accounts (`books == null` / empty) apply to all books.
     */
    fun isApplicableToBook(account: AccountEntity, bookId: Long?): Boolean {
        if (bookId == null || bookId <= 0L) return true
        val allowed = parseApplicableBookIds(account.books)
        return allowed.isEmpty() || bookId in allowed
    }

    /**
     * Filters [accounts] for [bookId], always preserving [includeAccountId] (e.g. when editing
     * an existing transaction whose account was later restricted).
     */
    fun filterForBook(
        accounts: List<AccountEntity>,
        bookId: Long?,
        includeAccountId: Long? = null,
    ): List<AccountEntity> = accounts.filter { acc ->
        (includeAccountId != null && acc.id == includeAccountId) || isApplicableToBook(acc, bookId)
    }
}
