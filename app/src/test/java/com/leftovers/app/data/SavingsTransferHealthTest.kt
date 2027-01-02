package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** #112: money moved to savings or investments is put by, so it mustn't lower the health score. */
class SavingsTransferHealthTest {
    private val fmt: (Long) -> String = { "₹${it / 100}" }

    private fun acct(id: Long, balance: Long, kind: String = AccountKind.CASH, outOfTotal: Boolean = false) =
        AccountWithBalance(id, "A$id", "wallet", 0, 0, 0, null, balance, outOfTotal = outOfTotal, kind = kind)

    private fun move(from: Long, to: Long, amount: Long) = Transfer(fromAccountId = from, toAccountId = to, amountMinor = amount, epochDay = 0)

    private val bank = acct(1, 60_000_00)
    private val invest = acct(2, 300_000_00, AccountKind.INVEST, outOfTotal = true)

    private fun score(balance: Long, putBy: Long = 0) =
        FinancialHealth.of(100_000_00, 70_000_00, 1.0, 80_000_00, 0, balance, listOf(100_000_00, 100_000_00, 100_000_00), fmt, putBy = putBy)!!

    @Test fun investmentsLeftOutOfTheTotalCountInTheCushion() {
        assertEquals(360_000_00, FinancialHealth.cushion(listOf(bank, invest)))
        // Before: only the bank, under a month of spending. After: over five months.
        val before = score(60_000_00)
        val after = score(FinancialHealth.cushion(listOf(bank, invest)))
        assertEquals("Your balance would cover 4 weeks of spending", before.parts[3].detail)
        assertEquals("Your balance would cover 5 months of spending", after.parts[3].detail)
        assertEquals(83, before.score)
        assertEquals(97, after.score)
    }

    @Test fun movingMoneyToInvestmentsNoLongerLowersTheScore() {
        // ₹20,000 moved from the bank: the bank drops by it and investments rise by it, so the cushion is the same.
        val beforeMove = FinancialHealth.cushion(listOf(bank, invest))
        val afterMove = FinancialHealth.cushion(listOf(acct(1, 40_000_00), acct(2, 320_000_00, AccountKind.INVEST, outOfTotal = true)))
        assertEquals(beforeMove, afterMove)
    }

    @Test fun thingsYouOwnStayOutOfTheCushion() {
        val car = acct(3, 500_000_00, AccountKind.THING, outOfTotal = true)
        val hidden = acct(4, 10_000_00, outOfTotal = true)
        assertEquals(60_000_00, FinancialHealth.cushion(listOf(bank, car, hidden)))
    }

    @Test fun anInvestmentAccountInTheTotalIsntCountedTwice() {
        assertEquals(360_000_00, FinancialHealth.cushion(listOf(bank, acct(2, 300_000_00, AccountKind.INVEST))))
    }

    @Test fun putByIsWhatWentInLessWhatCameOut() {
        val accounts = listOf(bank, invest, acct(5, 0, AccountKind.INVEST, outOfTotal = true))
        assertEquals(5_000_00, FinancialHealth.putBy(listOf(move(1, 2, 5_000_00)), accounts))
        assertEquals(3_000_00, FinancialHealth.putBy(listOf(move(1, 2, 5_000_00), move(2, 1, 2_000_00)), accounts))
        // Between two investment accounts: nothing new put by.
        assertEquals(0, FinancialHealth.putBy(listOf(move(2, 5, 5_000_00)), accounts))
        // More taken out than put in: nothing, not less than nothing.
        assertEquals(0, FinancialHealth.putBy(listOf(move(2, 1, 5_000_00)), accounts))
        assertEquals(0, FinancialHealth.putBy(emptyList(), accounts))
    }

    @Test fun savingSaysWhatWasMovedWithoutCountingItTwice() {
        val plain = score(360_000_00)
        val moved = score(360_000_00, putBy = 5_000_00)
        assertEquals("You kept 30% of what came in, and moved ₹5000 to investments", moved.parts[0].detail)
        assertEquals(plain.parts[0].score, moved.parts[0].score)
        assertEquals(plain.score, moved.score)
        assertTrue(!plain.parts[0].detail.contains("investments"))
    }
}
