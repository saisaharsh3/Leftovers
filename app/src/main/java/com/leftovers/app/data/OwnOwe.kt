package com.leftovers.app.data

/**
 * Everything you own and everything you owe, in one place: accounts by what they hold, and people (or a shop, or a
 * client) by which way the money's owed. A card or loan is owed by what's left to pay; any other account is owned,
 * even when it's run below zero. Net worth is what you own less what you owe.
 */
data class OwnOwe(
    val own: List<Line>,
    val owe: List<Line>,
) {
    /** One row: an account (with [accountId]) or a person ([person]); [amountMinor] is always shown as a size, owned or owed. */
    data class Line(val name: String, val amountMinor: Long, val accountId: Long? = null, val person: String? = null, val kind: String = AccountKind.CASH)

    val ownMinor: Long get() = own.sumOf { it.amountMinor }
    val oweMinor: Long get() = owe.sumOf { it.amountMinor }
    val netWorthMinor: Long get() = ownMinor - oweMinor
}

/** Builds [OwnOwe] from every account (counted in Home's total or not) and the open balances in Money owed. */
fun ownAndOwe(accounts: List<AccountWithBalance>, people: List<PersonBalance>): OwnOwe {
    val (owing, owning) = accounts.partition { AccountKind.owes(it.kind) }
    val open = people.filter { it.netMinor != 0L }
    return OwnOwe(
        own = owning.map { OwnOwe.Line(it.name, it.balanceMinor, accountId = it.id, kind = it.kind) } +
            open.filter { it.netMinor > 0 }.map { OwnOwe.Line(it.person, it.netMinor, person = it.person) },
        owe = owing.map { OwnOwe.Line(it.name, -it.balanceMinor, accountId = it.id, kind = it.kind) } +
            open.filter { it.netMinor < 0 }.map { OwnOwe.Line(it.person, -it.netMinor, person = it.person) },
    )
}

/**
 * The opening balance to save for a new or changed account: a card or loan is entered as what's owed on it (a
 * positive amount), kept as a balance below zero, so spending on the card adds to it and paying it off clears it.
 */
fun openingFor(kind: String, typedMinor: Long): Long = if (AccountKind.owes(kind)) -typedMinor else typedMinor

/** What the account editor shows as the starting amount: what's owed for a card or loan, else the balance. */
fun typedOpening(kind: String, openingMinor: Long): Long = if (AccountKind.owes(kind)) -openingMinor else openingMinor

/**
 * What's owed for an entry not paid yet ([entryId]): the whole of a bill to [party] (you owe them) or of income from
 * them (they owe you), with no account until it's settled. Changing the entry keeps [was]'s id and whether it's settled.
 */
fun unpaidFor(type: TxType, wholeMinor: Long, party: String, note: String, epochDay: Long, entryId: Long, was: Debt? = null, paidFor: Boolean = false): Debt {
    val owed = if (type == TxType.EXPENSE) -wholeMinor else wholeMinor
    // Paid for you by someone: only for spending.
    val by = paidFor && type == TxType.EXPENSE
    return was?.copy(person = party, amountMinor = owed, note = note, epochDay = epochDay, accountId = null, paidFor = by)
        ?: Debt(person = party, amountMinor = owed, note = note, epochDay = epochDay, splitOf = entryId, unpaid = true, paidFor = by)
}

/**
 * What's still to pay on bills logged as not paid yet. They count as spent, but no account has paid them, so the
 * balance Safe to spend is capped by still holds that money: it's taken off, or the bill would lift today's limit.
 */
fun List<Debt>.billsToPay(): Long =
    openBalances().filter { b -> b.netMinor < 0 && b.entries.any { it.unpaid } }.sumOf { -it.netMinor }

/**
 * Of what friends paid for you today, the part that came off what they owed you: spent today, but it never left an
 * account and never will. Safe to spend counts today's spending back into what the accounts held this morning, so
 * this is taken off again. What you owe them back is in [billsToPay] instead.
 */
fun List<Debt>.paidForToday(today: Long = java.time.LocalDate.now().toEpochDay()): Long =
    openBalances().sumOf { b ->
        val paid = b.entries.filter { it.unpaid && it.paidFor && !it.repayment && it.epochDay == today }.sumOf { -it.amountMinor }
        if (paid <= 0) 0L else minOf(paid, maxOf(0L, b.netMinor + paid))
    }

/** What Safe to spend keeps out of the accounts' money: [billsToPay], and [paidForToday]. */
fun List<Debt>.heldBack(today: Long = java.time.LocalDate.now().toEpochDay()): Long = billsToPay() + paidForToday(today)
