package com.leftovers.app.data

import com.leftovers.app.util.AmountSum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The money maths at its edges: month ends, leap years, last days, odd amounts and paise. */
class CalculationEdgeCasesTest {
    private fun bill(day: Int, start: String, every: Int = 1, lastPosted: String? = null, amount: Long = 1_000_00) =
        Recurring(id = 1, name = "Bill", amountMinor = amount, type = TxType.EXPENSE, categoryId = 1, dayOfMonth = day, startMonth = start, lastPostedMonth = lastPosted, everyMonths = every)

    private fun spend(amount: Long, day: LocalDate) = TransactionItem(
        id = day.toEpochDay() * 1000 + amount, amountMinor = amount, type = TxType.EXPENSE, categoryId = 1, epochDay = day.toEpochDay(),
        note = "", createdAt = 0, categoryName = "Food", categoryEmoji = "food", categoryColor = 0, accountId = null, receiptPath = null,
    )

    // --- Subscriptions: which day, which month ---

    @Test fun the31stFallsOnTheLastDayOfShortMonths() {
        val r = bill(31, "2026-01")
        assertEquals(LocalDate.of(2026, 2, 28), r.chargeDate(YearMonth.of(2026, 2)))
        assertEquals(LocalDate.of(2028, 2, 29), r.chargeDate(YearMonth.of(2028, 2)))
        assertEquals(LocalDate.of(2026, 4, 30), r.chargeDate(YearMonth.of(2026, 4)))
        assertEquals(LocalDate.of(2026, 12, 31), r.chargeDate(YearMonth.of(2026, 12)))
    }

    @Test fun everyThreeMonthsIsOnlyDueOnItsCycle() {
        val r = bill(10, "2026-01", every = 3)
        assertTrue(r.isDueIn(YearMonth.of(2026, 1)))
        assertFalse(r.isDueIn(YearMonth.of(2026, 2)))
        assertTrue(r.isDueIn(YearMonth.of(2026, 4)))
        assertTrue(r.isDueIn(YearMonth.of(2027, 1)))
        assertFalse(r.isDueIn(YearMonth.of(2025, 12)))
        assertEquals(LocalDate.of(2026, 4, 10), r.copy(lastPostedMonth = "2026-01").nextChargeDate(LocalDate.of(2026, 2, 15)))
    }

    @Test fun paidEarlySeveralTimesOverSkipsEveryPaidMonth() {
        // Paid through February on 1 Dec: the next charge is March, not a month already paid.
        val r = bill(5, "2026-01", lastPosted = "2027-02")
        assertEquals(LocalDate.of(2027, 3, 5), r.nextChargeDate(LocalDate.of(2026, 12, 1)))
        assertNull(r.dueMonth(LocalDate.of(2026, 12, 20)))
    }

    @Test fun aBillNotYetStartedIsNextChargedInItsFirstMonth() {
        val r = bill(15, "2027-03")
        assertEquals(LocalDate.of(2027, 3, 15), r.nextChargeDate(LocalDate.of(2026, 12, 1)))
        assertFalse(r.isPendingIn(YearMonth.of(2026, 12)))
    }

    @Test fun aPausedBillIsNeverPending() {
        assertFalse(bill(5, "2026-01").copy(active = false).isPendingIn(YearMonth.of(2026, 12)))
    }

    @Test fun anUnpaidBillFromLastMonthIsStillDue() {
        val r = bill(28, "2026-01", lastPosted = "2026-10")
        assertEquals(YearMonth.of(2026, 11), r.dueMonth(LocalDate.of(2026, 12, 1)))
    }

    @Test fun interestOnAPaymentRoundsToThePaisa() {
        val r = bill(1, "2026-01").copy(ratePercent = "7.5")
        // 1,00,000 at 7.5% a year, for one month: 625.00.
        assertEquals(625_00L, r.interestOn(1_00_000_00))
        assertEquals(0L, r.interestOn(-5_000_00))
        assertNull(bill(1, "2026-01").interestOn(1_00_000_00))
    }

    // --- Daily allowance ---

    @Test fun theLastDayGetsEverythingThatsLeft() {
        val last = LocalDate.of(2026, 12, 31)
        val b = dailyBudget(31_000_00, listOf(spend(20_000_00, last.minusDays(10))), today = last)!!
        assertEquals(11_000_00, b.dailyLimit)
        assertNull(b.newDailyLimit(1))
    }

    @Test fun overspentBeforeTodayLeavesNothingNotLessThanNothing() {
        val today = LocalDate.of(2026, 12, 10)
        val b = dailyBudget(10_000_00, listOf(spend(12_000_00, today.minusDays(1))), today = today)!!
        assertEquals(0, b.dailyLimit)
        assertTrue(b.monthUsedUp)
        assertEquals(-2_000_00, b.monthLeft)
    }

