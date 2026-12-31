package com.leftovers.app.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * How much can be spent today: what's left of the month's budget (before today, minus
 * subscriptions still to be charged this month), spread evenly over the remaining days.
 */
data class DailyBudget(
    val dailyLimit: Long,
    val spentToday: Long,
    /** The month's budget, and what's left of it after everything spent and the subscriptions still due. */
    val monthlyBudget: Long = 0,
    val monthLeft: Long = 0,
    /** Subscriptions still to be charged before the budget month ends, already set aside from [monthLeft]. */
    val reserved: Long = 0,
    /** Less than the budget allows, because the accounts hold less than that (#87). */
    val byBalance: Boolean = false,
    /**
     * Already spent, but on things bought to last (#106) and so counted on the days after today, a share a day. It's
     * out of [monthLeft], but each of those days takes its share from its own allowance.
     */
    val ahead: Long = 0,
) {
    val leftToday: Long get() = dailyLimit - spentToday
    val usedFraction: Float get() = if (dailyLimit > 0) spentToday.toFloat() / dailyLimit else 1f
    /**
     * Over today's allowance, what each day after today can be instead (#61): what's left of the budget, after
     * today's spending and the bills still due, spread over the days after today. Null when today is the last day,
     * or nothing is left.
     */
    fun newDailyLimit(daysLeft: Int): Long? = (monthLeft + ahead).let { if (daysLeft > 1 && it > 0) it / (daysLeft - 1) else null }

    /** The month's budget was used up before today: there's no daily allowance, and [monthLeft] says by how much it's over. */
    val monthUsedUp: Boolean get() = monthlyBudget > 0 && monthLeft + spentToday + ahead <= 0
}

/**
 * The days [TransactionItem.lastsDays] spreads it over (#106): never past [periodEnd], the budget month's last day,
 * so the month still counts all of it. 1 for income, and for anything not bought to last.
 */
fun TransactionItem.spreadDays(periodEnd: Long): Int =
    if (lastsDays <= 1 || type != TxType.EXPENSE) 1 else minOf(lastsDays.toLong(), periodEnd - epochDay + 1).coerceAtLeast(1).toInt()

/**
 * What it takes from [day]'s allowance in Safe to spend: all of it on its own day, or for one bought to last
 * (#106), an even share on each of its days, the odd minor units on the first ones, so the shares add up to it.
 */
fun TransactionItem.shareOn(day: Long, periodEnd: Long): Long {
    val days = spreadDays(periodEnd)
    val k = day - epochDay
    if (k < 0 || k >= days) return 0
    return amountMinor / days + if (k < amountMinor % days) 1 else 0
}

/** Its shares from [day] to its last day. */
fun TransactionItem.shareFrom(day: Long, periodEnd: Long): Long {
    val days = spreadDays(periodEnd)
    return (maxOf(day, epochDay) until epochDay + days).sumOf { shareOn(it, periodEnd) }
}

/** What's spent on [day] for Safe to spend: its entries, and the day's share of anything bought to last (#106). */
fun List<TransactionItem>.spentOn(day: LocalDate, periodEnd: LocalDate): Long =
    filter { it.type == TxType.EXPENSE }.sumOf { it.shareOn(day.toEpochDay(), periodEnd.toEpochDay()) }

