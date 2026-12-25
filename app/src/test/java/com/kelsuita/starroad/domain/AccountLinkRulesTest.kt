package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.repo.CategoryDefaultsRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLinkRulesTest {
    private fun credit(
        id: Long,
        name: String,
        limitCents: Long = 100_000L,
        shareId: Long = 0L,
        currencyId: Int = 0,
        isDeleted: Int = 0,
        books: String? = null,
    ) = AccountEntity(
        id = id,
        name = name,
        type = 2,
        currencyId = currencyId,
        creditLimitCents = limitCents,
        shareId = shareId,
        isDeleted = isDeleted,
        books = books,
    )

    @Test
    fun creditShareComputesSharedAvailableLimitAcrossGroup() {
        val cardA = credit(id = 1L, name = "招行主卡", limitCents = 500_000L, shareId = 0L)
        val cardB = credit(id = 2L, name = "招行副卡", limitCents = 300_000L, shareId = 1L)
        val cardC = credit(id = 3L, name = "交行卡", limitCents = 200_000L, shareId = 0L)
        val all = listOf(cardA, cardB, cardC)
        val balances = mapOf(
            1L to -120_000L,
            2L to -80_000L,
            3L to -50_000L,
        )

        val shareA = AccountLinkRules.computeCreditShare(cardA, all, balances)
        val shareB = AccountLinkRules.computeCreditShare(cardB, all, balances)
        val shareC = AccountLinkRules.computeCreditShare(cardC, all, balances)

        assertNotNull(shareA)
        assertTrue(shareA!!.isShared)
        assertTrue(shareA.isSharedByOthers)
        assertEquals(500_000L, shareA.effectiveLimitCents)
        assertEquals(300_000L, shareA.availableLimitCents)
        assertEquals(listOf("招行副卡"), shareA.partnerNames)

        assertNotNull(shareB)
        assertTrue(shareB!!.isShared)
        assertFalse(shareB.isSharedByOthers)
        assertEquals(1L, shareB.rootAccountId)
        assertEquals("招行主卡", shareB.rootAccountName)
        assertEquals(500_000L, shareB.effectiveLimitCents)
        assertEquals(300_000L, shareB.availableLimitCents)
        assertEquals(listOf("招行主卡"), shareB.partnerNames)

        assertNotNull(shareC)
        assertFalse(shareC!!.isShared)
        assertEquals(200_000L, shareC.effectiveLimitCents)
        assertEquals(150_000L, shareC.availableLimitCents)

        assertTrue(AccountLinkRules.isSharedByOthers(1L, all))
        assertFalse(AccountLinkRules.isSharedByOthers(2L, all))
        assertEquals(listOf(3L), AccountLinkRules.creditShareCandidates(1L, all).map { it.id })
        assertEquals(listOf(1L, 3L), AccountLinkRules.creditShareCandidates(2L, all).map { it.id })
    }

    @Test
    fun applicableBooksParsesAndFormatsXiaoxingIdListFormat() {
        assertEquals(emptySet<Long>(), AccountLinkRules.parseApplicableBookIds(null))
        assertEquals(emptySet<Long>(), AccountLinkRules.parseApplicableBookIds(""))
        assertEquals(setOf(1L, 3L, 5L), AccountLinkRules.parseApplicableBookIds("[1]#[3]#[5]"))
        assertEquals(setOf(2L, 4L), AccountLinkRules.parseApplicableBookIds("2, 4"))

        assertNull(AccountLinkRules.formatApplicableBookIds(emptyList()))
        assertEquals("[1]#[3]", AccountLinkRules.formatApplicableBookIds(listOf(3L, 1L, 1L)))

        val restricted = credit(id = 10L, name = "工作卡", books = "[2]#[5]")
        val unrestricted = credit(id = 11L, name = "通用卡", books = null)
        assertTrue(AccountLinkRules.isApplicableToBook(unrestricted, 1L))
        assertFalse(AccountLinkRules.isApplicableToBook(restricted, 1L))
        assertTrue(AccountLinkRules.isApplicableToBook(restricted, 2L))

        val filtered = AccountLinkRules.filterForBook(
            accounts = listOf(restricted, unrestricted),
            bookId = 1L,
            includeAccountId = 10L,
        )
        assertEquals(listOf(10L, 11L), filtered.map { it.id })
    }

    @Test
    fun categoryDefaultsPreservesShopAndMembersWhenUpdatingAccount() {
        val initial = """{"101":{"accountId":5,"shopId":9,"memberIds":[1,2]},"202":{"accountId":7}}"""
        val updated = CategoryDefaultsRules.updateAccountIdJson(initial, 101L, 12L)
        assertEquals(mapOf(101L to 12L, 202L to 7L), CategoryDefaultsRules.parseAccountIds(updated))
        assertTrue(updated.contains("\"shopId\":9"))
        assertTrue(updated.contains("\"memberIds\":[1,2]"))

        val cleared = CategoryDefaultsRules.updateAccountIdJson(updated, 202L, 0L)
        assertEquals(mapOf(101L to 12L), CategoryDefaultsRules.parseAccountIds(cleared))
        assertFalse(cleared.contains("\"202\""))
    }
}
