package com.leftovers.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Money lent to or borrowed from someone, or paid back. Kept apart from spending, so it never touches the
 * budget, but it moves [accountId]'s balance: lending takes the money out, borrowing puts it in, and a
 * [repayment] moves it the other way. Settling records what's left as a repayment, so it all evens out.
 */
@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    /** Positive when they owe you, negative when you owe them. */
    val amountMinor: Long,
    val note: String = "",
    val epochDay: Long = LocalDate.now().toEpochDay(),
    val settled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Photos of bills, chats or receipts in the app's private files, one path per line. */
    val receiptPath: String? = null,
    /** The account the money left or came into; null for entries made before accounts were tracked here. */
    val accountId: Long? = null,
    /** Money paid back, all or part of what was owed; its sign is the opposite of what it pays off. */
    val repayment: Boolean = false,
    /** A share of a bill split with people: the expense it was split from, which is your share (#36). */
    val splitOf: Long? = null,
    /**
     * An amount not known yet, kept as a reminder (#36): 1 when they'll owe you, -1 when you'll owe them, with
     * [amountMinor] 0 until it's filled in; 0 for everything else.
     */
    val pending: Int = 0,
    /** The day it was paid back, for entries settled from v27 on; null before then, or while it's open. */
    val settledOn: Long? = null,
    /** Came from, or was sent to, a friend's Leftovers: the id they both know it by, so it's never added twice. */
    val sharedId: String? = null,
    /**
     * Owed for an entry that isn't paid yet ([splitOf] is the entry): a bill to pay later (negative, you owe them) or
     * income still to come in (positive, they owe you). Neither touches an account until it's settled into one.
     */
    @androidx.room.ColumnInfo(defaultValue = "0") val unpaid: Boolean = false,
    /**
     * With [unpaid], for spending: they paid for the entry for you, like a friend buying you lunch, instead of it
     * being a bill still to pay. The money works the same: it comes off what they owe you, or you owe it to them.
     * Only what it's called changes.
     */
    @androidx.room.ColumnInfo(defaultValue = "0") val paidFor: Boolean = false,
) {
    val photos: List<String> get() = receiptPath?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    /** Its amount isn't known yet: it counts nowhere until it's filled in. */
    val isPending: Boolean get() = pending != 0 && amountMinor == 0L

    /** Money lent (they owe you), rather than borrowed; a pending entry says which way it will go. */
    val theyOwe: Boolean get() = if (isPending) pending > 0 else amountMinor > 0
}

/** Joins photo paths for [Debt.receiptPath]; null when there are none. */
fun photosToPath(photos: List<String>): String? = photos.filter { it.isNotBlank() }.joinToString("\n").ifEmpty { null }

/** At most this many photos on one entry. */
const val MAX_DEBT_PHOTOS = 6

/** Everything still open with one person; [netMinor] is positive when they owe you. */
data class PersonBalance(val person: String, val netMinor: Long, val entries: List<Debt>) {
    /** Nothing owed yet, only entries whose amount isn't known (#36). */
    val pendingOnly: Boolean get() = netMinor == 0L && entries.any { it.isPending }

    /** Worth showing: something is owed, or an amount is still to come. */
    val open: Boolean get() = netMinor != 0L || entries.any { it.isPending }
}

/**
 * One settle-up (#109): everything with [person] settled on [day], oldest first, with each part paid back along the
 * way. [day] is null for entries settled before the day was kept.
 */
data class SettledUp(val person: String, val day: Long?, val entries: List<Debt>) {
    /** What was paid back: positive when they paid you, negative when you paid them; 0 when it evened out. */
    val paidMinor: Long get() = -entries.filter { it.repayment }.sumOf { it.amountMinor }

    /** The payment that settled it, taken back by Reopen. */
    val last: Debt? get() = entries.filter { it.repayment }.maxWithOrNull(compareBy({ it.createdAt }, { it.id }))
}