fun dailyBudget(
    monthlyBudget: Long,
    monthItems: List<TransactionItem>,
    reservedMinor: Long = 0,
    today: LocalDate = LocalDate.now(),
    /** The last day of the budget month, when it isn't the calendar month's (#34). */
    periodEnd: LocalDate = YearMonth.from(today).atEndOfMonth(),
    /**
     * What subscriptions charged today ([billsOn]). It was set aside from the month while it was still due, so it
     * comes out of the month like that, not out of today's allowance (#74).
     */
    billsToday: Long = 0,
    /**
     * The money in the accounts that count in Safe to spend, when their balances are kept ([spendableMoney]), or
     * null. Safe to spend is never more than that, after the bills still due (#87).
     */
    available: Long? = null,
): DailyBudget? {
    if (monthlyBudget <= 0) return null
    val todayDay = today.toEpochDay()
    // Spending from an account left out of the budget (#33) doesn't use it up.
    val expenses = monthItems.filter { it.type == TxType.EXPENSE && !it.outOfBudget }
    val end = periodEnd.toEpochDay()
    // Something bought to last (#106) counts a share a day: today's share today, the rest on the days still to come.
    val paid = expenses.filter { it.epochDay <= todayDay }
    val spentTodayAll = paid.sumOf { it.shareOn(todayDay, end) }
    val ahead = paid.sumOf { it.shareFrom(todayDay + 1, end) }
    val spentBefore = paid.sumOf { it.amountMinor } - spentTodayAll - ahead
    val bills = billsToday.coerceIn(0, spentTodayAll)
    val daysLeft = (end - todayDay + 1).toInt().coerceAtLeast(1)
    val byBudget = (monthlyBudget - spentBefore - bills - reservedMinor).coerceAtLeast(0)
    // What the accounts held this morning: today's own spending is still to come out of the allowance, and so are
    // the shares still ahead of what was bought to last, though their money has gone.
    val byMoney = available?.let { (it + spentTodayAll + ahead - bills - reservedMinor).coerceAtLeast(0) }
    val pool = if (byMoney != null && byMoney < byBudget) byMoney else byBudget
    return DailyBudget(
        pool / daysLeft, spentTodayAll - bills, monthlyBudget, monthlyBudget - spentBefore - spentTodayAll - ahead - reservedMinor, reservedMinor,
        byBalance = pool < byBudget,
        ahead = ahead,
    )
}

/**
 * What's left of the budget, as Plan and Budget show it: never more than the money there is ([available], as for
 * Safe to spend, #87), so a big carry-over or extra income can't promise money that isn't in the accounts. Over budget
 * is shown as it is. Null [available]: the balances aren't kept, so nothing caps it.
 */
fun leftToShow(budget: Long, spent: Long, available: Long?): Long {
    val left = budget - spent
    return if (left > 0 && available != null) minOf(left, available.coerceAtLeast(0)) else left
}

/**
 * Today's spending that a subscription logged (or a scheduled one-off): it was set aside from the month until today,
 * so [dailyBudget] keeps it out of today's allowance (#74).
 */
fun List<TransactionItem>.billsOn(day: LocalDate, recurring: List<RecurringItem>): Long {
    val bills = recurring.filter { it.type == TxType.EXPENSE }
    if (bills.isEmpty()) return 0
    return filter { t ->
        t.type == TxType.EXPENSE && !t.outOfBudget && t.epochDay == day.toEpochDay() &&
            bills.any { it.logged(t.type, t.categoryId, t.note, t.categoryName) }
    }.sumOf { it.amountMinor }
}

/**
 * The money in the accounts that count in Safe to spend, for [dailyBudget]'s `available` (#87). A savings account
 * left out of the budget isn't money to spend, so it doesn't lift the limit. Null when none of them has a starting
 * balance: then the balances only add up entries, and say nothing about what's really there.
 */
/**
 * What Safe to spend can't go past for [plan]: for an envelope kept in one account, that account's balance, whether or
 * not it counts in Safe to spend, as the envelope's money is there (#87); otherwise [spendableMoney]. Null when the
 * balance isn't kept (no starting balance), so nothing caps it.
 */
fun List<AccountWithBalance>.availableFor(plan: BudgetPlan, billsToPay: Long = 0): Long? {
    // Bills not paid yet are spent but still in the accounts; an envelope's account never had them in it.
    val id = plan.rangeAccount?.takeIf { plan.envelope } ?: return spendableMoney()?.minus(billsToPay)
    val account = firstOrNull { it.id == id } ?: return null
    return account.balanceMinor.takeIf { account.openingMinor != 0L || account.openingNative != null }
}

/**
 * An envelope's view of the entries (#42): expenses it doesn't cover are marked out of the budget, so every figure that
 * follows the budget leaves them out. Those from the account an envelope is kept in count even when that account is
 * left out of Safe to spend: choosing it for the envelope says they're its spending (#87).
 */
fun envelopeScoped(items: List<TransactionItem>, p: BudgetPlan): List<TransactionItem> =
    if (!p.envelope) items else items.map {
        when {
            it.type != TxType.EXPENSE -> it
            !p.counts(it) -> if (it.outOfBudget) it else it.copy(outOfBudget = true)
            it.outOfBudget && p.rangeAccount != null && it.accountId == p.rangeAccount -> it.copy(outOfBudget = false)
            else -> it
        }
    }

fun List<AccountWithBalance>.spendableMoney(): Long? {
    val counted = filterNot { it.outOfBudget }
    if (counted.none { it.openingMinor != 0L || it.openingNative != null }) return null
    return counted.sumOf { it.balanceMinor }
}
