package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Months from the budget's start day in Insights and Activity (#96), categories' own order (#93), Needs and Wants alone (#92). */
class BudgetMonthsTest {
    private val dec = YearMonth.of(2026, 12)
    private var nextId = 1L
    private fun tx(amount: Long, date: LocalDate, category: Long = 1, type: TxType = TxType.EXPENSE) = TransactionItem(
        id = nextId++, amountMinor = amount, type = type, categoryId = category, epochDay = date.toEpochDay(),
        note = "", createdAt = 0, categoryName = "Food", categoryEmoji = "", categoryColor = 0, accountId = null, receiptPath = null,
    )

    @Test fun aMonthFromThe10thRunsTo9thOfTheNext() {
        assertEquals(LocalDate.of(2026, 12, 10), BudgetMonths.start(dec, 10))
        assertEquals(LocalDate.of(2027, 1, 9), BudgetMonths.end(dec, 10))
        assertEquals(dec, BudgetMonths.of(LocalDate.of(2026, 12, 10), 10))
        assertEquals(dec, BudgetMonths.of(LocalDate.of(2027, 1, 9), 10))
        assertEquals(YearMonth.of(2026, 11), BudgetMonths.of(LocalDate.of(2026, 12, 9), 10))
        // The 1st is the calendar month.
        assertEquals(LocalDate.of(2026, 12, 31), BudgetMonths.end(dec, 1))
        assertEquals(dec, BudgetMonths.of(LocalDate.of(2026, 12, 1), 1))
    }

    @Test fun onlyABudgetByTheMonthOrYearSetsTheStartDay() {
        assertEquals(10, BudgetMonths.startDayOf(BudgetPlan(mode = BudgetMode.MONTHLY, startDay = 10)))
        assertEquals(10, BudgetMonths.startDayOf(BudgetPlan(mode = BudgetMode.YEARLY, startDay = 10)))
        assertEquals(1, BudgetMonths.startDayOf(BudgetPlan(mode = BudgetMode.PERIOD, startDay = 10)))
        assertEquals(1, BudgetMonths.startDayOf(BudgetPlan(mode = BudgetMode.RANGE, startDay = 10)))
        assertEquals(28, BudgetMonths.startDayOf(BudgetPlan(startDay = 31)))
    }

    @Test fun insightsMonthFollowsTheStartDay() {
        val p = InsightsPeriod(PeriodKind.MONTH, dec, startDay = 10)
        assertEquals(LocalDate.of(2026, 12, 10), p.start())
        assertEquals(LocalDate.of(2027, 1, 9), p.end())
        assertEquals("10 Dec – 9 Jan 2027", p.label())
        assertEquals("10 Nov – 9 Dec", p.previous()!!.label())
        assertEquals(LocalDate.of(2026, 11, 10), p.previous()!!.start())
        assertEquals(LocalDate.of(2026, 12, 9), p.previous()!!.end())
        val three = InsightsPeriod(PeriodKind.THREE_MONTHS, dec, startDay = 10)
        assertEquals(LocalDate.of(2026, 10, 10), three.start())
        // A year stays the calendar year.
        val year = InsightsPeriod(PeriodKind.YEAR, dec, startDay = 10)
        assertEquals(LocalDate.of(2026, 1, 1), year.start())
        assertEquals(1, year.barStartDay)
    }

    @Test fun thisMonthBeforeTheStartDayIsStillLastMonths() {
        val today = LocalDate.of(2026, 12, 6)
        val p = InsightsPeriod(PeriodKind.MONTH, dec).startingOn(10, today)
        assertEquals(YearMonth.of(2026, 11), p.anchor)
        assertEquals(LocalDate.of(2026, 11, 10), p.start())
        assertFalse(p.hasNext(today))
        // On or after it, this one.
        assertEquals(dec, InsightsPeriod(PeriodKind.MONTH, dec).startingOn(10, LocalDate.of(2026, 12, 10)).anchor)
        // The 1st changes nothing.
        assertEquals(InsightsPeriod(PeriodKind.MONTH, dec), InsightsPeriod(PeriodKind.MONTH, dec).startingOn(1, today))
    }

    @Test fun inAndOutAndTrendsCountByBudgetMonth() {
        // 9 Dec is November's budget month; 10 Dec is December's.
        val items = listOf(tx(1_000, LocalDate.of(2026, 12, 9)), tx(5_000, LocalDate.of(2026, 12, 10)), tx(2_000, LocalDate.of(2027, 1, 9)))
        val months = monthlyInOut(items, YearMonth.of(2026, 11), dec, startDay = 10)
        assertEquals(listOf(1_000L, 7_000L), months.map { it.outMinor })
        // Calendar months as before.
        assertEquals(listOf(6_000L), monthlyInOut(items, dec, dec).map { it.outMinor })
        val trends = spendingTrends(
            listOf(tx(10_000, LocalDate.of(2026, 12, 5)), tx(13_000, LocalDate.of(2026, 12, 20))),
            dec, TxType.EXPENSE, { "₹${it / 100}" }, today = LocalDate.of(2027, 1, 9), startDay = 10,
        )
        assertEquals(Trend("Food is up 30% vs last month", false), trends.first())
    }

    @Test fun theBudgetIsShownOnlyForMonthsThatStartWithIt() {
        val plan = BudgetPlan(mode = BudgetMode.MONTHLY, monthlyMinor = 30_000, startDay = 10, carry = CarryMode.NEVER)
        assertEquals(30_000L, plan.budgetForMonthFrom(dec, 10, emptyList()))
        assertEquals(0L, plan.budgetForMonthFrom(dec, 1, emptyList()))
        assertEquals(0L, BudgetPlan(mode = BudgetMode.PERIOD, periodMinor = 5_000, periodFrom = LocalDate.of(2026, 12, 1)).budgetForMonthFrom(dec, 1, emptyList()))
    }

    private fun cat(id: Long, position: Int, favourite: Boolean = false, hidden: Boolean = false, type: TxType = TxType.EXPENSE) =
        Category(id, "C$id", "x", 0, type, position = position, favourite = favourite, hidden = hidden)

    @Test fun favouritesComeFirstInTheirOrderThenTheMostUsed() {
        val today = LocalDate.of(2026, 12, 12)
        val all = listOf(cat(1, 0), cat(2, 1, favourite = true), cat(3, 2), cat(4, 3, favourite = true), cat(5, 4, hidden = true), cat(6, 5, type = TxType.INCOME))
        val used = listOf(tx(100, today, category = 3), tx(100, today, category = 3), tx(100, today, category = 1))
        assertEquals(listOf(2L, 4L, 3L, 1L), CategoryOrder.forAdding(all, used, TxType.EXPENSE, null, today).map { it.id })
        // Moved, the favourites follow the new order; unused ones keep the user's order.
        val moved = all.map { if (it.id == 4L) it.copy(position = -1) else it }
        assertEquals(listOf(4L, 2L, 1L, 3L), CategoryOrder.forAdding(moved, emptyList(), TxType.EXPENSE, null, today).map { it.id })
        // A hidden one only when the entry is already in it.
        assertTrue(CategoryOrder.forAdding(all, emptyList(), TxType.EXPENSE, 5, today).any { it.id == 5L })
        // Use from long ago doesn't count.
        val old = listOf(tx(100, today.minusDays(200), category = 3))
        assertEquals(listOf(2L, 4L, 1L, 3L), CategoryOrder.forAdding(all, old, TxType.EXPENSE, null, today).map { it.id })
        // One the app chose for this entry comes first, ahead of the favourites; the rest keep their order.
        assertEquals(listOf(1L, 2L, 4L, 3L), CategoryOrder.forAdding(all, used, TxType.EXPENSE, null, today, first = 1).map { it.id })
        // Not one of this type (or not there): no change.
        assertEquals(listOf(2L, 4L, 3L, 1L), CategoryOrder.forAdding(all, used, TxType.EXPENSE, null, today, first = 6).map { it.id })
    }

    @Test fun needsAndWantsCanBeChosenOnTheirOwn() {
        val cats = listOf(Category(1, "Rent", "x", 0, TxType.EXPENSE), Category(2, "needs", "x", 0, TxType.EXPENSE), Category(3, "Wants", "x", 0, TxType.INCOME))
        assertEquals(2L, Bucket.general(Bucket.NEED, cats)?.id)
        // An income category of the name isn't it.
        assertNull(Bucket.general(Bucket.WANT, cats))
        val made = Bucket.newGeneral(Bucket.WANT)
        assertEquals("Wants", made.name)
        assertEquals(Bucket.WANT, Bucket.of(made))
        assertEquals(TxType.EXPENSE, made.type)
        // Named "Needs" without a bucket set, it's still a need.
        assertEquals(Bucket.NEED, Bucket.of(cats[1]))
    }
}
