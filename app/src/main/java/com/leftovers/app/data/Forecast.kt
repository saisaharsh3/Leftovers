package com.leftovers.app.data

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/**
 * Where the total balance is heading by the end of [today]'s month: day-to-day spending carries on at
 * this month's pace, and bills and income still due this month land as scheduled.
 * Null in the first two days of a month, when there's too little to go on.
 */
fun forecastMonthEnd(balanceMinor: Long, items: List<TransactionItem>, recurring: List<RecurringItem>, today: LocalDate = LocalDate.now()): Long? {
    if (today.dayOfMonth < 3) return null
    val month = YearMonth.from(today)
    val subs = recurring.filter { it.active }
    // Bills a subscription logged are counted on their own schedule, not as a daily habit.
    fun isBill(t: TransactionItem) = subs.any {
        it.amountMinor == t.amountMinor && it.logged(t.type, t.categoryId, t.note, t.categoryName)
    }
    val spent = items
        .filter { it.type == TxType.EXPENSE && YearMonth.from(it.date) == month && it.date <= today && !isBill(it) }
        .sumOf { it.amountMinor }
    val daily = spent / today.dayOfMonth
    val daysLeft = month.lengthOfMonth() - today.dayOfMonth
    fun pending(type: TxType) = subs.filter { it.type == type && it.toRecurring().isPendingIn(month) }.sumOf { it.amountMinor }
    return balanceMinor - daily * daysLeft - pending(TxType.EXPENSE) + pending(TxType.INCOME)
}

/**
 * What [today]'s month is on course to spend by its end: day-to-day spending carried on at its pace so far, and bills
 * counted as they're scheduled (paid ones as paid, ones still due this month in full), not as a daily habit.
 * Null on the last day, when the month is all but done. Under three days in, the pace is taken over three days, so one
 * early shop isn't read as a month of them.
 */
fun projectedMonthSpend(items: List<TransactionItem>, recurring: List<RecurringItem>, today: LocalDate = LocalDate.now()): Long? {
    val month = YearMonth.from(today)
    if (today.dayOfMonth >= month.lengthOfMonth()) return null
    val subs = recurring.filter { it.active }
    fun isBill(t: TransactionItem) = subs.any { it.amountMinor == t.amountMinor && it.logged(t.type, t.categoryId, t.note, t.categoryName) }
    val spent = items.filter { it.type == TxType.EXPENSE && YearMonth.from(it.date) == month && it.date <= today }
    val bills = spent.filter(::isBill).sumOf { it.amountMinor }
    val daily = spent.filterNot(::isBill).sumOf { it.amountMinor }
    val pace = daily * month.lengthOfMonth() / today.dayOfMonth.coerceAtLeast(3)
    val due = subs.filter { it.type == TxType.EXPENSE && it.toRecurring().isPendingIn(month) }.sumOf { it.amountMinor }
    return bills + maxOf(pace, daily) + due
}

/** A repeating expense that looks like a subscription the user hasn't set up yet. */
data class SubscriptionSuggestion(val key: String, val name: String, val amountMinor: Long, val categoryId: Long, val dayOfMonth: Int)

/**
 * Expenses with the same note logged once a month for the last three months, for about the same
 * amount on about the same day, that aren't already a subscription and weren't dismissed.
 */
fun findLikelySubscriptions(
    items: List<TransactionItem>,
    recurring: List<RecurringItem>,
    dismissed: Set<String>,
    today: LocalDate = LocalDate.now(),
): List<SubscriptionSuggestion> {
    val known = recurring.map { it.name.trim().lowercase() }.toSet()
    val thisMonth = YearMonth.from(today)
    return items
        .filter { it.type == TxType.EXPENSE && it.note.isNotBlank() }
        .groupBy { it.note.trim().lowercase() }
        .mapNotNull { (name, list) ->
            val key = "sub:$name"
            if (name in known || key in dismissed) return@mapNotNull null
            val latest = list.maxBy { it.epochDay }
            val lastMonth = YearMonth.from(latest.date)
            // Still going: seen this month or last.
            if (lastMonth < thisMonth.minusMonths(1)) return@mapNotNull null
            val byMonth = list.groupBy { YearMonth.from(it.date) }
            // Exactly once in each of the last three months; daily coffees aren't subscriptions.
            val recent = (0L..2L).map { byMonth[lastMonth.minusMonths(it)].orEmpty() }
            if (recent.any { it.size != 1 }) return@mapNotNull null
            val entries = recent.map { it.single() }
            if (entries.any { abs(it.amountMinor - latest.amountMinor) > latest.amountMinor / 10 }) return@mapNotNull null
            val days = entries.map { it.date.dayOfMonth }
            if (days.max() - days.min() > 5) return@mapNotNull null
            SubscriptionSuggestion(key, latest.note.trim(), latest.amountMinor, latest.categoryId, latest.date.dayOfMonth)
        }
        .sortedByDescending { it.amountMinor }
}

// A tag starts a word ("#goa", not "abc#goa") and has a letter in it, so "Order #4521" isn't a tag.
private val tagPattern = Regex("""(?<![\p{L}\p{N}_#&])#((?=[\p{N}_-]*\p{L})[\p{L}\p{N}_-]+)""")

/** Hashtags in a note, lower-cased, without the #. */
fun hashtags(note: String): List<String> =
    tagPattern.findAll(note).map { it.groupValues[1].trimEnd('-', '_').lowercase() }.filter { it.isNotEmpty() }.distinct().toList()

/**
 * The note without its #tags, to show apart from them (#31). Tags are still stored in the note, so backups,
 * search, sync and older versions keep working: "Dinner #goa" is the words "Dinner" and the tag "goa".
 */
fun noteText(note: String): String = tagPattern.replace(note, "").replace(Regex(" {2,}"), " ").trim()

/** A note's words and tags, stored together: "Dinner #goa #friends". */
fun withTags(text: String, tags: List<String>): String =
    (listOf(text.trim()) + tags.distinct().map { "#$it" }).filter { it.isNotEmpty() }.joinToString(" ")

/** Every tag used in [items], most used first. */
fun List<TransactionItem>.allTags(): List<String> =
    flatMap { hashtags(it.note) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
