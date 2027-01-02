package com.leftovers.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach

class AccountRepository(
    private val accountDao: AccountDao,
    private val transferDao: TransferDao,
    private val transactionDao: TransactionDao,
    private val debtDao: DebtDao,
    /** The rates set for other currencies (code to "one unit in the app's currency"), for accounts with their own. */
    rates: Flow<Map<String, String>> = kotlinx.coroutines.flow.flowOf(emptyMap()),
) {
    val accounts: Flow<List<AccountWithBalance>> =
        combine(accountDao.observeWithBalance(), accountDao.observeNativeParts(), rates) { list, parts, rateMap ->
            val byId = parts.associateBy { it.accountId }
            list.map { a ->
                val code = a.currency ?: return@map a
                a.copy(nativeMinor = nativeBalance(a.openingNative, byId[a.id], rateMap[code]))
            }
        }.onEach { lastAccounts = it }

    /** The accounts as last loaded (Home shows them), for a page's first frame; empty before they are. */
    @Volatile
    var lastAccounts: List<AccountWithBalance> = emptyList()
        private set
    val transfers: Flow<List<Transfer>> = transferDao.observeAll()
    val repeatingTransfers: Flow<List<RepeatingTransfer>> = transferDao.observeRepeating()
    /** Corrections to balances (#104), newest first. */
    val corrections: Flow<List<BalanceCorrection>> = transferDao.observeCorrections()

    suspend fun saveCorrection(c: BalanceCorrection): Long = transferDao.upsertCorrection(c)
    suspend fun deleteCorrection(c: BalanceCorrection) = transferDao.deleteCorrection(c)

    suspend fun saveRepeating(r: RepeatingTransfer): Long = transferDao.upsertRepeating(r)
    suspend fun deleteRepeating(r: RepeatingTransfer) = transferDao.deleteRepeating(r)

    /**
     * Logs every repeating transfer whose day has come, catching up on months the app wasn't opened, as ordinary
     * transfers. One set to move [RepeatingTransfer.whole] moves what the From account holds then (nothing when
     * it's empty); one set for [RepeatingTransfer.once] goes away after its day, and one with an end after its last. Returns how many it logged.
     */
    suspend fun postDueTransfers(today: java.time.LocalDate = java.time.LocalDate.now()): Int {
        var logged = 0
        transferDao.getRepeating().forEach { r ->
            val due = r.dueDates(today)
            due.forEach { (month, date) ->
                val amount = if (r.whole) wholeOf(r.fromAccountId) ?: r.amountMinor else r.amountMinor
                if (amount > 0) {
                    transferDao.upsert(Transfer(fromAccountId = r.fromAccountId, toAccountId = r.toAccountId, amountMinor = amount, epochDay = date.toEpochDay(), note = r.note))
                    logged++
                }
                transferDao.setRepeatingPosted(r.id, month.toString())
            }
            if (r.once && due.isNotEmpty()) transferDao.deleteRepeating(r)
            // Past its last day (#97), every transfer up to it made: it's done; the transfers it made stay.
            else if ((due.lastOrNull()?.let { r.copy(lastPostedMonth = it.first.toString()) } ?: r).isOver) transferDao.deleteRepeating(r)
        }
        return logged
    }

    /** All an account holds now, for a transfer that moves all of it; null for one in its own currency. */
    private suspend fun wholeOf(accountId: Long): Long? =
        accountDao.observeWithBalance().first().firstOrNull { it.id == accountId }?.takeIf { it.currency == null }?.balanceMinor

    /** A new account goes at the end of the list. */
    suspend fun saveAccount(account: Account): Long = accountDao.upsert(
        if (account.id != 0L) account else account.copy(position = (accountDao.getAll().maxOfOrNull { it.position } ?: -1) + 1),
    )

    /** The accounts in [ids]' order, as the user arranged them (#47). */
    suspend fun reorder(ids: List<Long>) = ids.forEachIndexed { i, id -> accountDao.setPosition(id, i) }

    /** Deletes the account, or returns how many entries still use it (and deletes nothing). */
    /** What keeps an account from being deleted: its [entries] and its [transfers]. Nothing, once it's deleted. */
    data class InUse(val entries: Int, val transfers: Int) {
        val total: Int get() = entries + transfers
    }

    suspend fun deleteAccount(account: Account): InUse {
        val used = InUse(transactionDao.countForAccount(account.id), accountDao.transferCount(account.id))
        if (used.total == 0) {
            debtDao.unlinkAccount(account.id)
            accountDao.delete(account)
        }
        return used
    }

    /** What [moveEntries] moved, so it can be put back. */
    data class Moved(val transactions: List<Long>, val debts: List<Long>) {
        val size: Int get() = transactions.size + debts.size
        fun isEmpty() = size == 0
    }

    /** Re-files every entry of one account, lent and borrowed ones too, under another; returns what moved so it can be undone. */
    suspend fun moveEntries(fromId: Long, toId: Long): Moved {
        val moved = Moved(transactionDao.idsForAccount(fromId), debtDao.idsForAccount(fromId))
        setAccount(moved, toId)
        return moved
    }

    suspend fun setAccount(moved: Moved, accountId: Long) {
        // SQLite caps the number of query parameters, so update in batches.
        moved.transactions.chunked(500).forEach { transactionDao.setAccount(it, accountId) }
        moved.debts.chunked(500).forEach { debtDao.setAccount(it, accountId) }
    }

    suspend fun saveTransfer(transfer: Transfer) = transferDao.upsert(transfer)
    /** A new transfer, with its id. */
    suspend fun addTransfer(transfer: Transfer): Long = transferDao.insert(transfer)
    suspend fun deleteTransfer(transfer: Transfer) = transferDao.delete(transfer)
}

