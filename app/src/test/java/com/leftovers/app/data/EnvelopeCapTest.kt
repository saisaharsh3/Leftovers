package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** #87, for envelopes: Safe to spend is capped by the money the envelope is kept in, and its spending counts there. */
class EnvelopeCapTest {
    private val today = LocalDate.of(2026, 12, 10)

    private fun acc(id: Long, balance: Long, outOfBudget: Boolean = false, opening: Long = 1_000_00) =
        AccountWithBalance(id, "A$id", "wallet", 0, opening, 0, null, balance, outOfBudget = outOfBudget)

    private fun spend(amount: Long, account: Long, note: String = "", outOfBudget: Boolean = false) = TransactionItem(
        id = amount, amountMinor = amount, type = TxType.EXPENSE, categoryId = 1, epochDay = today.minusDays(1).toEpochDay(), note = note,
        createdAt = 0, categoryName = "Food", categoryEmoji = "utensils", categoryColor = 0, accountId = account, receiptPath = null,
        outOfBudget = outOfBudget,
    )

    private val checking = acc(1, -500_00)
    private val tripSavings = acc(2, 30_000_00, outOfBudget = true)
    private val accounts = listOf(checking, tripSavings)

    private val range = BudgetPlan(mode = BudgetMode.RANGE, rangeMinor = 20_000_00, rangeFrom = today.minusDays(9), rangeTo = today.plusDays(20))

    @Test
    fun aMonthlyBudgetIsCappedByTheAccountsThatCount() {
        // Unchanged from #87: the checking account below zero, the savings left out don't make up for it.
        assertEquals(-500_00L, accounts.availableFor(BudgetPlan()))
    }

    @Test
    fun anEnvelopeInAnAccountIsCappedByThatAccount() {
        // The trip money is in savings, left out of Safe to spend: the envelope can still spend it.
        val trip = range.copy(rangeAccount = 2)
        assertEquals(30_000_00L, accounts.availableFor(trip))
        // And by no more than it holds.
        assertEquals(1_200_00L, listOf(checking, acc(2, 1_200_00, outOfBudget = true)).availableFor(trip))
        // Overdrawn: nothing to spend.
        assertEquals(-300_00L, listOf(checking, acc(2, -300_00)).availableFor(trip))
    }

    @Test
    fun aTagOnlyEnvelopeKeepsTheAccountsThatCount() {
        assertEquals(-500_00L, accounts.availableFor(range.copy(rangeTag = "trip")))
    }

    @Test
    fun anAccountWithoutAStartingBalanceDoesntCap() {
        val trip = range.copy(rangeAccount = 2)
        assertNull(listOf(checking, acc(2, -4_000_00, opening = 0)).availableFor(trip))
        // An account that's gone (deleted): nothing to cap by.
        assertNull(listOf(checking).availableFor(trip))
    }

    @Test
    fun theEnvelopesOwnSpendingCountsEvenFromAnAccountLeftOut() {
        val trip = range.copy(rangeAccount = 2)
        val scoped = envelopeScoped(listOf(spend(800_00, 2, outOfBudget = true), spend(300_00, 1)), trip)
        assertFalse(scoped[0].outOfBudget) // from the envelope's account: counts
        assertTrue(scoped[1].outOfBudget) // from elsewhere: not the envelope's
        // A tag and an account: both have to match.
        val tagged = envelopeScoped(listOf(spend(800_00, 2, "hotel", outOfBudget = true), spend(400_00, 2, "hotel #trip", outOfBudget = true)), trip.copy(rangeTag = "trip"))
        assertTrue(tagged[0].outOfBudget)
        assertFalse(tagged[1].outOfBudget)
        // A tag-only envelope leaves an account left out of the budget out.
        val tagOnly = envelopeScoped(listOf(spend(400_00, 2, "#trip", outOfBudget = true)), range.copy(rangeTag = "trip"))
        assertTrue(tagOnly[0].outOfBudget)
        // Not an envelope: nothing changes.
        assertEquals(listOf(spend(1_00, 2, outOfBudget = true)), envelopeScoped(listOf(spend(1_00, 2, outOfBudget = true)), BudgetPlan()))
    }

    @Test
    fun safeToSpendForATripEnvelope() {
        // ₹20,000 for 30 days, ₹800 spent from the savings yesterday, 21 days left including today.
        val trip = range.copy(rangeAccount = 2)
        val items = envelopeScoped(listOf(spend(800_00, 2, outOfBudget = true)), trip)
        val roomy = dailyBudget(20_000_00, items, today = today, periodEnd = range.rangeTo!!, available = listOf(acc(2, 29_200_00, true)).availableFor(trip))!!
        assertEquals((20_000_00 - 800_00) / 21, roomy.dailyLimit)
        assertFalse(roomy.byBalance)
        // Only ₹2,100 left in the savings: ₹100 a day, and it says so.
        val tight = dailyBudget(20_000_00, items, today = today, periodEnd = range.rangeTo!!, available = listOf(acc(2, 2_100_00, true)).availableFor(trip))!!
        assertEquals(100_00, tight.dailyLimit)
        assertTrue(tight.byBalance)
    }

    @Test
    fun aTagEnvelopeInTheMainAccountIgnoresTheRestOfThatAccount() {
        // #87, asked by a tester: ₹10,000 for #trip, paid from the main account. Only #trip spending from main uses it.
        val trip = range.copy(rangeMinor = 10_000_00, rangeTag = "trip", rangeAccount = 1)
        val income = spend(5_000_00, 1, "salary").copy(id = 9, type = TxType.INCOME)
        val items = envelopeScoped(listOf(spend(1_000_00, 1, "flights #trip"), spend(2_000_00, 1, "groceries"), income), trip)
        val main = { balance: Long -> listOf(acc(1, balance)).availableFor(trip) }
        // Plenty in main: ₹2,000 of groceries and money coming in change nothing; ₹9,000 left over 21 days.
        val roomy = dailyBudget(10_000_00, items, today = today, periodEnd = range.rangeTo!!, available = main(47_000_00))!!
        assertEquals((10_000_00 - 1_000_00) / 21, roomy.dailyLimit)
        assertFalse(roomy.byBalance)
        // The same with no other spending at all: the groceries really don't count.
        val tripOnly = envelopeScoped(listOf(spend(1_000_00, 1, "flights #trip")), trip)
        assertEquals(roomy.dailyLimit, dailyBudget(10_000_00, tripOnly, today = today, periodEnd = range.rangeTo!!, available = main(47_000_00))!!.dailyLimit)
        // Only if main falls below what the envelope has left (₹5,000 < ₹9,000) is the day limited by what's there.
        val short = dailyBudget(10_000_00, items, today = today, periodEnd = range.rangeTo!!, available = main(5_000_00))!!
        assertEquals(5_000_00 / 21, short.dailyLimit)
        assertTrue(short.byBalance)
    }
}
