package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity

/**
 * Pure account balance and net-asset calculators.
 * Formula strictly matches `replica/validate_import.py`:
 * - Only non-deleted, non-pre details participate (`isDeleted == 0 && isPre == 0`).
 * - Account 1: `detailType in (1, 4)` adds `accountAmountCents`; `(0, 2, 3)` subtracts it.
 * - Account 2: `detailType in (2, 3)` adds `accountAmount2Cents`.
 * - Credit accounts (type == 2) additionally deduct remaining unposted installment commitments.
 * - Net assets: active accounts with `isRecordNetAssets == 1`; non-negative balances count
 *   toward assets, negative balances on credit (2) / borrow (7) accounts count toward liabilities.
 */
object BalanceCalculator {
    fun computeBalances(
        accounts: List<AccountEntity>,
        details: List<DetailEntity>,
        cyclePlans: List<CyclePlanEntity> = emptyList(),
        currencies: Map<Int, CurrencyEntity> = emptyMap(),
    ): Map<Long, Long> {
        val balances = HashMap<Long, Long>(accounts.size * 2)
        val accountMap = HashMap<Long, AccountEntity>(accounts.size * 2)
        for (a in accounts) {
            balances[a.id] = 0L
            accountMap[a.id] = a
        }

        for (d in details) {
            if (d.isDeleted != 0 || d.isPre != 0) continue
            val a1 = d.accountId
            if (a1 in balances) {
                val delta = d.accountAmountCents
                when (d.detailType) {
                    1, 4 -> balances[a1] = balances.getValue(a1) + delta
                    0, 2, 3 -> balances[a1] = balances.getValue(a1) - delta
                }
            }
            val a2 = d.account2Id
            if (d.detailType in 2..3 && a2 in balances) {
                balances[a2] = balances.getValue(a2) + d.accountAmount2Cents
            }
        }

        for (plan in cyclePlans) {
            val acc = accountMap[plan.accountId] ?: continue
            if (acc.type != 2) continue
            val rem = CycleEngine.remainingCreditCommitmentCents(plan)
            if (rem <= 0L) continue
            val adjusted = if (plan.currencyId == acc.currencyId || currencies.isEmpty()) {
                rem
            } else {
                val planRate = currencies[plan.currencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
                val accRate = currencies[acc.currencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
                Money.convert(rem, planRate, accRate)
            }
            balances[acc.id] = balances.getValue(acc.id) - adjusted
        }
        return balances
    }

    /** Sum of active (non-deleted) account balances grouped by `currencyId`. */
    fun sumByCurrency(
        accounts: List<AccountEntity>,
        balances: Map<Long, Long>,
    ): Map<Int, Long> {
        val byCurrency = LinkedHashMap<Int, Long>()
        for (a in accounts) {
            if (a.isDeleted != 0) continue
            val bal = balances[a.id] ?: 0L
            byCurrency[a.currencyId] = (byCurrency[a.currencyId] ?: 0L) + bal
        }
        return byCurrency
    }
}

data class NetAssetsSummary(
    val totalAssetsCents: Long,
    val totalLiabilitiesCents: Long,
    val netAssetsCents: Long,
)

object NetAssetsCalculator {
    /**
     * Computes assets, liabilities, and net assets in base currency cents (using [currencies]
     * only when converting a foreign-currency account; CNY defaults to rate 1.0).
     */
    fun compute(
        accounts: List<AccountEntity>,
        balances: Map<Long, Long>,
        currencies: Map<Int, CurrencyEntity> = emptyMap(),
        baseCurrencyId: Int = 0,
        pendingReimburseAssetsCents: Long = 0L,
    ): NetAssetsSummary {
        var assets = pendingReimburseAssetsCents.coerceAtLeast(0L)
        var liabilities = 0L
        val baseRate = currencies[baseCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0

        for (a in accounts) {
            if (a.isDeleted != 0 || a.isRecordNetAssets == 0) continue
            val raw = balances[a.id] ?: 0L
            val b = if (a.currencyId == baseCurrencyId || currencies.isEmpty()) {
                raw
            } else {
                val accRate = currencies[a.currencyId]?.rate ?: 1.0
                Money.convert(raw, accRate, baseRate)
            }
            if (b >= 0L) {
                assets += b
            } else if (a.type == 2 || a.type == 7) {
                liabilities += -b
            }
        }
        return NetAssetsSummary(
            totalAssetsCents = assets,
            totalLiabilitiesCents = liabilities,
            netAssetsCents = assets - liabilities,
        )
    }
}
