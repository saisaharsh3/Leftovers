package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialHealthTest {
    private val fmt: (Long) -> String = { "₹${it / 100}" }

    @Test fun healthyMonth() {
        // Kept 30%, within budget, owes nothing, 8 months of cushion, steady pay.
        val h = FinancialHealth.of(100_000_00, 70_000_00, 1.0, 80_000_00, 0, 560_000_00, listOf(100_000_00, 100_000_00, 100_000_00), fmt)!!
        assertEquals(100, h.score)
        assertEquals("Great", h.label)
        assertEquals("You kept 30% of what came in", h.parts[0].detail)
    }

    @Test fun overspendingAndOwing() {
        // Spent more than came in, 20% over budget, owes half a month's pay, no cushion.
        val h = FinancialHealth.of(50_000_00, 60_000_00, 1.0, 50_000_00, 25_000_00, 0, listOf(50_000_00, 50_000_00, 50_000_00), fmt)!!
        assertTrue(h.score < 40)
        assertEquals("Needs attention", h.label)
        assertEquals("You spent 20% more than came in", h.parts[0].detail)
        assertEquals("You owe ₹25000, 50% of a month's income", h.parts[2].detail)
        assertEquals("Nothing put by for a rainy day yet", h.parts[3].detail)
    }

    @Test fun whatItCantTellIsLeftOut() {
        // No income logged: saving and steady income are left out, and the rest still make a score.
        val h = FinancialHealth.of(0, 30_000_00, 1.0, 40_000_00, 0, 90_000_00, emptyList(), fmt)!!
        assertNull(h.parts[0].score)
        assertNull(h.parts[4].score)
        // Spending 75% of the budget is full marks, owing nothing is too, three months' cushion is half.
        assertEquals(Math.round((25 * 1f + 20 * 1f + 20 * 0.5f) / 65 * 100), h.score)
    }

    @Test fun nothingLoggedIsNoScore() {
        assertNull(FinancialHealth.of(0, 0, 1.0, null, 0, 0, emptyList(), fmt))
    }

    @Test fun unsteadyIncomeCountsLess() {
        val steady = FinancialHealth.of(90_000_00, 60_000_00, 3.0, null, 0, 0, listOf(30_000_00, 30_000_00, 30_000_00), fmt)!!
        val jumpy = FinancialHealth.of(90_000_00, 60_000_00, 3.0, null, 0, 0, listOf(5_000_00, 70_000_00, 15_000_00), fmt)!!
        assertEquals(1f, steady.parts[4].score)
        assertTrue(jumpy.parts[4].score!! < 0.2f)
        assertTrue(jumpy.score < steady.score)
    }

    // --- A month still going: judged by where it's heading ---

    private fun spend(amount: Long, day: java.time.LocalDate, note: String = "", category: Long = 1) = TransactionItem(
        id = day.toEpochDay() * 1000 + amount, amountMinor = amount, type = TxType.EXPENSE, categoryId = category, epochDay = day.toEpochDay(),
        note = note, createdAt = 0, categoryName = "Food", categoryEmoji = "food", categoryColor = 0, accountId = null, receiptPath = null,
    )
    private fun rent(lastPosted: String?) = RecurringItem(0, "Rent", 15_000_00, TxType.EXPENSE, 2, 1, "2026-01", lastPosted, true, 1, null, "Bills", "bills", 0)

    @Test fun halfTheBudgetGoneInFourDaysIsNotGreat() {
        val today = java.time.LocalDate.of(2026, 12, 4)
        val items = listOf(spend(20_000_00, today.minusDays(1)))
        val projected = projectedMonthSpend(items, emptyList(), today)!!
        // 20,000 in 4 days is 5,000 a day: 1,55,000 by the 31st.
        assertEquals(155_000_00L, projected)
        val pay = listOf(100_000_00L, 100_000_00, 100_000_00)
        val before = FinancialHealth.of(100_000_00, 20_000_00, 1.0, 40_000_00, 0, 200_000_00, pay, fmt)!!
        val after = FinancialHealth.of(100_000_00, 20_000_00, 1.0, 40_000_00, 0, 200_000_00, pay, fmt, projected = projected)!!
        println("4 Dec, 50% of the budget gone: before ${before.score} ${before.label}, after ${after.score} ${after.label}")
        assertEquals("Great", before.label)
        assertTrue(after.score < 40)
        assertEquals("50% of your budget gone so far, on course for 388% by the end of the month", after.parts[1].detail)
        assertEquals(0f, after.parts[1].score)
    }

    @Test fun onPaceIsStillFullMarks() {
        // Half way through, 45% of the budget gone: on course for 90%, within it.
        val today = java.time.LocalDate.of(2026, 11, 15)
        val projected = projectedMonthSpend(listOf(spend(18_000_00, today)), emptyList(), today)!!
        assertEquals(36_000_00L, projected)
        val h = FinancialHealth.of(100_000_00, 18_000_00, 1.0, 40_000_00, 0, 400_000_00, listOf(100_000_00, 100_000_00, 100_000_00), fmt, projected = projected)!!
        assertEquals(1f, h.parts[1].score)
        assertEquals(100, h.score)
    }

    @Test fun rentPaidOnTheFirstIsntTakenAsADailyHabit() {
        val today = java.time.LocalDate.of(2026, 12, 4)
        val items = listOf(spend(15_000_00, today.minusDays(3), "Rent", category = 2), spend(2_000_00, today))
        // Rent counted once; 2,000 in 4 days of the rest is 15,500 by the end: 30,500 in all.
        assertEquals(30_500_00L, projectedMonthSpend(items, listOf(rent("2026-12")), today))
        // Rent not paid yet this month: still to come, in full.
        assertEquals(15_500_00L + 15_000_00, projectedMonthSpend(listOf(spend(2_000_00, today)), listOf(rent("2026-11")), today))
    }

    @Test fun theFirstDaysArentReadAsAWholeMonthOfThem() {
        // 900 on the 1st: taken over three days (300 a day), not 900 a day.
        assertEquals(9_300_00L, projectedMonthSpend(listOf(spend(900_00, java.time.LocalDate.of(2026, 12, 1))), emptyList(), java.time.LocalDate.of(2026, 12, 1)))
        // The last day: the month is done, so what's spent is what it comes to.
        assertNull(projectedMonthSpend(emptyList(), emptyList(), java.time.LocalDate.of(2026, 12, 31)))
    }

    @Test fun aFinishedMonthReadsAsBefore() {
        val h = FinancialHealth.of(100_000_00, 70_000_00, 1.0, 80_000_00, 0, 560_000_00, listOf(100_000_00, 100_000_00, 100_000_00), fmt, projected = null)!!
        assertEquals("You spent 88% of your budget", h.parts[1].detail)
        assertEquals(100, h.score)
    }
}
