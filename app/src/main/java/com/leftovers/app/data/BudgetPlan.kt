package com.leftovers.app.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * One budget month: [month] names it, and it runs from [start] to [end]. With the budget month starting on the
 * 1st that's the calendar month; starting on the 25th (payday to payday), October's runs 25 Oct to 24 Nov (#34).
 */
data class BudgetCycle(val month: YearMonth, val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate) = date in start..end
    fun daysLeft(today: LocalDate = LocalDate.now()) = (end.toEpochDay() - today.toEpochDay() + 1).toInt().coerceAtLeast(1)
}

/**
 * Months that start on [startDay] (1 to 28), like the budget's (#96): with the 10th, December runs 10 Dec to 9 Jan.
 * With the 1st, they're calendar months.
 */
object BudgetMonths {
    fun day(startDay: Int) = startDay.coerceIn(1, 28)

    /** The month [date] counts in: the one whose start day it's on or after. */
    fun of(date: LocalDate, startDay: Int): YearMonth =
        if (date.dayOfMonth >= day(startDay)) YearMonth.from(date) else YearMonth.from(date).minusMonths(1)

    fun start(month: YearMonth, startDay: Int): LocalDate = month.atDay(day(startDay))
    fun end(month: YearMonth, startDay: Int): LocalDate = month.plusMonths(1).atDay(day(startDay)).minusDays(1)

    /** The start day Insights and Activity use: the budget's, for a budget by the month or year; otherwise the 1st. */
    fun startDayOf(plan: BudgetPlan): Int =
        if (plan.mode == BudgetMode.MONTHLY || plan.mode == BudgetMode.YEARLY) day(plan.startDay) else 1
}

/**
 * [RANGE]: one amount for dates the user picks, like two weeks or a trip (#34). [PERIOD]: one amount for every so many
 * days, starting on a payday, for people paid weekly or every two weeks (#45).
 */
enum class BudgetMode { MONTHLY, YEARLY, PERIOD, RANGE }

/**
 * What happens to money left unspent when a month ends. Overspending is never carried, and a month takes in at most its
 * own plan ([BudgetPlan.carryInto]), so it's never more than double what was planned for it.
 */
enum class CarryMode(val label: String) { ASK("Ask me"), ALWAYS("Always"), NEVER("Never") }

enum class YearSplit(val title: String, val description: String) {
    EVEN("Equal every month", "Your yearly budget ÷ 12. Simple and predictable."),
    SMART("Smart rollover", "What's left of the year ÷ months left. Spend less this month and next month gets more."),
    CUSTOM("Custom per month", "Set each month yourself, e.g. more for festival or holiday months."),
}

