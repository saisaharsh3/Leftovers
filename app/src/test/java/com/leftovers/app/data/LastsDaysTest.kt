package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Something bought to last (#106): Safe to spend takes a share of it a day; totals still count all of it on its day. */
class LastsDaysTest {
    // November: 30 days. ₹30,000 for the month is ₹1,000 a day from the 1st.
    private val first = LocalDate.of(2026, 11, 1)
    private val end = LocalDate.of(2026, 11, 30)

    private fun spend(amount: Long, day: LocalDate, lasts: Int = 1, type: TxType = TxType.EXPENSE, id: Long = day.toEpochDay() * 1000 + amount) = TransactionItem(
        id = id, amountMinor = amount, type = type, categoryId = 1, epochDay = day.toEpochDay(),
        note = "", createdAt = 0, categoryName = "Food", categoryEmoji = "food", categoryColor = 0, accountId = null, receiptPath = null,
        lastsDays = lasts,
    )

    @Test fun aWeeksShopTakesAShareEachDay() {
        val shop = spend(2_100_00, first, lasts = 7)
        val b = dailyBudget(30_000_00, listOf(shop), today = first, periodEnd = end)!!
        // ₹2,100 over 7 days: ₹300 today, ₹1,800 still to come.
        assertEquals(1_000_00, b.dailyLimit)
        assertEquals(300_00, b.spentToday)
        assertEquals(700_00, b.leftToday)
        assertEquals(1_800_00, b.ahead)
        // What's really left of the month: ₹27,900.
        assertEquals(27_900_00, b.monthLeft)
        assertFalse(b.monthUsedUp)
    }

    @Test fun withoutItTheWholeShopIsToday() {
        val b = dailyBudget(30_000_00, listOf(spend(2_100_00, first)), today = first, periodEnd = end)!!
        assertEquals(1_000_00, b.dailyLimit)
        assertEquals(2_100_00, b.spentToday)
        assertEquals(-1_100_00, b.leftToday)
        assertEquals(0, b.ahead)
    }

    @Test fun theDaysAfterStayEvenAndItEndsOnTheSeventh() {
        val shop = spend(2_100_00, first, lasts = 7)
        // 3rd: ₹600 of it before today (2 days), ₹300 today. ₹29,400 over 28 days: ₹1,050 a day.
        val third = dailyBudget(30_000_00, listOf(shop), today = first.plusDays(2), periodEnd = end)!!
        assertEquals(300_00, third.spentToday)
        assertEquals(1_200_00, third.ahead)
        assertEquals(1_050_00, third.dailyLimit)
        assertEquals(750_00, third.leftToday)
        // 7th, its last day: ₹300 today, nothing ahead.
        val seventh = dailyBudget(30_000_00, listOf(shop), today = first.plusDays(6), periodEnd = end)!!
        assertEquals(300_00, seventh.spentToday)
        assertEquals(0, seventh.ahead)
        // 8th: all of it before today. ₹27,900 over 23 days.
        val eighth = dailyBudget(30_000_00, listOf(shop), today = first.plusDays(7), periodEnd = end)!!
        assertEquals(0, eighth.spentToday)
        assertEquals(27_900_00L / 23, eighth.dailyLimit)
        assertEquals(27_900_00, eighth.monthLeft)
    }

    @Test fun theOddPaiseGoOnTheFirstDaysAndAddUp() {
        val shop = spend(100_00 + 5, first, lasts = 7) // ₹100.05: 1,429 paise a day and 2 left over
        val days = (0 until 7).map { shop.shareOn(first.toEpochDay() + it, end.toEpochDay()) }
        assertEquals(listOf(1430L, 1430, 1429, 1429, 1429, 1429, 1429), days)
        assertEquals(100_05L, days.sum())
        assertEquals(0L, shop.shareOn(first.toEpochDay() + 7, end.toEpochDay()))
        assertEquals(0L, shop.shareOn(first.toEpochDay() - 1, end.toEpochDay()))
        assertEquals(100_05L, shop.shareFrom(first.toEpochDay(), end.toEpochDay()))
    }

    @Test fun itNeverRunsPastTheBudgetMonth() {
        // Bought on the 28th to last a week: spread over the 28th, 29th and 30th only, so November counts all of it.
        val shop = spend(900_00, LocalDate.of(2026, 11, 28), lasts = 7)
        assertEquals(3, shop.spreadDays(end.toEpochDay()))
        val b = dailyBudget(30_000_00, listOf(shop), today = LocalDate.of(2026, 11, 28), periodEnd = end)!!
        assertEquals(300_00, b.spentToday)
        assertEquals(600_00, b.ahead)
        assertEquals(29_100_00, b.monthLeft)
    }

    @Test fun incomeIsNeverSpread() {
        assertEquals(1, spend(5_000_00, first, lasts = 7, type = TxType.INCOME).spreadDays(end.toEpochDay()))
    }

    @Test fun anAccountThatsRunLowStillCapsIt() {
        // ₹2,100 spent from an account that now holds ₹700: this morning it held ₹2,800, ₹1,800 of which is the
        // shop's days still to come. ₹1,000 left over 30 days: ₹33.33 a day, less than the budget's ₹1,000.
        val shop = spend(2_100_00, first, lasts = 7)
        val b = dailyBudget(30_000_00, listOf(shop), today = first, periodEnd = end, available = 700_00)!!
        assertTrue(b.byBalance)
        assertEquals((700_00L + 300_00 + 1_800_00) / 30, b.dailyLimit)
    }

    @Test fun overTodayTheNewLimitCountsTheSharesStillToCome() {
        // A ₹2,100 week's shop, and ₹1,500 more today: ₹1,800 today against ₹1,000.
        val b = dailyBudget(30_000_00, listOf(spend(2_100_00, first, lasts = 7), spend(1_500_00, first)), today = first, periodEnd = end)!!
        assertEquals(1_800_00, b.spentToday)
        assertEquals(-800_00, b.leftToday)
        // ₹26,400 really left, plus the ₹1,800 of shares the next days take from their own allowance: ₹28,200 over 29 days.
        assertEquals(26_400_00, b.monthLeft)
        assertEquals(28_200_00L / 29, b.newDailyLimit(30))
    }

    @Test fun usedUpMonthCountsWhatsSpreadAhead() {
        // ₹31,000 bought on the 1st to last the month: it isn't used up before today, just a share a day.
        val b = dailyBudget(30_000_00, listOf(spend(31_000_00, first, lasts = 30)), today = first.plusDays(1), periodEnd = end)!!
        assertFalse(b.monthUsedUp)
        assertEquals(-1_000_00, b.monthLeft)
    }

    @Test fun deletedAndBroughtBackItStillLasts() {
        val t = Transaction(5, 2_100_00, TxType.EXPENSE, 1, first.toEpochDay(), "Groceries", lastsDays = 7)
        assertEquals(7, DeletedTransaction.from(t).toTransaction().lastsDays)
    }

    @Test fun todaysSpendingOnHomeMatches() {
        val items = listOf(spend(2_100_00, first, lasts = 7), spend(250_00, first.plusDays(2)), spend(9_000_00, first.plusDays(2), type = TxType.INCOME))
        assertEquals(550_00, items.spentOn(first.plusDays(2), end))
    }
}
