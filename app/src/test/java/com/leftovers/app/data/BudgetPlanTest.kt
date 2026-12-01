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
        // Without kept amounts, it would have been worked out at a million a month.
        assertEquals(MonthBudget(1_000_000, 0, 1_985_000), plan.copy(monthlyMinor = 1_000_000).breakdownFor(oct, items))
    }
}
