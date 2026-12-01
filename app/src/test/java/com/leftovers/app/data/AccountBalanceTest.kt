package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An account's balance, against a real database: opening + income − spending + transfers in − transfers out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountBalanceTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: AccountRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao())
        runBlocking {
            db.categoryDao().upsert(Category(1, "Food", "food", 0, TxType.EXPENSE))
            db.categoryDao().upsert(Category(2, "Salary", "briefcase", 0, TxType.INCOME))
            db.accountDao().upsert(Account(1, "Bank", "landmark", 0, openingMinor = 50_000_00))
            db.accountDao().upsert(Account(2, "Cash", "banknote", 0, openingMinor = 0))
            db.accountDao().upsert(Account(3, "Card", "card", 0, openingMinor = -12_345_67))
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun balance(id: Long) = accounts.accounts.first().first { it.id == id }.balanceMinor
    private suspend fun total() = accounts.accounts.first().sumOf { it.balanceMinor }

    private suspend fun spend(amount: Long, account: Long?, day: Long = 20_000) =
        db.transactionDao().upsert(Transaction(amountMinor = amount, type = TxType.EXPENSE, categoryId = 1, epochDay = day, accountId = account))

    private suspend fun earn(amount: Long, account: Long?, day: Long = 20_000) =
        db.transactionDao().upsert(Transaction(amountMinor = amount, type = TxType.INCOME, categoryId = 2, epochDay = day, accountId = account))

    @Test fun openingBalanceAloneIsTheBalance() = runBlocking {
        assertEquals(50_000_00L, balance(1))
        assertEquals(0L, balance(2))
        // A card that started in debt stays negative.
        assertEquals(-12_345_67L, balance(3))
    }

    @Test fun incomeAddsAndSpendingTakesAway() = runBlocking {
        earn(75_000_00, 1)
        spend(1_234_56, 1)
        spend(99, 1)
        assertEquals(50_000_00L + 75_000_00 - 1_234_56 - 99, balance(1))
    }

    @Test fun paiseAddUpExactly() = runBlocking {
        // 100 spends of 0.01 come to exactly 1.00: amounts are whole paise, never floating point.
        repeat(100) { spend(1, 2) }
        assertEquals(-1_00L, balance(2))
    }

    @Test fun anEntryWithNoAccountMovesNoBalance() = runBlocking {
        spend(5_000_00, null)
        earn(5_000_00, null)
        assertEquals(50_000_00L, balance(1))
        assertEquals(0L, balance(2))
    }

    @Test fun spendingCanTakeAnAccountBelowZero() = runBlocking {
        spend(1_500_00, 2)
        assertEquals(-1_500_00L, balance(2))
    }

    @Test fun aTransferMovesMoneyWithoutChangingTheTotal() = runBlocking {
        val before = total()
        accounts.saveTransfer(Transfer(fromAccountId = 1, toAccountId = 2, amountMinor = 2_000_00, epochDay = 20_000))
        assertEquals(48_000_00L, balance(1))
        assertEquals(2_000_00L, balance(2))
        assertEquals(before, total())
    }

    @Test fun payingTheCardFromTheBank() = runBlocking {
        accounts.saveTransfer(Transfer(fromAccountId = 1, toAccountId = 3, amountMinor = 12_345_67, epochDay = 20_000))
        assertEquals(0L, balance(3))
        assertEquals(50_000_00L - 12_345_67, balance(1))
    }

    @Test fun deletingAnEntryOrTransferPutsTheBalanceBack() = runBlocking {
        val id = spend(3_000_00, 1)
        val t = Transfer(id = 7, fromAccountId = 1, toAccountId = 2, amountMinor = 1_000_00, epochDay = 20_000)
        accounts.saveTransfer(t)
        assertEquals(46_000_00L, balance(1))
        db.transactionDao().getById(id)?.let { db.transactionDao().delete(it) }
        accounts.deleteTransfer(t)
        assertEquals(50_000_00L, balance(1))
        assertEquals(0L, balance(2))
    }

    @Test fun editingAnAmountChangesTheBalanceOnce() = runBlocking {
        val id = spend(500_00, 1)
        db.transactionDao().upsert(Transaction(id = id, amountMinor = 800_00, type = TxType.EXPENSE, categoryId = 1, epochDay = 20_000, accountId = 1))
        assertEquals(50_000_00L - 800_00, balance(1))
    }

    @Test fun movingAnEntryToAnotherAccount() = runBlocking {
        val id = spend(700_00, 1)
        db.transactionDao().upsert(Transaction(id = id, amountMinor = 700_00, type = TxType.EXPENSE, categoryId = 1, epochDay = 20_000, accountId = 2))
        assertEquals(50_000_00L, balance(1))
        assertEquals(-700_00L, balance(2))
    }
}