class SmsRepository(
    private val dao: SmsDao,
    private val transactionDao: TransactionDao,
    /** Subscriptions, so a bill the app logged by itself isn't suggested again when its SMS arrives; null in tests. */
    private val recurringDao: RecurringDao? = null,
) {
    companion object {
        /** How long a seen message is remembered; far longer than any email check looks back. */
        const val SEEN_DAYS = 30L
    }

    val suggestions: Flow<List<SmsSuggestion>> = dao.observeAll()

    /**
     * Stores a detected payment unless it's a repeat: the same message again, or the same amount already
     * suggested or logged around the same time (see [DuplicatePayments]). Returns whether it was added.
     */
    suspend fun add(suggestion: SmsSuggestion): Boolean = addReturningId(suggestion) != null

    /** As [add], with the new suggestion's id; null when it was a repeat and nothing was added. */
    suspend fun addReturningId(suggestion: SmsSuggestion): Long? {
        val hash = suggestion.body
        // Seen before, even if that suggestion was since added or dismissed: email checks look back two days.
        if (hash.isNotEmpty() && (dao.countWithBody(hash) > 0 || dao.seenCount(hash) > 0)) return null
        val from = suggestion.receivedAt - DuplicatePayments.WINDOW_MS
        val to = suggestion.receivedAt + DuplicatePayments.WINDOW_MS
        val logged = if (suggestion.isIncome) transactionDao.incomeAmountsBetween(from, to) else transactionDao.expenseAmountsBetween(from, to)
        val seen = dao.amountsBetween(from, to, suggestion.isIncome) + logged
        if (hash.isNotEmpty()) dao.markSeen(SeenMessage(hash, System.currentTimeMillis()))
        if (DuplicatePayments.isDuplicate(suggestion.amountMinor, suggestion.receivedAt, seen)) return null
        if (subscriptionAlreadyLogged(suggestion)) return null
        return dao.insert(suggestion)
    }

    /**
     * The SMS of a bill the app already logged as a subscription: an active one with this amount, logged within
     * three days, with its name as the note (as the app logs them).
     */
    private suspend fun subscriptionAlreadyLogged(s: SmsSuggestion): Boolean {
        val subs = recurringDao?.getActive().orEmpty()
            .filter { it.amountMinor == s.amountMinor && (it.type == TxType.INCOME) == s.isIncome }
        if (subs.isEmpty()) return false
        val names = subs.map { it.name.trim().lowercase() }.toSet()
        return transactionDao.getAll().any { t ->
            t.amountMinor == s.amountMinor && kotlin.math.abs(t.epochDay - s.epochDay) <= 3 && t.note.trim().lowercase() in names
        }
    }

    /** Forgets seen messages older than any email check looks back. */
    suspend fun forgetOldSeen() = dao.forgetSeenBefore(System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(SEEN_DAYS))

    suspend fun dismiss(id: Long) = dao.delete(id)

    /** A dismissed suggestion back as it was, for Undo (not through [add], which would see it as a repeat). */
    suspend fun putBack(suggestion: SmsSuggestion) { dao.insert(suggestion) }

    /** The account digits a detected payment's message named, if any. */
    suspend fun digitsFor(id: Long): String? = dao.digitsFor(id)

    /** The account a detected payment matched, if any. */
    suspend fun accountIdFor(id: Long): Long? = dao.accountIdFor(id)

    /** The currency a detected payment's amount is in, when it isn't the app's. */
    suspend fun currencyFor(id: Long): String? = dao.currencyFor(id)

    /** Whether a detected payment is money coming in. */
    suspend fun isIncome(id: Long): Boolean = dao.isIncome(id) == true

    suspend fun scrubRawBodies() = dao.scrubRawBodies()
}
