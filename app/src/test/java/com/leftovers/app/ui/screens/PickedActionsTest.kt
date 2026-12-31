package com.leftovers.app.ui.screens

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.leftovers.app.data.Account
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.AppDatabase
import com.leftovers.app.data.Category
import com.leftovers.app.data.Debt
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.Transaction
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.totalOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What can be done to picked entries (#102), and which of them it's done to. */
class PickedRulesTest {
    private fun item(id: Long, type: TxType = TxType.EXPENSE, account: Long? = 1, splitOf: Long? = null) =
        TransactionItem(id, 100, type, 1, 20_000, "", 0, "Food", "utensils", 0, account, null, splitOf = splitOf)

    @Test fun aBillsPartsGoAlongButArentRowsToPick() {
        val shown = listOf(item(1), item(2, splitOf = 1), item(3))
        assertEquals(listOf(1L, 2L), pickedWithParts(shown, setOf(1)).map { it.id })
        assertEquals(listOf(1L, 3L), pickableRows(shown))
        // A part whose bill isn't on screen is a row of its own.
        assertEquals(listOf(2L), pickableRows(listOf(item(2, splitOf = 1))))
    }

    @Test fun onlyEntriesInTheAppsCurrencyWithAnAccountMove() {
        val items = listOf(item(1, account = 1), item(2, account = 9), item(3, account = null))
        assertEquals(listOf(1L), movableEntries(items, otherCurrencyAccounts = setOf(9)).map { it.id })
    }

    @Test fun categoriesChangeOnlyForOneKind() {
        assertEquals(TxType.EXPENSE, sharedType(listOf(item(1), item(2))))
        assertNull(sharedType(listOf(item(1), item(2, TxType.INCOME))))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PickedChangesTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var planning: PlanningRepository
    private lateinit var accounts: AccountRepository
    private lateinit var changes: PickedChanges

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao())
        planning = PlanningRepository(db)
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao())
        changes = PickedChanges(repo, planning)
        db.categoryDao().upsert(Category(1, "Food", "utensils", 0, TxType.EXPENSE, null))
        db.categoryDao().upsert(Category(2, "Travel", "plane", 0, TxType.EXPENSE, null))
        db.accountDao().upsert(Account(1, "Cash", "wallet", 0, 10_000_00, 0, null))
        db.accountDao().upsert(Account(2, "Bank", "landmark", 0, 50_000_00, 0, null))
        // Lunch ₹450 and taxi ₹320 from Cash; a ₹1,200 dinner split with Arjun (₹600 his), and ₹200 of it drinks.
        repo.saveTransaction(Transaction(1, 450_00, TxType.EXPENSE, 1, 20_000, "Lunch", accountId = 1))
        repo.saveTransaction(Transaction(2, 320_00, TxType.EXPENSE, 2, 20_001, "Taxi", accountId = 1))
        repo.saveTransaction(Transaction(3, 400_00, TxType.EXPENSE, 1, 20_002, "Dinner", accountId = 1))
        repo.saveTransaction(Transaction(4, 200_00, TxType.EXPENSE, 2, 20_002, "Drinks", accountId = 1, splitOf = 3))
        planning.saveDebt(Debt(person = "Arjun", amountMinor = 600_00, epochDay = 20_002, accountId = 1, splitOf = 3))
    }

    @After fun tearDown() = db.close()

    private suspend fun all() = repo.getAllTransactions()
    // Straight from the database: the app's shared list keeps its last value a moment after a change.
    private suspend fun debts() = db.debtDao().observeAll().first()
    private suspend fun cash() = accounts.accounts.first().first { it.id == 1L }.balanceMinor
    private suspend fun bank() = accounts.accounts.first().first { it.id == 2L }.balanceMinor

    @Test fun deletingABillTakesItsPartsAndSharesAndUndoBringsAllBack() = runBlocking {
        // Cash: 10,000 − 450 − 320 − 400 − 200 − 600 (paid for Arjun) = 8,030.
        assertEquals(8_030_00L, cash())
        val spentBefore = all().totalOf(TxType.EXPENSE)
        val picked = pickedWithParts(all(), setOf(2, 3))
        val undo = changes.delete(picked)
        assertEquals(listOf(1L), all().map { it.id })
        assertTrue(debts().isEmpty())
        assertEquals(10_000_00L - 450_00, cash())
        undo()
        assertEquals(setOf(1L, 2L, 3L, 4L), all().map { it.id }.toSet())
        assertEquals(spentBefore, all().totalOf(TxType.EXPENSE))
        assertEquals(listOf(600_00L), debts().map { it.amountMinor })
        assertEquals(8_030_00L, cash())
    }

    @Test fun pickedLoansAreDeletedWithTheEntriesAndUndoBringsThemBack() = runBlocking {
        // ₹1,000 lent to Ravi from Cash, ₹300 of it paid back: Cash 8,030 − 1,000 + 300 = 7,330.
        planning.saveDebt(Debt(person = "Ravi", amountMinor = 1_000_00, epochDay = 20_003, accountId = 1, receiptPath = "photo.jpg"))
        planning.saveDebt(Debt(person = "Ravi", amountMinor = -300_00, epochDay = 20_004, accountId = 1, repayment = true))
        assertEquals(7_330_00L, cash())
        val ravi = debts().filter { it.person == "Ravi" }
        val undo = changes.delete(pickedWithParts(all(), setOf(1)), ravi)
        // The lunch and both of Ravi's go; Arjun's share of the dinner stays.
        assertEquals(8_030_00L + 450_00, cash())
        assertEquals(listOf("Arjun"), debts().map { it.person })
        undo()
        assertEquals(7_330_00L, cash())
        assertEquals(setOf(1_000_00L, -300_00L), debts().filter { it.person == "Ravi" }.map { it.amountMinor }.toSet())
        assertEquals("photo.jpg", debts().first { it.amountMinor == 1_000_00L }.receiptPath)
    }

    @Test fun movingToAnotherAccountMovesTheMoneyAndUndoMovesItBack() = runBlocking {
        val picked = movableEntries(pickedWithParts(all(), setOf(1, 3)), emptySet())
        val undo = changes.change(picked) { it.copy(accountId = 2) }
        // 450 + 400 + 200 now from Bank; Cash keeps the taxi and Arjun's ₹600.
        assertEquals(10_000_00L - 320_00 - 600_00, cash())
        assertEquals(50_000_00L - 1_050_00, bank())
        undo()
        assertEquals(8_030_00L, cash())
        assertEquals(50_000_00L, bank())
    }

    @Test fun anewDateMovesTheBillWithItsParts() = runBlocking {
        val undo = changes.change(pickedWithParts(all(), setOf(3))) { it.copy(epochDay = 20_010) }
        assertEquals(listOf(20_010L, 20_010L), all().filter { it.id in setOf(3L, 4L) }.map { it.epochDay })
        assertEquals(20_000L, all().first { it.id == 1L }.epochDay)
        undo()
        assertEquals(listOf(20_002L, 20_002L), all().filter { it.id in setOf(3L, 4L) }.map { it.epochDay })
    }

    @Test fun aNewCategoryLeavesTheBillsPartsTheirOwn() = runBlocking {
        val rows = all().filter { it.id in setOf(1L, 3L) }
        val undo = changes.change(rows) { it.copy(categoryId = 2) }
        assertEquals(mapOf(1L to 2L, 2L to 2L, 3L to 2L, 4L to 2L), all().associate { it.id to it.categoryId })
        val spent = all().totalOf(TxType.EXPENSE)
        assertEquals(1_370_00L, spent) // the total doesn't change, only where it's counted
        undo()
        assertEquals(mapOf(1L to 1L, 2L to 2L, 3L to 1L, 4L to 2L), all().associate { it.id to it.categoryId })
    }

    @Test fun groupingAndUndo() = runBlocking {
        val picked = pickedWithParts(all(), setOf(1, 3))
        val undo = changes.setGroup(listOf(1, 3), "Goa trip", picked.associate { it.id to it.bag })
        assertEquals(setOf(1L, 3L, 4L), all().filter { it.bag == "Goa trip" }.map { it.id }.toSet())
        undo()
        assertTrue(all().all { it.bag == null })
    }
}
