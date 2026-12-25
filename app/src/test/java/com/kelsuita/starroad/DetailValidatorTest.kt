package com.kelsuita.starroad.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailValidatorTest {
    private fun validExpense() = DetailForm(
        bookId = 1L,
        detailType = 0,
        amountCents = 1234L,
        timeMs = 1_700_000_000_000L,
        bigTypeId = 2L,
        smallTypeId = 10L,
        smallTypeDetailType = 0,
        accountId = 1L,
        activeAccountIds = setOf(1L, 2L),
    )

    @Test
    fun acceptsValidExpenseTransferAndRefund() {
        assertNull(DetailValidator.validate(validExpense()))

        val transfer = validExpense().copy(
            detailType = 2,
            bigTypeId = 0L,
            smallTypeId = 0L,
            accountId = 1L,
            account2Id = 2L,
        )
        assertNull(DetailValidator.validate(transfer))

        val refunded = validExpense().copy(
            refunds = listOf(RefundDraft(amountCents = 234L, accountId = 1L, timeMs = 1_700_000_000_000L)),
        )
        assertNull(DetailValidator.validate(refunded))
    }

    @Test
    fun validatesAllNineSequentialRules() {
        // Rule 1
        assertEquals(
            DetailValidationError.INVALID_AMOUNT,
            DetailValidator.validate(validExpense().copy(amountCents = 0L)),
        )
        // Rule 2
        assertEquals(
            DetailValidationError.AMOUNT_TOO_LARGE,
            DetailValidator.validate(validExpense().copy(amountCents = DetailValidator.MAX_AMOUNT_CENTS + 1)),
        )
        // Rule 3
        assertEquals(
            DetailValidationError.MISSING_BOOK,
            DetailValidator.validate(validExpense().copy(bookId = 0L)),
        )
        assertEquals(
            DetailValidationError.MISSING_CATEGORY,
            DetailValidator.validate(validExpense().copy(smallTypeId = 0L)),
        )
        assertEquals(
            DetailValidationError.CATEGORY_TYPE_MISMATCH,
            DetailValidator.validate(validExpense().copy(smallTypeDetailType = 1)),
        )
        // Rule 4
        assertEquals(
            DetailValidationError.MULTI_ACCOUNT_TOO_FEW,
            DetailValidator.validate(validExpense().copy(multiAccounts = listOf(AccountAllocation(1L, 1234L)))),
        )
        assertEquals(
            DetailValidationError.MULTI_ACCOUNT_SUM_MISMATCH,
            DetailValidator.validate(
                validExpense().copy(
                    multiAccounts = listOf(AccountAllocation(1L, 500L), AccountAllocation(2L, 500L)),
                ),
            ),
        )
        // Rule 5
        assertEquals(
            DetailValidationError.MISSING_ACCOUNT,
            DetailValidator.validate(validExpense().copy(accountId = 0L)),
        )
        assertEquals(
            DetailValidationError.ACCOUNT_INACTIVE,
            DetailValidator.validate(validExpense().copy(accountId = 99L)),
        )
        // Rule 6
        assertEquals(
            DetailValidationError.PRE_WITH_REFUND,
            DetailValidator.validate(
                validExpense().copy(
                    isPre = true,
                    refunds = listOf(RefundDraft(100L, 1L, 1_700_000_000_000L)),
                ),
            ),
        )
        // Rule 7
        assertEquals(
            DetailValidationError.MEMBER_SPLIT_MISMATCH,
            DetailValidator.validate(validExpense().copy(memberSplitSumCents = 1000L)),
        )
        // Rule 8
        assertEquals(
            DetailValidationError.SAME_TRANSFER_ACCOUNT,
            DetailValidator.validate(validExpense().copy(detailType = 2, accountId = 1L, account2Id = 1L)),
        )
        // Borrow date is optional (matching Xiaoxing, where users can leave or clear it)
        assertEquals(
            null,
            DetailValidator.validate(validExpense().copy(detailType = 3, accountId = 1L, account2Id = 2L, borrowDateMs = 0L)),
        )
        // Rule 9 (reject over-refund explicitly)
        assertEquals(
            DetailValidationError.REFUND_EXCEEDS_AMOUNT,
            DetailValidator.validate(
                validExpense().copy(
                    refunds = listOf(RefundDraft(2000L, 1L, 1_700_000_000_000L)),
                ),
            ),
        )
        assertEquals(
            DetailValidationError.INVALID_REFUND_AMOUNT,
            DetailValidator.validate(
                validExpense().copy(
                    refunds = listOf(RefundDraft(0L, 1L, 1_700_000_000_000L)),
                ),
            ),
        )
    }
}