/** Everything settled together with [d], [d] too: its settle-up, or nothing while it's open. */
fun List<Debt>.settledWith(d: Debt): List<Debt> =
    if (!d.settled || d.settledOn == null) emptyList()
    else filter { it.settled && it.settledOn == d.settledOn && it.person.trim().equals(d.person.trim(), ignoreCase = true) }

/** Settled entries as settle-ups, newest first. */
fun List<Debt>.settledUps(): List<SettledUp> =
    filter { it.settled && !it.isPending }
        .groupBy { it.person.trim().lowercase() to it.settledOn }
        .map { (k, list) -> SettledUp(list.first().person.trim(), k.second, list.sortedWith(compareBy({ it.epochDay }, { it.createdAt }))) }
        .sortedWith(compareByDescending<SettledUp> { it.day ?: Long.MIN_VALUE }.thenByDescending { s -> s.entries.maxOf { it.createdAt } })

/** Open entries grouped by person (names match ignoring case), largest balance first. */
fun List<Debt>.openBalances(): List<PersonBalance> =
    filter { !it.settled }
        .groupBy { it.person.trim().lowercase() }
        .map { (_, list) ->
            val newest = list.sortedByDescending { it.createdAt }
            PersonBalance(newest.first().person.trim(), list.sumOf { it.amountMinor }, newest)
        }
        .sortedByDescending { kotlin.math.abs(it.netMinor) }

/**
 * Money that really changed hands with someone, for Activity and Home's Recent: lent, borrowed, or paid back either
 * way. Not a share of a split bill (that bill is the entry), a bill or income that isn't paid yet, or an amount not
 * known yet. Like a transfer, it's never spending or income.
 */
val Debt.movedMoney: Boolean get() = splitOf == null && !unpaid && !isPending && amountMinor != 0L

/** It came to you (borrowing, or them paying you back), rather than leaving you (lending, or you paying back). */
val Debt.cameIn: Boolean get() = amountMinor < 0

/** What an entry owed for something not paid yet is: "Paid for you", "Not paid yet" or "Not received yet". */
val Debt.unpaidLabel: String
    get() = when {
        paidFor -> "Paid for you"
        amountMinor < 0 -> "Not paid yet"
        else -> "Not received yet"
    }

/** How an entry not paid yet says who it's with: "paid by Arjun", "to pay Bike shop" or "Client to pay". */
val Debt.unpaidWith: String
    get() = when {
        paidFor -> "paid by ${person.trim()}"
        amountMinor < 0 -> "to pay ${person.trim()}"
        else -> "${person.trim()} to pay"
    }

/** [Debt.unpaidLabel] and [Debt.unpaidWith], for screens that don't import them. */
fun unpaidLabelOf(d: Debt): String = d.unpaidLabel
fun unpaidWithOf(d: Debt): String = d.unpaidWith

/** "Lent to Ravi", "Borrowed from Ravi", "Ravi paid you back", "Paid Ravi back". */
val Debt.movedTitle: String
    get() {
        val who = person.trim()
        return when {
            repayment && cameIn -> "$who paid you back"
            repayment -> "Paid $who back"
            cameIn -> "Borrowed from $who"
            else -> "Lent to $who"
        }
    }

/**
 * The ones that [movedMoney], newest first: by day, then when they were added. Paying someone whose only entries are
 * bills (or income) not paid yet is paying that bill, which its entry already shows, so it's left out too; older
 * versions didn't mark such payments as [Debt.unpaid].
 */
fun List<Debt>.moves(): List<Debt> {
    val billsOnly = filter { !it.repayment }.groupBy { it.person.trim().lowercase() }.filterValues { l -> l.all { it.unpaid } }.keys
    return filter { it.movedMoney && !(it.repayment && it.person.trim().lowercase() in billsOnly) }
        .sortedWith(compareByDescending<Debt> { it.epochDay }.thenByDescending { it.createdAt })
}
