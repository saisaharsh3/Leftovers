package com.leftovers.app.data

import com.leftovers.app.util.ReceiptStore
import com.leftovers.app.util.SyncRemoved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import java.time.YearMonth

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val recurringDao: RecurringDao,
    private val deletedDao: DeletedDao,
    /** Entries deleted or changed here, for Sync between devices; null in tests. */
    private val removed: SyncRemoved? = null,
    /**
     * The budget plan, for an envelope (#42): expenses it doesn't cover are marked out of the budget, so every
     * figure that follows the budget (Safe to spend, the bars, alerts, widgets) leaves them out.
     */
    private val plan: Flow<BudgetPlan> = kotlinx.coroutines.flow.flowOf(BudgetPlan()),
    /** For entries not paid yet: what's owed for one goes with it. */
    private val debtDao: DebtDao? = null,
) {
    val categories: Flow<List<Category>> = categoryDao.observeAll()
    val allTransactions: Flow<List<TransactionItem>> =
        kotlinx.coroutines.flow.combine(transactionDao.observeAll(), plan) { items, p -> scoped(items, p) }.sharedLive()

    private fun scoped(items: List<TransactionItem>, p: BudgetPlan): List<TransactionItem> = envelopeScoped(items, p)

    fun transactionsIn(month: YearMonth): Flow<List<TransactionItem>> =
        transactionDao.observeRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun getAllTransactions(): List<TransactionItem> = scoped(transactionDao.getAll(), plan.first())
    suspend fun getTransaction(id: Long): Transaction? = transactionDao.getById(id)
    /** Saves an entry. One coming back (Undo) is taken out of Deleted entries. */
    /** Returns the entry's id. */
    suspend fun saveTransaction(transaction: Transaction): Long {
        if (transaction.id != 0L && removed != null) {
            // An edit that changes the day, amount, kind or note replaces the old entry on synced phones.
            transactionDao.getById(transaction.id)?.takeUnless { it.sameEntry(transaction) }?.let(removed::add)
        }
        removed?.forget(transaction)
        val newId = transactionDao.upsert(transaction)
        if (transaction.id != 0L) deletedDao.delete(listOf(transaction.id))
        return if (transaction.id != 0L) transaction.id else newId
    }

    /** Puts these entries in a bag, or takes them out of theirs with null (#102). */
    suspend fun setBag(ids: List<Long>, bag: String?) = ids.chunked(400).forEach { transactionDao.setBag(it, bag) }

    /**
     * Gives a group a new name (#102), or joins it to one already there by that name. Returns how to undo it:
     * its own entries go back to the old name, so a group joined to another comes apart again.
     */
    suspend fun renameBag(from: String, to: String): suspend () -> Unit {
        val ids = transactionDao.idsInBag(from)
        setBag(ids, to)
        return { setBag(ids, from) }
    }

    /** New entries in bulk, like a CSV import. */
    suspend fun addTransactions(transactions: List<Transaction>) = transactionDao.upsertAll(transactions)

    /** Takes an entry back at once, with no copy in Deleted entries: for undoing a mis-tap straight away. */
    suspend fun removeTransaction(transaction: Transaction) {
        removed?.add(transaction)
        transactionDao.delete(transaction)
        debtDao?.deleteUnpaidFor(transaction.id)
    }

    /** Deletes an entry, keeping a copy in Deleted entries (with its receipt photo) so it can be restored. */
    suspend fun deleteTransaction(transaction: Transaction) {
        deletedDao.upsert(DeletedTransaction.from(transaction))
        removed?.add(transaction)
        transactionDao.delete(transaction)
        debtDao?.deleteUnpaidFor(transaction.id)
    }

    val deleted: Flow<List<DeletedItem>> = deletedDao.observeAll()
    val deletedCount: Flow<Int> = deletedDao.count()

    /** Puts deleted entries back. If an entry's category was removed since, it goes to "Other". */
    suspend fun restoreDeleted(ids: List<Long>) {
        val entries = deletedDao.getByIds(ids)
        if (entries.isEmpty()) return
        val categories = categoryDao.observeAll().first()
        entries.forEach { e ->
            val categoryId = if (categories.any { it.id == e.categoryId }) e.categoryId else {
                val sameType = categories.filter { it.type == e.type }
                (sameType.firstOrNull { it.name.equals("Other", ignoreCase = true) } ?: sameType.firstOrNull() ?: return@forEach).id
            }
            transactionDao.upsert(e.toTransaction().copy(categoryId = categoryId))
            removed?.forget(e.toTransaction())
        }
        deletedDao.delete(entries.map { it.id })
    }

    /** Removes deleted entries for good, with their receipt photos. */
    suspend fun deleteForever(ids: List<Long>) {
        val entries = deletedDao.getByIds(ids)
        deletedDao.delete(entries.map { it.id })
        entries.forEach { ReceiptStore.delete(it.receiptPath) }
    }

    /** Clears entries deleted more than [keepDays] days ago; 0 keeps them forever. */
    suspend fun purgeDeleted(keepDays: Int, now: Long = System.currentTimeMillis()) {
        if (keepDays <= 0) return
        deleteForever(deletedDao.olderThan(now - TimeUnit.DAYS.toMillis(keepDays.toLong())).map { it.id })
    }

    suspend fun expenseTotal(month: YearMonth): Long =
        transactionDao.expenseTotal(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun expenseTotal(month: YearMonth, categoryId: Long): Long =
        transactionDao.expenseTotalForCategory(categoryId, month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun getCategory(id: Long): Category? = categoryDao.getById(id)
    /** A new category goes to the end of the user's order. */
    suspend fun saveCategory(category: Category) =
        categoryDao.upsert(if (category.id != 0L) category else category.copy(position = categoryDao.maxPosition() + 1))

    /** Adds [category] at the end of the user's order and returns its id. */
    suspend fun addCategory(category: Category): Long = categoryDao.insert(category.copy(id = 0, position = categoryDao.maxPosition() + 1))

    /** The user's own order (#93), first to last. */
    suspend fun reorderCategories(ids: List<Long>) = ids.forEachIndexed { i, id -> categoryDao.setPosition(id, i) }
    suspend fun setCategoryBudget(id: Long, budgetMinor: Long?) = categoryDao.setBudget(id, budgetMinor)

    /** Deletes the category, or returns how many entries still use it (and deletes nothing). */
    suspend fun deleteCategory(category: Category): Int {
        val used = transactionDao.countForCategory(category.id) + recurringDao.countForCategory(category.id)
        if (used == 0) categoryDao.delete(category)
        return used
    }

    suspend fun deleteAllData() {
        deleteForever(deletedDao.getAll().map { it.id })
        transactionDao.deleteAll()
        categoryDao.clearBudgets()
        removed?.clear()
    }

    private fun Transaction.sameEntry(other: Transaction) =
        epochDay == other.epochDay && amountMinor == other.amountMinor && type == other.type && SyncRemoved.key(note) == SyncRemoved.key(other.note)
}
