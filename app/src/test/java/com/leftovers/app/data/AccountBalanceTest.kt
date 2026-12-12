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

    // --- Transfers that repeat ---

    @Test fun aRepeatingTransferCatchesUpOnEveryMonthItWasDue() = runBlocking {
        val r = RepeatingTransfer(fromAccountId = 1, toAccountId = 2, amountMinor = 5_000_00, dayOfMonth = 31, startMonth = "2026-01", note = "Savings")
        val id = accounts.saveRepeating(r)
        // On 1 Apr: January, February (the 28th) and March are due; April's 31st (the 30th) isn't yet.
        assertEquals(3, accounts.postDueTransfers(java.time.LocalDate.of(2026, 4, 1)))
        assertEquals(50_000_00L - 15_000_00, balance(1))
        assertEquals(15_000_00L, balance(2))
        val days = db.transferDao().getAll().map { java.time.LocalDate.ofEpochDay(it.epochDay) }.sorted()
        assertEquals(listOf(java.time.LocalDate.of(2026, 1, 31), java.time.LocalDate.of(2026, 2, 28), java.time.LocalDate.of(2026, 3, 31)), days)
        // Run again the same day: nothing new, so nothing is moved twice.
        assertEquals(0, accounts.postDueTransfers(java.time.LocalDate.of(2026, 4, 1)))
        assertEquals(15_000_00L, balance(2))
        assertEquals(java.time.LocalDate.of(2026, 4, 30), db.transferDao().getRepeating().single { it.id == id }.nextDate(java.time.LocalDate.of(2026, 4, 1)))
    }

    @Test fun aRepeatingTransferMovesMoneyButNotTheTotal() = runBlocking {
        val before = total()
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 1, toAccountId = 3, amountMinor = 2_000_00, dayOfMonth = 5, startMonth = "2026-11"))
        accounts.postDueTransfers(java.time.LocalDate.of(2026, 12, 10))
        assertEquals(before, total())
        assertEquals(-12_345_67L + 4_000_00, balance(3))
    }

    @Test fun stoppingARepeatingTransferKeepsWhatItAlreadyMoved() = runBlocking {
        val id = accounts.saveRepeating(RepeatingTransfer(fromAccountId = 1, toAccountId = 2, amountMinor = 1_000_00, dayOfMonth = 1, startMonth = "2026-12"))
        accounts.postDueTransfers(java.time.LocalDate.of(2026, 12, 1))
        accounts.deleteRepeating(db.transferDao().getRepeating().single { it.id == id })
        assertEquals(0, accounts.postDueTransfers(java.time.LocalDate.of(2027, 3, 1)))
        assertEquals(1_000_00L, balance(2))
    }

    @Test fun everyThreeMonthsOnlyOnItsCycle() = runBlocking {
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 1, toAccountId = 2, amountMinor = 1_000_00, dayOfMonth = 10, startMonth = "2026-01", everyMonths = 3))
        assertEquals(4, accounts.postDueTransfers(java.time.LocalDate.of(2026, 12, 31))) // Jan, Apr, Jul, Oct
    }

    // --- Transfers set for a later day, once (#97) ---

    @Test fun anFdMaturingMovesAllOfItOnceOnItsDay() = runBlocking {
        db.accountDao().upsert(Account(4, "FD", "landmark", 0, openingMinor = 1_00_000_00, kind = AccountKind.INVEST))
        // Set up today with All of it (₹1,00,000), maturing on 15 Mar.
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 4, toAccountId = 1, amountMinor = 1_00_000_00, dayOfMonth = 15, startMonth = "2027-03", once = true, whole = true))
        // Interest added before then counts: what moves is what's in it on the day.
        earn(7_250_00, 4, day = java.time.LocalDate.of(2027, 3, 1).toEpochDay())
        val before = total()
        assertEquals(0, accounts.postDueTransfers(java.time.LocalDate.of(2027, 3, 14)))
        assertEquals(1, db.transferDao().getRepeating().size)
        assertEquals(1, accounts.postDueTransfers(java.time.LocalDate.of(2027, 3, 15)))
        assertEquals(0L, balance(4))
        assertEquals(50_000_00L + 1_07_250_00, balance(1))
        assertEquals(before, total())
        assertEquals(java.time.LocalDate.of(2027, 3, 15).toEpochDay(), db.transferDao().getAll().single().epochDay)
        // Done: it's gone, and never moves money again.
        assertEquals(0, db.transferDao().getRepeating().size)
        assertEquals(0, accounts.postDueTransfers(java.time.LocalDate.of(2027, 6, 15)))
        assertEquals(1, db.transferDao().getAll().size)
    }

    @Test fun aOnceTransferOpenedLateStillMovesOnItsOwnDay() = runBlocking {
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 1, toAccountId = 2, amountMinor = 3_000_00, dayOfMonth = 31, startMonth = "2027-02", once = true))
        // Not opened until April: it moves once, dated 28 Feb, not every month since.
        assertEquals(1, accounts.postDueTransfers(java.time.LocalDate.of(2027, 4, 10)))
        assertEquals(3_000_00L, balance(2))
        assertEquals(java.time.LocalDate.of(2027, 2, 28).toEpochDay(), db.transferDao().getAll().single().epochDay)
        assertEquals(0, db.transferDao().getRepeating().size)
    }

    @Test fun allOfAnEmptyAccountMovesNothing() = runBlocking {
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 2, toAccountId = 1, amountMinor = 500_00, dayOfMonth = 1, startMonth = "2027-01", once = true, whole = true))
        assertEquals(0, accounts.postDueTransfers(java.time.LocalDate.of(2027, 1, 1)))
        assertEquals(50_000_00L, balance(1))
        assertEquals(0, db.transferDao().getAll().size)
        assertEquals(0, db.transferDao().getRepeating().size)
    }

    @Test fun allOfItEveryMonthSweepsWhatCameIn() = runBlocking {
        accounts.saveRepeating(RepeatingTransfer(fromAccountId = 2, toAccountId = 1, amountMinor = 0, dayOfMonth = 28, startMonth = "2027-01", whole = true))
        earn(1_200_00, 2, day = java.time.LocalDate.of(2027, 1, 10).toEpochDay())
        assertEquals(1, accounts.postDueTransfers(java.time.LocalDate.of(2027, 1, 28)))
        earn(800_50, 2, day = java.time.LocalDate.of(2027, 2, 10).toEpochDay())
        assertEquals(1, accounts.postDueTransfers(java.time.LocalDate.of(2027, 2, 28)))
        assertEquals(0L, balance(2))
        assertEquals(50_000_00L + 1_200_00 + 800_50, balance(1))
        assertEquals(listOf(1_200_00L, 800_50L), db.transferDao().getAll().sortedBy { it.epochDay }.map { it.amountMinor })
        // Still set for next month.
        assertEquals(1, db.transferDao().getRepeating().size)
    }

    // --- Accounts in another currency ---

    @Test fun aTransferIntoADollarAccountCountsWhatTheBankGave() = runBlocking {
        val usd = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao(), kotlinx.coroutines.flow.flowOf(mapOf("USD" to "84")))
        db.accountDao().upsert(Account(4, "Dollars", "globe", 0, openingMinor = 0, currency = "USD", openingNative = 100_00))
        // ₹10,000 left the bank and $119.50 arrived (the bank's rate, not today's 84).
        usd.saveTransfer(Transfer(fromAccountId = 1, toAccountId = 4, amountMinor = 10_000_00, epochDay = 20_000, toNativeMinor = 119_50))
        val dollars = usd.accounts.first().first { it.id == 4L }
        assertEquals(100_00L + 119_50, dollars.nativeMinor)
        assertEquals(40_000_00L, usd.accounts.first().first { it.id == 1L }.balanceMinor)
        // An older transfer with no dollar amount is still turned back at today's rate: ₹8,400 is $100.
        usd.saveTransfer(Transfer(fromAccountId = 1, toAccountId = 4, amountMinor = 8_400_00, epochDay = 20_001))
        assertEquals(100_00L + 119_50 + 100_00, usd.accounts.first().first { it.id == 4L }.nativeMinor)
    }

    @Test fun aTransferOutOfADollarAccountTakesWhatLeftIt() = runBlocking {
        val usd = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao(), kotlinx.coroutines.flow.flowOf(mapOf("USD" to "84")))
        db.accountDao().upsert(Account(4, "Dollars", "globe", 0, openingMinor = 0, currency = "USD", openingNative = 500_00))
        usd.saveTransfer(Transfer(fromAccountId = 4, toAccountId = 1, amountMinor = 16_500_00, epochDay = 20_000, fromNativeMinor = 200_00))
        assertEquals(300_00L, usd.accounts.first().first { it.id == 4L }.nativeMinor)
        assertEquals(66_500_00L, usd.accounts.first().first { it.id == 1L }.balanceMinor)
    }
}
