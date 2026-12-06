package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Several accounts or categories picked at once in Activity and Insights. Made-up data only. */
class FiltersTest {
    private val today = LocalDate.of(2026, 12, 6)
    private var nextId = 1L
    private fun entry(amount: Long, account: Long?, category: Long, type: TxType = TxType.EXPENSE, day: LocalDate = today) = TransactionItem(
        id = nextId++, amountMinor = amount, type = type, categoryId = category, epochDay = day.toEpochDay(), note = "", createdAt = 0,
        categoryName = "", categoryEmoji = "", categoryColor = 0, accountId = account, receiptPath = null,
    )

    @Test fun nothingPickedKeepsEverything() {
        assertTrue(emptySet<Long>().allows(5))
        assertTrue(emptySet<Long>().allows(null))
        assertTrue(setOf(1L, 2L).allows(2))
        assertFalse(setOf(1L, 2L).allows(3))
        // An entry with no account isn't in any account picked.
        assertFalse(setOf(1L).allows(null))
    }

    @Test fun tappingPicksAndLetsGo() {
        assertEquals(setOf(1L), emptySet<Long>().toggled(1))
        assertEquals(setOf(1L, 2L), setOf(1L).toggled(2))
        assertEquals(setOf(2L), setOf(1L, 2L).toggled(1))
        assertEquals(emptySet<Long>(), setOf(1L).toggled(1))
    }

    @Test fun twoCategoriesAddUpBothAndNothingElse() {
        val items = listOf(entry(1_250, 1, 1), entry(750, 2, 2), entry(4_000, 1, 3), entry(300_000, 1, 13, TxType.INCOME))
        val picked = setOf(1L, 2L)
        val kept = items.filter { emptySet<Long>().allows(it.accountId) && picked.allows(it.categoryId) }
        assertEquals(2_000L, kept.totalOf(TxType.EXPENSE))
        // With one account too: only what's in both.
        val oneAccount = items.filter { setOf(1L).allows(it.accountId) && picked.allows(it.categoryId) }
        assertEquals(1_250L, oneAccount.totalOf(TxType.EXPENSE))
    }

    @Test fun aTransferBetweenTwoPickedAccountsIsNeitherInNorOut() {
        assertEquals(0, transferDirection(emptySet(), 1, 2))
        assertEquals(-1, transferDirection(setOf(1L), 1, 2))
        assertEquals(1, transferDirection(setOf(2L), 1, 2))
        assertEquals(0, transferDirection(setOf(1L, 2L), 1, 2))
        assertEquals(-1, transferDirection(setOf(1L, 3L), 1, 2))
    }

    @Test fun oneAccountsBalanceIsTheSameAsBefore() {
        val entries = listOf(entry(300, 1, 1, day = today.minusDays(1)), entry(200, 2, 1, day = today))
        val transfers = listOf(Transfer(fromAccountId = 2, toAccountId = 1, amountMinor = 100, epochDay = today.toEpochDay()))
        val debts = listOf(Debt(person = "Sam", amountMinor = 50, epochDay = today.toEpochDay(), accountId = 1))
        val balances = mapOf(1L to 1_000L, 2L to 400L, 3L to 9_999L)
        // How it was worked out with one account: every account given, the one picked named.
        val before = balanceHistory(balances, entries, transfers, debts, today.minusDays(2), today, accountId = 1, today = today)
        // Now: only the accounts picked are given.
        val after = balanceHistory(balances.filterKeys { it in setOf(1L) }, entries, transfers, debts, today.minusDays(2), today, today = today)
        assertEquals(before, after)
        assertEquals(listOf(1_250L, 950L, 1_000L), after.map { it.balanceMinor })
    }

    @Test fun twoAccountsTogetherIgnoreMoneyMovedBetweenThem() {
        val transfers = listOf(Transfer(fromAccountId = 2, toAccountId = 1, amountMinor = 100, epochDay = today.toEpochDay()))
        val balances = mapOf(1L to 1_000L, 2L to 400L, 3L to 9_999L)
        val picked = balanceHistory(balances.filterKeys { it in setOf(1L, 2L) }, emptyList(), transfers, emptyList(), today.minusDays(1), today, today = today)
        assertEquals(listOf(1_400L, 1_400L), picked.map { it.balanceMinor })
        // The third account isn't in it.
        assertTrue(picked.all { it.balanceMinor < 9_999L })
    }
}
