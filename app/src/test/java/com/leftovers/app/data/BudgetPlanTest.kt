package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BudgetPlanTest {
    private val aug = YearMonth.of(2026, 8)
    private val sep = YearMonth.of(2026, 9)
    private val oct = YearMonth.of(2026, 10)

    private var nextId = 1L
    private fun tx(type: TxType, amount: Long, month: YearMonth, addsToBudget: Boolean = false) = TransactionItem(
        id = nextId++, amountMinor = amount, type = type, categoryId = 1, epochDay = LocalDate.of(month.year, month.month, 10).toEpochDay(),
        note = "", createdAt = 0, categoryName = "", categoryEmoji = "", categoryColor = 0, accountId = null, receiptPath = null,
        addsToBudget = addsToBudget,
    )

    private val plan = BudgetPlan(monthlyMinor = 10_000, carry = CarryMode.ALWAYS, carryFrom = aug)

    @Test fun leftoversCarryForward() {
        val items = listOf(tx(TxType.EXPENSE, 6_000, aug), tx(TxType.EXPENSE, 9_000, sep))
        // Aug leaves 4,000; Sep has 14,000 and spends 9,000, leaving 5,000 for Oct.
        assertEquals(MonthBudget(10_000, 0, 5_000), plan.breakdownFor(oct, items))
    }

    @Test fun noBudgetSetMeansNoBudget() {
        // Extra income alone doesn't make a budget, or every spend would show as over it.
        val items = listOf(tx(TxType.INCOME, 499, oct, addsToBudget = true), tx(TxType.EXPENSE, 2_000, oct))
        assertEquals(0, plan.copy(monthlyMinor = 0).budgetFor(oct, items))
    }

    @Test fun overspendingIsNotCarried() {
        val items = listOf(tx(TxType.EXPENSE, 15_000, sep))
        assertEquals(10_000, plan.copy(carryFrom = sep).budgetFor(oct, items))
    }

    @Test fun extraIncomeAddsToItsMonthAndCarries() {
        val items = listOf(
            tx(TxType.INCOME, 2_000, sep, addsToBudget = true),
            tx(TxType.INCOME, 50_000, sep, addsToBudget = false), // salary
            tx(TxType.EXPENSE, 11_000, sep),
            tx(TxType.INCOME, 500, oct, addsToBudget = true),
        )
        assertEquals(12_000, plan.copy(carryFrom = sep, extraIncome = true).budgetFor(sep, items))
        assertEquals(MonthBudget(10_000, 500, 1_000), plan.copy(carryFrom = sep, extraIncome = true).breakdownFor(oct, items))
    }

    @Test fun extraIncomeLeavesTheBudgetAloneWhenOff() {
        val items = listOf(
            tx(TxType.INCOME, 2_000, sep, addsToBudget = true),
            tx(TxType.EXPENSE, 9_000, sep),
        )
        assertEquals(10_000, plan.copy(carryFrom = sep).budgetFor(sep, items))
        assertEquals(MonthBudget(10_000, 0, 1_000), plan.copy(carryFrom = sep, carry = CarryMode.ALWAYS).breakdownFor(oct, items))
    }

    @Test fun nothingCarriesBeforeStartOrWhenOff() {
        val items = listOf(tx(TxType.EXPENSE, 1_000, aug))
        assertEquals(10_000, plan.copy(carryFrom = sep).budgetFor(sep, items))
        assertEquals(10_000, plan.copy(carry = CarryMode.NEVER).budgetFor(oct, items))
    }

    @Test fun smartYearlySplitDoesNotDoubleCarry() {
        val smart = BudgetPlan(mode = BudgetMode.YEARLY, yearlyMinor = 120_000, split = YearSplit.SMART, carryFrom = aug)
        val items = listOf(tx(TxType.EXPENSE, 0, aug))
        // Jan–Sep spent nothing, so Oct gets 120,000 / 3 months left; no extra carry on top.
        assertEquals(40_000, smart.budgetFor(oct, items))
    }

    @Test fun askModeCarriesOnlyMonthsTheUserAccepted() {
        val ask = plan.copy(carry = CarryMode.ASK)
        val items = listOf(tx(TxType.EXPENSE, 6_000, aug), tx(TxType.EXPENSE, 7_000, sep))
        // Nothing answered yet: no carry, and September's 3,000 is waiting for an answer.
        assertEquals(10_000, ask.budgetFor(oct, items))
        assertEquals(3_000L, ask.pendingCarry(oct, items))
        // Declined August, accepted September.
        val answered = ask.copy(carryChoices = mapOf(aug to false, sep to true))
        assertEquals(MonthBudget(10_000, 0, 3_000), answered.breakdownFor(oct, items))
        assertEquals(null, answered.pendingCarry(oct, items))
    }

    @Test fun choicesRoundTrip() {
        val choices = mapOf(aug to true, sep to false)
        assertEquals(choices, BudgetPlan.decodeChoices(BudgetPlan.encodeChoices(choices)))
    }

    // With a payday start the budget month isn't the calendar month. On 1 Dec, with the 25th as payday, the budget
    // month is November's (25 Nov to 24 Dec): the card asks about October's, and the answer must be saved for it too.
    @Test fun carryWithAPaydayStartIsForTheBudgetMonth() {
        val asking = BudgetPlan(monthlyMinor = 10_000, carry = CarryMode.ASK, carryFrom = sep, startDay = 25)
        val now = asking.cycleOf(LocalDate.of(2026, 12, 1)).month
        assertEquals(YearMonth.of(2026, 11), now)
        // Spent 6,000 on 10 Nov, which is in October's budget month (25 Oct to 24 Nov).
        val items = listOf(tx(TxType.EXPENSE, 6_000, YearMonth.of(2026, 11)))
        assertEquals(4_000L, asking.pendingCarry(now, items))
        val answered = asking.copy(carryChoices = mapOf(now.minusMonths(1) to true))
        assertEquals(null, answered.pendingCarry(now, items))
        assertEquals(14_000, answered.budgetFor(now, items))
    }

    // Raising the budget in October is for October on: August and September keep the 10,000 they had, so what
    // they carry stays 5,000 instead of being worked out again at the new amount.
    @Test fun aNewBudgetDoesntChangeWhatPastMonthsCarried() {
        val items = listOf(tx(TxType.EXPENSE, 6_000, aug), tx(TxType.EXPENSE, 9_000, sep))
        val raised = plan.copy(monthlyMinor = 1_000_000, pastBase = plan.keptBases(oct))
        assertEquals(MonthBudget(1_000_000, 0, 5_000), raised.breakdownFor(oct, items))
        // Without kept amounts, it would have been worked out at a million a month (and stopped at a month's plan).
        assertEquals(MonthBudget(1_000_000, 0, 1_000_000), plan.copy(monthlyMinor = 1_000_000).breakdownFor(oct, items))
    }

    // A month takes in at most its own plan: months of spending nothing never make a budget more than double.
    @Test fun aMonthTakesInAtMostItsOwnPlan() {
        val items = listOf(tx(TxType.EXPENSE, 0, aug))
        assertEquals(MonthBudget(10_000, 0, 10_000), plan.breakdownFor(sep, items)) // all of August's 10,000
        // September had 20,000 and spent nothing: only 10,000 of it goes on.
        assertEquals(MonthBudget(10_000, 0, 10_000), plan.breakdownFor(oct, items))
        assertEquals(MonthBudget(10_000, 0, 10_000), plan.breakdownFor(YearMonth.of(2027, 8), items)) // a year on, the same
    }

    @Test fun justUnderTheCeilingCarriesInFull() {
        assertEquals(9_999, plan.breakdownFor(sep, listOf(tx(TxType.EXPENSE, 1, aug))).carried)
        assertEquals(10_000, plan.breakdownFor(sep, listOf(tx(TxType.EXPENSE, 0, aug))).carried)
    }

    // A budget typed as 10 crore by mistake and kept for a finished month: what it leaves can't flood the months after.
    @Test fun aMistypedMonthCantFloodTheMonthsAfter() {
        val typo = plan.copy(monthlyMinor = 7_000_000, pastBase = mapOf(aug to 10_000_000_000, sep to 10_000_000_000))
        val items = listOf(tx(TxType.EXPENSE, 4_500_000, aug), tx(TxType.EXPENSE, 3_000_000, sep))
        // September may take in up to its own 10 crore; October only up to its 70,000.
        assertEquals(MonthBudget(7_000_000, 0, 7_000_000), typo.breakdownFor(oct, items))
        assertEquals(14_000_000, typo.budgetFor(oct, items))
    }

    // The ceiling is the plan of the month the money goes into, which a custom split can make smaller or bigger.
    @Test fun theCeilingIsTheReceivingMonthsPlan() {
        val custom = BudgetPlan(
            mode = BudgetMode.YEARLY, yearlyMinor = 1, split = YearSplit.CUSTOM, custom = mapOf(8 to 30_000, 9 to 5_000, 10 to 20_000),
            carry = CarryMode.ALWAYS, carryFrom = aug,
        )
        val items = listOf(tx(TxType.EXPENSE, 0, aug))
        assertEquals(5_000, custom.breakdownFor(sep, items).carried) // 30,000 left, September's plan is 5,000
        assertEquals(10_000, custom.breakdownFor(oct, items).carried) // 5,000 + 5,000 left, under October's 20,000
    }

    @Test fun extraIncomeCarriesUpToTheCeilingToo() {
        val items = listOf(tx(TxType.INCOME, 25_000, aug, addsToBudget = true))
        assertEquals(10_000, plan.copy(extraIncome = true).breakdownFor(sep, items).carried)
    }

    // Asked whether to carry: the card says what was really left, and how much of it would go.
    @Test fun askingSaysTheWholeLeftoverAndHowMuchWouldGo() {
        val ask = plan.copy(carry = CarryMode.ASK, pastBase = mapOf(aug to 50_000))
        val items = listOf(tx(TxType.EXPENSE, 20_000, aug))
        assertEquals(30_000L, ask.pendingCarry(sep, items))
        assertEquals(10_000, ask.carryInto(sep, 30_000, items))
        assertEquals(4_000, ask.carryInto(sep, 4_000, items))
        assertEquals(10_000, ask.copy(carryChoices = mapOf(aug to true)).breakdownFor(sep, items).carried)
    }

    // A year's budget counts each month's plan once: what one month carries on is already in the next one's plan.
    @Test fun aRunOfMonthsCountsCarryingOverOnce() {
        val items = listOf(tx(TxType.EXPENSE, 0, aug))
        // Spending nothing: Aug 10,000, Sep 20,000, Oct 20,000 each on its own, but only 30,000 was ever planned.
        assertEquals(30_000, plan.budgetOver(listOf(aug, sep, oct), items))
        // Starting later takes in what came into the first month.
        assertEquals(30_000, plan.budgetOver(listOf(sep, oct), items)) // 10,000 carried into Sep + 2 plans
        assertEquals(plan.budgetFor(oct, items), plan.budgetOver(listOf(oct), items)) // one month: its own budget
        assertEquals(0, plan.budgetOver(emptyList(), items))
    }

    @Test fun extraIncomeCountsOnceInARunOfMonths() {
        val items = listOf(tx(TxType.INCOME, 2_000, sep, addsToBudget = true), tx(TxType.EXPENSE, 12_000, sep))
        assertEquals(32_000, plan.copy(extraIncome = true).budgetOver(listOf(aug, sep, oct), items))
    }

    // Only a monthly or yearly budget that starts on the 1st is a calendar month's budget.
    @Test fun whichBudgetsAreForCalendarMonths() {
        val items = emptyList<TransactionItem>()
        assertEquals(20_000, plan.calendarMonthBudget(oct, items)) // its 10,000 and 10,000 carried in
        assertEquals(0, plan.copy(startDay = 25).calendarMonthBudget(oct, items)) // payday to payday
        assertEquals(0, plan.copy(monthlyMinor = 0).calendarMonthBudget(oct, items)) // none set
        val period = BudgetPlan(mode = BudgetMode.PERIOD, periodMinor = 5_000, periodDays = 14, periodFrom = LocalDate.of(2026, 1, 5))
        assertEquals(0, period.calendarMonthBudget(oct, items))
        assertEquals(0, period.budgetOver(listOf(aug, sep), items)) // not 2 x 5,000
        val trip = BudgetPlan(mode = BudgetMode.RANGE, rangeMinor = 20_000, rangeFrom = LocalDate.now(), rangeTo = LocalDate.now().plusDays(10))
        assertEquals(0, trip.calendarMonthBudget(YearMonth.now(), items))
        assertEquals(10_000, BudgetPlan(mode = BudgetMode.YEARLY, yearlyMinor = 120_000).calendarMonthBudget(oct, items))
    }

    // Left as Plan and Budget show it: never more than the money in the accounts.
    @Test fun leftShownIsNeverMoreThanTheMoneyThereIs() {
        assertEquals(94_525, leftToShow(140_000, 45_475, available = 202_659)) // plenty there: as it is
        assertEquals(50_000, leftToShow(140_000, 45_475, available = 50_000)) // less there than the budget says
        assertEquals(94_525, leftToShow(140_000, 45_475, available = null)) // balances not kept: nothing to cap by
        assertEquals(0, leftToShow(140_000, 45_475, available = -3_000)) // accounts overdrawn
        assertEquals(-5_000, leftToShow(10_000, 15_000, available = 1_000)) // over budget says by how much
        assertEquals(0, leftToShow(10_000, 10_000, available = 500))
    }
}
