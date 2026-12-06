package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Subscriptions every so many days or weeks (#89, #91): a 28-day recharge, a gym every 4 weeks, weekly, fortnightly. */
class EveryFewDaysTest {
    // A ₹299 recharge every 28 days, first on Fri 4 Dec 2026.
    private fun plan(days: Int = 28, first: LocalDate = LocalDate.of(2026, 12, 4), lastPosted: String? = null, amount: Long = 299_00) = Recurring(
        name = "Jio", amountMinor = amount, type = TxType.EXPENSE, categoryId = 1, dayOfMonth = first.dayOfMonth,
        startMonth = YearMonth.from(first).toString(), lastPostedMonth = lastPosted, everyDays = days,
    )

    @Test fun chargesFallEveryNDaysFromTheFirst() {
        val p = plan()
        assertEquals(
            listOf(LocalDate.of(2026, 12, 4), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 29), LocalDate.of(2027, 2, 26), LocalDate.of(2027, 3, 26)),
            p.chargesBetween(LocalDate.of(2026, 11, 1), LocalDate.of(2027, 3, 31)),
        )
        // Starting part way: only those on or after the start.
        assertEquals(listOf(LocalDate.of(2027, 1, 29)), p.chargesBetween(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 2, 25)))
        // Both ends count.
        assertEquals(listOf(LocalDate.of(2027, 1, 1)), p.chargesBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 1)))
        assertTrue(p.chargesBetween(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 1)).isEmpty())
    }

    @Test fun aMonthCanHoldTwoChargesOrNone() {
        // Every 28 days: 1 and 29 January both fall in January, then February has 26 Feb only.
        val p = plan()
        assertEquals(2, p.chargesIn(YearMonth.of(2027, 1)).size)
        assertEquals(1, p.chargesIn(YearMonth.of(2027, 2)).size)
        // Every 7 days: four or five a month.
        val weekly = plan(days = 7)
        assertEquals(4, weekly.chargesIn(YearMonth.of(2026, 12)).size) // 4, 11, 18, 25
        assertEquals(5, weekly.chargesIn(YearMonth.of(2027, 1)).size) // 1, 8, 15, 22, 29
        // Every 45 days: some months have none.
        val rarely = plan(days = 45)
        assertFalse(rarely.isDueIn(YearMonth.of(2027, 2))) // 4 Dec, 18 Jan, 4 Mar
        assertTrue(rarely.isDueIn(YearMonth.of(2027, 3)))
    }

    @Test fun nothingBeforeTheFirstCharge() {
        val p = plan(first = LocalDate.of(2027, 1, 15))
        assertTrue(p.chargesBetween(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 14)).isEmpty())
        assertNull(p.dueDate(LocalDate.of(2027, 1, 14)))
        assertEquals(LocalDate.of(2027, 1, 15), p.nextChargeDate(LocalDate.of(2026, 12, 20)))
    }

    @Test fun loggedChargesAreRememberedByDate() {
        val p = plan(lastPosted = "2027-01-01")
        assertTrue(p.settled(LocalDate.of(2026, 12, 4)))
        assertTrue(p.settled(LocalDate.of(2027, 1, 1)))
        assertFalse(p.settled(LocalDate.of(2027, 1, 29)))
        // Logged on the 1st of January, the 29th is still to come in the same month.
        assertEquals(1, p.pendingIn(YearMonth.of(2027, 1)))
        assertTrue(p.isPendingIn(YearMonth.of(2027, 1)))
        assertEquals("2027-01-29", p.marker(LocalDate.of(2027, 1, 29)))
    }

    @Test fun catchingUpLogsEveryMissedCharge() {
        // Not opened since the first charge: by 10 February, 1 Jan and 29 Jan are both due as well.
        val p = plan(lastPosted = "2026-12-04")
        assertEquals(listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 29)), p.unloggedUntil(LocalDate.of(2027, 2, 10)))
        assertEquals(LocalDate.of(2027, 1, 1), p.dueDate(LocalDate.of(2027, 2, 10)))
        // Never logged: from the first.
        assertEquals(LocalDate.of(2026, 12, 4), plan().dueDate(LocalDate.of(2026, 12, 4)))
        assertNull(plan().dueDate(LocalDate.of(2026, 12, 3)))
        // Paused: nothing is due.
        assertNull(p.copy(active = false).dueDate(LocalDate.of(2027, 2, 10)))
    }

    @Test fun nextChargeIsTheOneStillToBeLogged() {
        val p = plan(lastPosted = "2026-12-04")
        assertEquals(LocalDate.of(2027, 1, 1), p.nextChargeDate(LocalDate.of(2026, 12, 10)))
        // Its day has passed but it isn't logged yet (waiting to be marked paid): still that one.
        assertEquals(LocalDate.of(2027, 1, 1), p.nextChargeDate(LocalDate.of(2027, 1, 5)))
        // Once logged, the next.
        assertEquals(LocalDate.of(2027, 1, 29), p.copy(lastPostedMonth = "2027-01-01").nextChargeDate(LocalDate.of(2027, 1, 5)))
        // Paid early, several times over: after the last one paid.
        assertEquals(LocalDate.of(2027, 2, 26), p.copy(lastPostedMonth = "2027-01-29").nextChargeDate(LocalDate.of(2026, 12, 10)))
    }

    @Test fun whatItCostsAMonth() {
        // ₹299 every 28 days is about ₹325.02 a month (13.04 recharges a year), not ₹299.
        assertEquals(325_02L, plan().monthlyShareMinor)
        // A year of them: about 13 recharges.
        assertEquals(3_900_24L, plan().monthlyShareMinor * 12)
        // ₹1,000 a week is about ₹4,348.13 a month; fortnightly half that.
        assertEquals(4_348_13L, plan(days = 7, amount = 1_000_00).monthlyShareMinor)
        assertEquals(2_174_06L, plan(days = 14, amount = 1_000_00).monthlyShareMinor)
        // By the month, as before.
        assertEquals(299_00L, plan(days = 0).monthlyShareMinor)
    }

    @Test fun startingOnTheThirtyFirstKeepsItsDay() {
        // The first charge on 31 Jan, every 14 days: 14 Feb, 28 Feb, 14 Mar... not clamped to month ends.
        val p = plan(days = 14, first = LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 1, 31), p.firstCharge)
        assertEquals(
            listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 14), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 14)),
            p.chargesBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 20)),
        )
    }

    @Test fun acrossALeapDay() {
        // Every 7 days from Thu 24 Feb 2028: 2 March, passing 29 February.
        val p = plan(days = 7, first = LocalDate.of(2028, 2, 24))
        assertEquals(listOf(LocalDate.of(2028, 2, 24), LocalDate.of(2028, 3, 2)), p.chargesBetween(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 3, 8)))
    }

    @Test fun everyDayAndVeryLongGaps() {
        val daily = plan(days = 1)
        assertEquals(31, daily.chargesIn(YearMonth.of(2027, 1)).size)
        // 365 days: once a year, drifting a day in a leap year.
        val yearly = plan(days = 365, first = LocalDate.of(2027, 3, 1))
        assertEquals(listOf(LocalDate.of(2028, 2, 29)), yearly.chargesBetween(LocalDate.of(2027, 3, 2), LocalDate.of(2028, 3, 31)))
    }

    @Test fun interestForSoManyDays() {
        // 7% a year on ₹1,00,000 for 28 days: ₹536.99.
        val p = plan().copy(ratePercent = "7", type = TxType.INCOME)
        assertEquals(536_99L, p.interestOn(1_00_000_00))
    }

    @Test fun byTheMonthIsUnchanged() {
        // everyDays 0: the month's schedule exactly as before.
        val monthly = plan(days = 0, first = LocalDate.of(2026, 12, 31))
        assertFalse(monthly.byDays)
        assertEquals(LocalDate.of(2027, 2, 28), monthly.chargesIn(YearMonth.of(2027, 2)).single())
        assertEquals("2027-02", monthly.marker(LocalDate.of(2027, 2, 28)))
        assertTrue(monthly.copy(lastPostedMonth = "2027-02").settled(LocalDate.of(2027, 2, 28)))
        // A one-off is never "every so many days", even with days set.
        assertFalse(plan().copy(everyMonths = 0).byDays)
    }
}