data class BudgetPlan(
    val mode: BudgetMode = BudgetMode.MONTHLY,
    val monthlyMinor: Long = 0,
    val yearlyMinor: Long = 0,
    val split: YearSplit = YearSplit.EVEN,
    /** Custom amounts keyed by month number (1 = January). */
    val custom: Map<Int, Long> = emptyMap(),
    val carry: CarryMode = CarryMode.ASK,
    /** First month whose leftovers can carry forward; set when the plan is first saved. */
    val carryFrom: YearMonth? = null,
    /** In [CarryMode.ASK], the user's answer for each finished month: true = carry into the next. */
    val carryChoices: Map<YearMonth, Boolean> = emptyMap(),
    /**
     * What finished months were planned at, kept when the budget changes: a new amount is for this month on, so
     * the months before keep theirs, and what they left to carry over stays what it really was.
     */
    val pastBase: Map<YearMonth, Long> = emptyMap(),
    /**
     * Whether income from categories marked "adds to budget" (gifts, bonuses...) raises that month's budget.
     * Off: the budget is the amount set, whatever comes in (#26).
     */
    val extraIncome: Boolean = false,
    /** The day of the month the budget month starts on, 1 to 28 (#34). */
    val startDay: Int = 1,
    /** [BudgetMode.RANGE]: the amount, and the first and last day it's for. */
    val rangeMinor: Long = 0,
    val rangeFrom: LocalDate? = null,
    val rangeTo: LocalDate? = null,
    /** 50/30/20 (#39): on, and the monthly income it splits; 0 uses the month's income as logged. */
    val buckets: Boolean = false,
    val bucketIncome: Long = 0,
    /** With [buckets]: adding an entry picks Needs, Wants or Savings first, then a category in it (#39). */
    val bucketPicker: Boolean = false,
    /** [BudgetMode.PERIOD]: the amount for each period, how many days one lasts, and a day one starts on. */
    val periodMinor: Long = 0,
    val periodDays: Int = 14,
    val periodFrom: LocalDate? = null,
    /**
     * [BudgetMode.RANGE] as an envelope (#42): only expenses with this #tag (without the #) and/or from this account
     * use it up. Null for both: every expense in the dates counts, as before.
     */
    val rangeTag: String? = null,
    val rangeAccount: Long? = null,
) {
    /** The tag an envelope counts, while it's one that counts by tag; null otherwise. */
    val envelopeTag: String? get() = rangeTag?.takeIf { envelope }

    /** Whether [date] is in the envelope's dates (or it has none set yet). */
    fun envelopeCovers(date: LocalDate): Boolean = (rangeFrom == null || date >= rangeFrom) && (rangeTo == null || date <= rangeTo)

    /** An envelope: a Dates budget that counts only the entries chosen for it, so other spending and bills leave it be. */
    val envelope: Boolean get() = mode == BudgetMode.RANGE && (rangeTag != null || rangeAccount != null)

    /** Whether [item] uses up the budget: always, unless this is an envelope and [item] isn't one of its entries. */
    fun counts(item: TransactionItem): Boolean = !envelope ||
        ((rangeTag == null || rangeTag in hashtags(item.note)) && (rangeAccount == null || item.accountId == rangeAccount))

    /** [BudgetMode.PERIOD]: the period [date] falls in, counted in whole periods from [periodFrom], back or forward. */
    private fun periodOf(date: LocalDate): BudgetCycle? {
        val from = periodFrom ?: return null
        val days = periodDays.coerceIn(1, 366).toLong()
        val start = from.plusDays(Math.floorDiv(date.toEpochDay() - from.toEpochDay(), days) * days)
        return BudgetCycle(YearMonth.from(start), start, start.plusDays(days - 1))
    }

    /** The dates of a [BudgetMode.RANGE] budget, when they're set. */
    private val range: BudgetCycle?
        get() {
            val from = rangeFrom ?: return null
            val to = rangeTo?.takeIf { it >= from } ?: return null
            return BudgetCycle(YearMonth.from(from), from, to)
        }

    private val firstDay get() = startDay.coerceIn(1, 28)

    /** The budget month [month] is named after: from its start day to the day before the next one's. */
    fun cycle(month: YearMonth): BudgetCycle =
        BudgetCycle(month, month.atDay(firstDay), month.plusMonths(1).atDay(firstDay).minusDays(1))

    /** The budget month [date] falls in; with dates of its own, their range while it lasts. */
    fun cycleOf(date: LocalDate): BudgetCycle {
        if (mode == BudgetMode.RANGE) range?.takeIf { date in it }?.let { return it }
        if (mode == BudgetMode.PERIOD) periodOf(date)?.let { return it }
        return cycle(if (date.dayOfMonth >= firstDay) YearMonth.from(date) else YearMonth.from(date).minusMonths(1))
    }

    /** Which budget month an entry counts in. */
    private fun budgetMonth(item: TransactionItem): YearMonth = cycleOf(item.date).month

    val isSet: Boolean
        get() = when (mode) {
            BudgetMode.MONTHLY -> monthlyMinor > 0
            BudgetMode.YEARLY -> yearlyMinor > 0
            BudgetMode.PERIOD -> periodMinor > 0 && periodFrom != null
            // Over once its last day has passed: there's nothing to spend against until new dates are set.
            BudgetMode.RANGE -> rangeMinor > 0 && range != null && !LocalDate.now().isAfter(rangeTo)
        }

    val customTotal: Long get() = custom.values.sum()

    /** Smart rollover already moves unspent money forward within the year; a one-off range has nothing to carry into. */
    val supportsCarry: Boolean get() = !(mode == BudgetMode.YEARLY && split == YearSplit.SMART) && mode != BudgetMode.RANGE && mode != BudgetMode.PERIOD

    private fun carries(month: YearMonth): Boolean = supportsCarry && when (carry) {
        CarryMode.ALWAYS -> true
        CarryMode.NEVER -> false
        CarryMode.ASK -> carryChoices[month] == true
    }

    /**
     * The total spending budget for [month]: the planned amount, plus income from categories that
     * add to the budget, plus anything carried over. [items] must contain all transactions.
     */
    /** With no budget set there's nothing to spend against, even if extra income or a carry-over would add to it. */
    fun budgetFor(month: YearMonth, items: List<TransactionItem>): Long = if (!isSet) 0 else breakdownFor(month, items).total

    fun breakdownFor(month: YearMonth, items: List<TransactionItem>): MonthBudget {
        // A range budget: its amount, plus extra income in its dates; there's no month to month.
        val r = range
        if (mode == BudgetMode.RANGE && r != null) {
            val income = if (!extraIncome) 0L else items.filter { it.date in r && it.type == TxType.INCOME && it.addsToBudget && !it.outOfBudget }.sumOf { it.amountMinor }
            return MonthBudget(rangeMinor, income, 0)
        }
        // Every few days: this period's amount, plus extra income in it; each period starts fresh.
        val p = periodOf(LocalDate.now())
        if (mode == BudgetMode.PERIOD && p != null) {
            val income = if (!extraIncome) 0L else items.filter { it.date in p && it.type == TxType.INCOME && it.addsToBudget && !it.outOfBudget }.sumOf { it.amountMinor }
            return MonthBudget(periodMinor, income, 0)
        }
        val byMonth = items.groupBy(::budgetMonth)
        fun income(m: YearMonth) = if (!extraIncome) 0L else byMonth[m].orEmpty().filter { it.type == TxType.INCOME && it.addsToBudget && !it.outOfBudget }.sumOf { it.amountMinor }
        fun spent(m: YearMonth) = byMonth[m].orEmpty().filter { it.type == TxType.EXPENSE && !it.outOfBudget }.sumOf { it.amountMinor }

        var carried = 0L
        val start = carryFrom
        if (start != null) {
            var m: YearMonth = start
            while (m < month) {
                val left = (baseFor(m, items) + income(m) + carried - spent(m)).coerceAtLeast(0)
                carried = if (carries(m)) carryInto(m.plusMonths(1), left, items) else 0
                m = m.plusMonths(1)
            }
        }
        return MonthBudget(baseFor(month, items), income(month), carried)
    }

    /**
     * Whether [month]'s budget is one for that calendar month, to set a calendar month's figures against (Insights, a
     * statement, the health score): a monthly or yearly budget whose month starts on the 1st. Not a budget for dates or
     * a pay period, nor a month that starts on payday.
     */
    fun coversCalendarMonth(month: YearMonth): Boolean =
        isSet && (mode == BudgetMode.MONTHLY || mode == BudgetMode.YEARLY) && cycle(month).start == month.atDay(1)

    /**
     * [month]'s budget for figures over months that start on [startDay] (#96): the budget month's, when its months
     * start that day too; 0 when they don't, or it isn't a budget by the month or year.
     */
    fun budgetForMonthFrom(month: YearMonth, startDay: Int, items: List<TransactionItem>): Long =
        if (isSet && (mode == BudgetMode.MONTHLY || mode == BudgetMode.YEARLY) && startDay.coerceIn(1, 28) == firstDay) budgetFor(month, items) else 0

    /** [month]'s budget for a calendar month's figures, or 0 when it isn't one ([coversCalendarMonth]). */
    fun calendarMonthBudget(month: YearMonth, items: List<TransactionItem>): Long =
        if (coversCalendarMonth(month)) budgetFor(month, items) else 0

    /**
     * The budget across [months] in a row, for a year's figures: each month's plan and extra income, and what was
     * carried into the first. What one month carries into the next is already in the months' plans, so it isn't
     * counted twice. 0 when they aren't calendar months' budgets ([coversCalendarMonth]).
     */
    fun budgetOver(months: List<YearMonth>, items: List<TransactionItem>): Long {
        if (months.isEmpty() || months.any { !coversCalendarMonth(it) }) return 0
        val each = months.sorted().map { breakdownFor(it, items) }
        return each.sumOf { it.planned + it.income } + each.first().carried
    }

    /** What was left unspent in [month] (never negative). */
    fun leftoverOf(month: YearMonth, items: List<TransactionItem>): Long {
        val spent = items.filter { it.type == TxType.EXPENSE && !it.outOfBudget && budgetMonth(it) == month && (mode != BudgetMode.RANGE || range?.let { r -> it.date in r } != false) }.sumOf { it.amountMinor }
        return (budgetFor(month, items) - spent).coerceAtLeast(0)
    }

    /** What carrying [left] into [month] adds to it: all of it, up to that month's own plan. */
    fun carryInto(month: YearMonth, left: Long, items: List<TransactionItem>): Long =
        left.coerceIn(0, baseFor(month, items).coerceAtLeast(0))

    /** Last month's leftover, when the user still needs to decide whether to carry it into [now] ([carryInto] says how much would go). */
    fun pendingCarry(now: YearMonth, items: List<TransactionItem>): Long? {
        val prev = now.minusMonths(1)
        val start = carryFrom ?: return null
        if (!isSet || !supportsCarry || carry != CarryMode.ASK || prev < start || prev in carryChoices) return null
        return leftoverOf(prev, items).takeIf { it > 0 }
    }

    /** The planned amount for [month] alone, before income and carry-over. */
    fun baseFor(month: YearMonth, items: List<TransactionItem>): Long = pastBase[month] ?: when (mode) {
        BudgetMode.MONTHLY -> monthlyMinor
        BudgetMode.RANGE -> rangeMinor
        BudgetMode.PERIOD -> periodMinor
        BudgetMode.YEARLY -> when {
            yearlyMinor <= 0 -> 0
            split == YearSplit.EVEN -> yearlyMinor / 12
            split == YearSplit.CUSTOM -> custom[month.monthValue] ?: 0
            else -> {
                val spentEarlier = items
                    .filter { it.type == TxType.EXPENSE && it.date.year == month.year && it.date.monthValue < month.monthValue }
                    .sumOf { it.amountMinor }
                val monthsLeft = 12 - month.monthValue + 1
                (yearlyMinor - spentEarlier).coerceAtLeast(0) / monthsLeft
            }
        }
    }

    /**
     * [pastBase] with every finished month from [carryFrom] up to [now] filled in at what this plan gives it, for
     * keeping before the plan changes. Months already kept stay as they were.
     */
    fun keptBases(now: YearMonth): Map<YearMonth, Long> {
        val start = carryFrom ?: return pastBase
        if (!isSet || !supportsCarry) return pastBase
        val kept = pastBase.toMutableMap()
        var m = start
        while (m < now) {
            // Smart yearly, the one split that needs the entries, never carries; so none are needed here.
            if (m !in kept) kept[m] = baseFor(m, emptyList())
            m = m.plusMonths(1)
        }
        return kept
    }

    companion object {
        fun encodeBases(bases: Map<YearMonth, Long>): String =
            bases.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value}" }

        fun decodeBases(raw: String?): Map<YearMonth, Long> =
            raw.orEmpty().split(';').mapNotNull { part ->
                val (k, v) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val month = runCatching { YearMonth.parse(k) }.getOrNull() ?: return@mapNotNull null
                month to (v.toLongOrNull() ?: return@mapNotNull null)
            }.toMap()

        fun encodeChoices(choices: Map<YearMonth, Boolean>): String =
            choices.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${if (it.value) 1 else 0}" }

        fun decodeChoices(raw: String?): Map<YearMonth, Boolean> =
            raw.orEmpty().split(';').mapNotNull { part ->
                val (k, v) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val month = runCatching { YearMonth.parse(k) }.getOrNull() ?: return@mapNotNull null
                month to (v == "1")
            }.toMap()

        fun encodeCustom(custom: Map<Int, Long>): String =
            custom.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value}" }

        fun decodeCustom(raw: String?): Map<Int, Long> =
            raw.orEmpty().split(';').mapNotNull { part ->
                val (k, v) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val month = k.toIntOrNull() ?: return@mapNotNull null
                val amount = v.toLongOrNull() ?: return@mapNotNull null
                month to amount
            }.toMap()
    }
}

/** How often a [BudgetMode.PERIOD] budget repeats, in words: "every week", "every 2 weeks", "every 10 days". */
fun periodName(days: Int): String = when {
    days == 7 -> "every week"
    days % 7 == 0 -> "every ${days / 7} weeks"
    days == 1 -> "every day"
    else -> "every $days days"
}

/** A month's budget split into where the money comes from. */
data class MonthBudget(val planned: Long, val income: Long, val carried: Long) {
    val total: Long get() = planned + income + carried
}
