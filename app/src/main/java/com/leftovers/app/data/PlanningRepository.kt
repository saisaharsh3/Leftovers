package com.leftovers.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth

class PlanningRepository(
    private val database: AppDatabase,
    /** The rates set for other currencies (code to "one unit in the app's currency"), for goals priced in one (#101). */
    rates: Flow<Map<String, String>> = kotlinx.coroutines.flow.flowOf(emptyMap()),
) {
    private val recurringDao = database.recurringDao()
    private val goalDao = database.goalDao()
    private val transactionDao = database.transactionDao()
    private val debtDao = database.debtDao()

    val recurring: Flow<List<RecurringItem>> = recurringDao.observeAll().sharedLive()
    val goals: Flow<List<GoalWithSaved>> = kotlinx.coroutines.flow.combine(goalDao.observeAll(), rates) { list, r ->
        list.map { g -> g.currency?.let { g.copy(rate = r[it]) } ?: g }
    }.sharedLive()

    val debts: Flow<List<Debt>> = debtDao.observeAll().sharedLive()

    fun deposits(goalId: Long): Flow<List<GoalDeposit>> = goalDao.observeDeposits(goalId)
    val allDeposits: Flow<List<GoalDeposit>> = goalDao.observeAllDeposits()

    suspend fun saveRecurring(recurring: Recurring) = recurringDao.upsert(recurring)
    suspend fun deleteRecurring(recurring: Recurring) = recurringDao.delete(recurring)

    suspend fun saveGoal(goal: Goal) = goalDao.upsert(goal)
    suspend fun deleteGoal(goal: Goal) = goalDao.delete(goal)
    suspend fun saveDeposit(deposit: GoalDeposit) = goalDao.upsertDeposit(deposit)
    suspend fun deleteDeposit(deposit: GoalDeposit) = goalDao.deleteDeposit(deposit)

    suspend fun saveDebt(debt: Debt) = debtDao.upsert(debt)

    /**
     * A payment that pays [person] back, or them paying you: recorded against what's open with them (see [settleUp]),
     * never as income or spending. Returns how to take it back, for Undo: their entries as they were.
     */
    suspend fun recordPayback(person: String, amountMinor: Long, accountId: Long?, epochDay: Long): suspend () -> Unit =
        undoableFor(person) { settleUp(person, amountMinor, accountId, chosen = accountId != null, epochDay = epochDay) }

    /** Runs [change] on [person]'s entries and returns how to put them all back as they were, for Undo. */
    private suspend fun undoableFor(person: String, change: suspend () -> Unit): suspend () -> Unit {
        val key = person.trim().lowercase()
        val before = debtDao.getAll().filter { it.person.trim().lowercase() == key }
        change()
        return {
            database.withTransaction {
                val keep = before.map { it.id }.toSet()
                debtDao.getAll().filter { it.person.trim().lowercase() == key && it.id !in keep }.forEach { debtDao.delete(it) }
                before.forEach { debtDao.upsert(it) }
            }
        }
    }

    /** [settleUp], returning how to take it back, for Undo: tapped by mistake, it's all as it was (#109). */
    suspend fun settleUpUndoable(person: String, amountMinor: Long?, accountId: Long?, chosen: Boolean): suspend () -> Unit =
        undoableFor(person) { settleUp(person, amountMinor, accountId, chosen) }

    /** [settleEntry], returning how to take it back, for Undo. */
    suspend fun settleEntryUndoable(debt: Debt): suspend () -> Unit = undoableFor(debt.person) { settleEntry(debt) }

    /**
     * Settled with [d]'s person, but it wasn't really paid back (#109): the payment that settled it is taken back, so
     * its money goes back through its account, and what it settled is open again. Earlier part-payments stay, as they
     * were paid. Returns how to undo this, or null for entries settled before the day was kept (it can't tell which).
     */
    suspend fun reopen(d: Debt): (suspend () -> Unit)? {
        val day = d.settledOn ?: return null
        if (!d.settled) return null
        val key = d.person.trim().lowercase()
        return undoableFor(d.person) {
            database.withTransaction {
                val together = debtDao.getAll().filter { it.settled && it.settledOn == day && it.person.trim().lowercase() == key }
                // The payment made last settled it; one that evened out on its own has none.
                // Made in the same moment, the one saved later (a higher id) is the later one.
                val last = together.filter { it.repayment }.maxWithOrNull(compareBy({ it.createdAt }, { it.id }))
                last?.let { debtDao.delete(it) }
                together.filter { it.id != last?.id }.forEach { debtDao.upsert(it.copy(settled = false, settledOn = null)) }
            }
        }
    }
    /**
     * Takes [share]'s person off the bill it was split from, keeping the bill's total: their amount is shared out
     * evenly between you and the others who haven't paid ([spread]), or becomes yours. Your share is saved through
     * [saveBill], so a synced phone sees the change. Returns how to put it all back, for Undo.
     */
    suspend fun removeFromSplit(share: Debt, spread: Boolean, saveBill: suspend (Transaction) -> Unit): suspend () -> Unit {
        val billId = share.splitOf
        val bill = billId?.let { transactionDao.getById(it) }
        if (bill == null || share.repayment) {
            debtDao.delete(share)
            return { debtDao.upsert(share) }
        }
        val others = debtDao.getAll().filter { it.splitOf == billId && !it.repayment && !it.unpaid && it.id != share.id }
        val plan = SplitRemoval.plan(bill.amountMinor, share.amountMinor, others, spread)
        debtDao.delete(share)
        plan.shares.forEach { debtDao.upsert(it) }
        saveBill(bill.copy(amountMinor = plan.mineMinor))
        return {
            debtDao.upsert(share)
            others.forEach { debtDao.upsert(it) }
            saveBill(bill)
        }
    }

    suspend fun deleteDebt(debt: Debt) {
        debtDao.delete(debt)
        debt.photos.forEach { com.leftovers.app.util.ReceiptStore.delete(it) }
    }

    /** Deletes it but keeps its photos, for a delete that can be undone. */
    suspend fun forgetDebt(debt: Debt) = debtDao.delete(debt)
    /**
     * Records [amountMinor] paid back by or to [person], into or out of [accountId] (unless [chosen], the account of
     * their latest entry; none when their entries have none). Paying all of it settles them; paying more than is
     * owed counts as paying it all.
     */
    suspend fun settleUp(
        person: String,
        amountMinor: Long? = null,
        accountId: Long? = null,
        chosen: Boolean = false,
        epochDay: Long = LocalDate.now().toEpochDay(),
    ) {
        database.withTransaction {
            val open = debtDao.openFor(person)
            val net = open.sumOf { it.amountMinor }
            if (net == 0L) {
                debtDao.settle(person, epochDay)
                return@withTransaction
            }
            val paid = (amountMinor ?: kotlin.math.abs(net)).coerceIn(1, kotlin.math.abs(net))
            // Paying a bill logged as not paid yet (or income coming in): marked so, it's settling, not lending.
            // Not for what a friend paid for you: that's paid back, like a loan.
            val forUnpaid = open.filter { !it.repayment }.all { it.unpaid && !it.paidFor }
            debtDao.upsert(
                Debt(
                    person = open.first().person.trim(),
                    amountMinor = if (net > 0) -paid else paid,
                    // A bill paid, or income that came in, rather than money handed back.
                    note = if (forUnpaid) (if (net > 0) "Received" else "Paid") else "Paid back",
                    epochDay = epochDay,
                    accountId = if (chosen) accountId else open.firstNotNullOfOrNull { it.accountId },
                    repayment = true,
                    unpaid = forUnpaid,
                ),
            )
            if (paid == kotlin.math.abs(net)) debtDao.settle(person, epochDay)
        }
    }

    /**
     * One entry paid back in full, apart from the rest with that person: it's settled, and the money moves back
     * the other way through its account, as a settled repayment so it doesn't count again.
     */
    suspend fun settleEntry(debt: Debt, epochDay: Long = LocalDate.now().toEpochDay()) {
        database.withTransaction {
            debtDao.upsert(debt.copy(settled = true, settledOn = epochDay))
            debtDao.upsert(
                Debt(
                    person = debt.person.trim(),
                    amountMinor = -debt.amountMinor,
                    note = "Paid back",
                    epochDay = epochDay,
                    accountId = debt.accountId,
                    repayment = true,
                    settled = true,
                    settledOn = epochDay,
                ),
            )
        }
    }

    /**
     * Whether [item] is [r]'s charge for [date], logged some other way: the same kind, about the amount (a salary
     * or a bill isn't always exactly the same), within a week of it, and in its category or with its name in the
     * note. Then the subscription isn't logged again. Paid on the 1st instead of the 29th still counts.
     */
    internal fun alreadyLogged(item: TransactionItem, r: Recurring, amount: Long, date: LocalDate): Boolean =
        item.type == r.type && SubscriptionMatch.closeAmount(item.amountMinor, amount) &&
            kotlin.math.abs(item.epochDay - date.toEpochDay()) <= (if (r.byDays) minOf(7, (r.everyDays - 1) / 2) else 7) &&
            (item.categoryId == r.categoryId || (r.name.isNotBlank() && item.note.contains(r.name.trim(), ignoreCase = true)))

    /** Marks [r]'s charge on [charge] paid with an entry for what was really paid, and when (#64). */
    suspend fun payRecurring(r: Recurring, charge: LocalDate, amountMinor: Long, epochDay: Long, accountId: Long?): Long {
        var id = 0L
        database.withTransaction {
            id = transactionDao.upsert(
                Transaction(amountMinor = amountMinor, type = r.type, categoryId = r.categoryId, epochDay = epochDay, note = r.name, accountId = accountId ?: r.accountId),
            )
            recurringDao.setLastPosted(r.id, r.marker(charge))
        }
        return id
    }

    /** A scheduled one-off (#68) added now instead of on its day; returns the entry's id. */
    suspend fun addScheduledNow(r: Recurring, today: LocalDate = LocalDate.now()): Long {
        var id = 0L
        database.withTransaction {
            id = transactionDao.upsert(
                Transaction(amountMinor = r.amountMinor, type = r.type, categoryId = r.categoryId, epochDay = today.toEpochDay(), note = r.name, accountId = r.accountId),
            )
            recurringDao.delete(r)
        }
        return id
    }

    /**
     * [r]'s next charge paid before its day (#85), on [epochDay]: logged now, and that charge counts as done, so it isn't
     * logged again on its day or set aside from the budget. With [moveTo], it's due from the day it was paid from now
     * on: that day of the month, or every so many days counted from it. Returns the Undo.
     */
    suspend fun payRecurringEarly(r: Recurring, amountMinor: Long, epochDay: Long, accountId: Long?, moveTo: Int?): suspend () -> Unit {
        val charge = r.nextChargeDate()
        val id = payRecurring(r, charge, amountMinor, epochDay, accountId)
        val paid = LocalDate.ofEpochDay(epochDay)
        val moved = when {
            moveTo == null -> null
            r.byDays -> if (paid != charge) r.copy(startMonth = YearMonth.from(paid).toString(), dayOfMonth = paid.dayOfMonth, lastPostedMonth = paid.toString()) else null
            moveTo != r.dayOfMonth -> r.copy(dayOfMonth = moveTo, lastPostedMonth = r.marker(charge))
            else -> null
        }
        moved?.let { saveRecurring(it) }
        return {
            unpayRecurring(r, id)
            if (moved != null) saveRecurring(r)
        }
    }

    /** Skips [r]'s charge on [charge]: nothing logged, and it's no longer due. */
    suspend fun skipRecurring(r: Recurring, charge: LocalDate) = recurringDao.setLastPosted(r.id, r.marker(charge))

    /** Undoes [payRecurring] or [skipRecurring]: that month is due again, and its entry (if any) goes. */
    suspend fun unpayRecurring(r: Recurring, entryId: Long?) {
        database.withTransaction {
            entryId?.let { id -> transactionDao.getById(id)?.let { transactionDao.delete(it) } }
            recurringDao.setLastPosted(r.id, r.lastPostedMonth)
        }
    }

    /** Everything with [person] paid back in full. */
    suspend fun settle(person: String) = settleUp(person)

    /** Removes every lent or borrowed entry, with its photos. */
    suspend fun deleteAllDebts() {
        val all = debtDao.getAll()
        debtDao.deleteAll()
        all.flatMap { it.photos }.forEach { com.leftovers.app.util.ReceiptStore.delete(it) }
    }

    /**
     * Logs every recurring charge whose date has arrived but hasn't been recorded yet,
     * catching up on months the app wasn't opened. Returns the transactions it created.
     */
    suspend fun postDueRecurring(accountId: Long?, today: LocalDate = LocalDate.now()): List<Transaction> {
        val posted = mutableListOf<Transaction>()
        // Interest is worked out on each account's balance as it is when it's logged (#32).
        val balances = database.accountDao().observeWithBalance().first().associate { it.id to it.balanceMinor }.toMutableMap()
        database.withTransaction {
            // Entries already there, to see whether a bill was logged some other way first.
            val existing = transactionDao.getAll().toMutableList()
            // Past its last day with nothing left to log (#97): switched off, its entries kept. Ones marked paid by
            // hand too, once their last charge is paid.
            recurringDao.getActive().filter { it.isOver }.forEach { recurringDao.upsert(it.copy(active = false)) }
            // Marked paid by hand (#64): they wait on Home as due instead.
            recurringDao.getActive().filterNot { it.manual }.forEach { r ->
                var lastPosted: LocalDate? = null
                // Every charge whose day has come and isn't logged yet: by the month (a yearly bill only in its month),
                // or every so many days (#89), however many fell while the app wasn't opened.
                for (date in r.unloggedUntil(today)) {
                    val into = r.accountId ?: accountId
                    val amount = r.interestOn(into?.let { balances[it] } ?: 0L) ?: r.amountMinor
                    if (amount <= 0) {
                        // No balance, no interest this time.
                        lastPosted = date
                        continue
                    }
                    // Already logged by hand, or from its SMS or email, around its date: that's this one. Every so
                    // many days, within half the gap, so one entry can't stand for two charges.
                    if (existing.any { alreadyLogged(it, r, amount, date) }) {
                        lastPosted = date
                        continue
                    }
                    into?.let { balances[it] = (balances[it] ?: 0L) + amount }
                    val tx = Transaction(
                        amountMinor = amount,
                        type = r.type,
                        categoryId = r.categoryId,
                        epochDay = date.toEpochDay(),
                        note = r.name,
                        accountId = r.accountId ?: accountId,
                    )
                    transactionDao.upsert(tx)
                    posted += tx
                    lastPosted = date
                }
                // A one-off that's been added (or was logged some other way) has done its job.
                if (r.once && lastPosted != null) recurringDao.delete(r)
                else lastPosted?.let { recurringDao.setLastPosted(r.id, r.marker(it)) }
                // Its last charge just logged: it's done.
                val after = lastPosted?.let { r.copy(lastPostedMonth = r.marker(it)) } ?: r
                if (!r.once && after.isOver) recurringDao.upsert(after.copy(active = false))
            }
        }
        return posted
    }
}

/** Expense subscriptions that will still be charged later in [month]. */
/** Subscriptions still to be charged from [today] up to [end], the last day of the budget month (#34). */
fun List<RecurringItem>.pendingExpenses(cycle: BudgetCycle, today: java.time.LocalDate = java.time.LocalDate.now()): Long =
    if (cycle.start.dayOfMonth == 1) pendingExpenses(cycle.month)
    else filter { it.type == TxType.EXPENSE && it.active }.sumOf { r ->
        // Each charge from today to the end that isn't logged yet: once a month, or every so many days (#89).
        r.toRecurring().pendingBetween(today, cycle.end).size * r.amountMinor
    }

fun List<RecurringItem>.pendingExpenses(month: YearMonth): Long =
    filter { it.type == TxType.EXPENSE }.sumOf { it.toRecurring().pendingIn(month) * it.amountMinor }