    @Test fun billsStillDueAreSetAsideFromEveryDay() {
        val today = LocalDate.of(2026, 12, 22) // 10 days left
        val b = dailyBudget(10_000_00, emptyList(), reservedMinor = 3_000_00, today = today)!!
        assertEquals(700_00, b.dailyLimit)
    }

    @Test fun aPaydayMonthEndsOnItsOwnDay() {
        val today = LocalDate.of(2026, 12, 20)
        val b = dailyBudget(10_000_00, emptyList(), today = today, periodEnd = LocalDate.of(2026, 12, 24))!!
        assertEquals(2_000_00, b.dailyLimit) // 5 days, today included
    }

    @Test fun theNewDailyLimitSpreadsWhatsLeftOverTheDaysAfterToday() {
        val today = LocalDate.of(2026, 12, 22) // 10 days left
        val b = dailyBudget(10_000_00, listOf(spend(1_900_00, today)), today = today)!!
        assertEquals(-900_00, b.leftToday)
        assertEquals(900_00L, b.newDailyLimit(10)) // 8,100 over 9 days
    }

    @Test fun aBudgetOfNothingHasNoAllowance() {
        assertNull(dailyBudget(0, emptyList()))
    }

    // --- Yearly budgets and bills spread over months ---

    @Test fun aYearlyBudgetSplitEvenlyLosesNoMoreThanAFewPaise() {
        val plan = BudgetPlan(mode = BudgetMode.YEARLY, yearlyMinor = 1_00_000_00, split = YearSplit.EVEN)
        val month = plan.baseFor(YearMonth.of(2026, 5), emptyList())
        assertEquals(8_333_33L, month)
        assertTrue(1_00_000_00 - month * 12 in 0..11)
    }

    @Test fun aYearlyBillsMonthlyShare() {
        assertEquals(1_000_00L, bill(1, "2026-01", every = 12, amount = 12_000_00).monthlyShareMinor)
    }

    // --- Forecast ---

    @Test fun theForecastFollowsThisMonthsPaceWithBillsStillDue() {
        val today = LocalDate.of(2026, 11, 10) // 20 days left in November
        val items = listOf(spend(1_000_00, today.minusDays(5)))
        val rent = RecurringItem(0, "Rent", 5_000_00, TxType.EXPENSE, 2, 20, "2026-01", "2026-10", true, 1, null, "Bills", "bills", 0)
        // 1,000 in 10 days is 100 a day: 2,000 more, and rent still to come.
        assertEquals(50_000_00L - 2_000_00 - 5_000_00, forecastMonthEnd(50_000_00, items, listOf(rent), today))
    }

    // --- Keypad sums ---

    @Test fun keypadSumsAtTheirEdges() {
        assertEquals(30L, AmountSum.evaluate("0.1+0.2"))
        assertNull(AmountSum.evaluate("100÷0"))
        assertEquals(0L, AmountSum.evaluate("50−50"))
        assertEquals(1_00_00_000_00L, AmountSum.evaluate("1000000×10"))
    }

    // --- Custom intervals (#89) ---

    @Test fun everyTwoMonths() {
        val r = bill(10, "2026-01", every = 2)
        assertTrue(r.isDueIn(YearMonth.of(2026, 3)))
        assertFalse(r.isDueIn(YearMonth.of(2026, 4)))
        assertEquals(LocalDate.of(2026, 5, 10), r.copy(lastPostedMonth = "2026-03").nextChargeDate(LocalDate.of(2026, 3, 20)))
        assertEquals(500_00L, r.monthlyShareMinor)
    }

    @Test fun everyFifteenMonthsCrossesYears() {
        val r = bill(1, "2026-01", every = 15)
        assertTrue(r.isDueIn(YearMonth.of(2027, 4)))
        assertFalse(r.isDueIn(YearMonth.of(2027, 1)))
        assertEquals(LocalDate.of(2027, 4, 1), r.copy(lastPostedMonth = "2026-01").nextChargeDate(LocalDate.of(2026, 6, 1)))
    }

    @Test fun everyTwoYears() {
        val r = bill(29, "2024-02", every = 24, lastPosted = "2024-02")
        // From the 29th in a leap February to the 28th two years on.
        assertEquals(LocalDate.of(2026, 2, 28), r.nextChargeDate(LocalDate.of(2025, 3, 1)))
        assertFalse(r.isPendingIn(YearMonth.of(2025, 2)))
        assertEquals(1_000_00L / 24, r.monthlyShareMinor)
    }

    @Test fun intervalsInWords() {
        assertEquals("every month", com.leftovers.app.ui.screens.everyText(1))
        assertEquals("every 2 months", com.leftovers.app.ui.screens.everyText(2))
        assertEquals("every 15 months", com.leftovers.app.ui.screens.everyText(15))
        assertEquals("every year", com.leftovers.app.ui.screens.everyText(12))
        assertEquals("every 2 years", com.leftovers.app.ui.screens.everyText(24))
    }
}
