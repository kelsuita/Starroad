package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.DetailEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceAndNetAssetsTest {
    @Test
    fun computesBalancesAcrossAllDetailTypes() {
        val accounts = listOf(
            AccountEntity(id = 1, name = "Cash", type = 0, currencyId = 0, isRecordNetAssets = 1),
            AccountEntity(id = 2, name = "Credit", type = 2, currencyId = 0, isRecordNetAssets = 1),
            AccountEntity(id = 3, name = "Other", type = 1, currencyId = 1, isRecordNetAssets = 0),
        )
        val details = listOf(
            DetailEntity(id = 1, bookId = 1, timeMs = 1, detailType = 4, amountCents = 10000, accountId = 1, accountAmountCents = 10000),
            DetailEntity(id = 2, bookId = 1, timeMs = 2, detailType = 0, amountCents = 2500, accountId = 1, accountAmountCents = 2500),
            DetailEntity(id = 3, bookId = 1, timeMs = 3, detailType = 1, amountCents = 5000, accountId = 1, accountAmountCents = 5000),
            DetailEntity(id = 4, bookId = 1, timeMs = 4, detailType = 2, amountCents = 1000, accountId = 1, account2Id = 2, accountAmountCents = 1000, accountAmount2Cents = 1000),
            DetailEntity(id = 5, bookId = 1, timeMs = 5, detailType = 0, amountCents = 3000, accountId = 2, accountAmountCents = 3000),
            DetailEntity(id = 6, bookId = 1, timeMs = 6, detailType = 4, amountCents = 190, accountId = 3, accountAmountCents = 190),
            // Deleted and pre records must be excluded
            DetailEntity(id = 7, bookId = 1, timeMs = 7, detailType = 0, amountCents = 99999, accountId = 1, accountAmountCents = 99999, isDeleted = 1),
            DetailEntity(id = 8, bookId = 1, timeMs = 8, detailType = 0, amountCents = 88888, accountId = 1, accountAmountCents = 88888, isPre = 1),
        )

        val balances = BalanceCalculator.computeBalances(accounts, details)
        assertEquals(11500L, balances[1])
        assertEquals(-2000L, balances[2])
        assertEquals(190L, balances[3])

        val byCur = BalanceCalculator.sumByCurrency(accounts, balances)
        assertEquals(9500L, byCur[0])
        assertEquals(190L, byCur[1])

        val net = NetAssetsCalculator.compute(accounts, balances)
        assertEquals(11500L, net.totalAssetsCents)
        assertEquals(2000L, net.totalLiabilitiesCents)
        assertEquals(9500L, net.netAssetsCents)
    }

    @Test
    fun homeSummarySubtractsRefundAndExcludesSpecialFlags() {
        val details = listOf(
            DetailEntity(id = 1, bookId = 1, timeMs = 100, detailType = 0, amountCents = 5000, refundAmountCents = 1200),
            DetailEntity(id = 2, bookId = 1, timeMs = 100, detailType = 1, amountCents = 8000),
            DetailEntity(id = 3, bookId = 1, timeMs = 100, detailType = 0, amountCents = 9999, isNotInclude = 1),
            DetailEntity(id = 4, bookId = 1, timeMs = 100, detailType = 0, amountCents = 7777, bx = 1),
            DetailEntity(id = 5, bookId = 1, timeMs = 100, detailType = 4, amountCents = 6666),
        )
        val totals = HomeSummaryCalculator.sumRange(details, PeriodRange(0, 1000))
        assertEquals(3800L, totals.expenseCents)
        assertEquals(8000L, totals.incomeCents)
        assertEquals(4200L, totals.balanceCents)
    }
}
