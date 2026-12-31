package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.leftovers.app.ui.screens.balanceBreakdown
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The sums alone: what a correction must add for an account to show what it really holds (#104). */
class CorrectionMathTest {
    private fun account(balance: Long, kind: String = AccountKind.CASH, currency: String? = null, native: Long? = null) =
        AccountWithBalance(1, "A", "wallet", 0, 0, 0, null, balance, currency = currency, nativeMinor = native, kind = kind)

    @Test fun moreThanShownAddsAndLessTakesAway() {
        assertEquals(1_970_00L, correctionTo(account(8_030_00), 10_000_00, 20_000)?.amountMinor)
        assertEquals(-530_00L, correctionTo(account(8_030_00), 7_500_00, 20_000)?.amountMinor)
        // Paise count: 8,030.00 to 8,030.01.
        assertEquals(1L, correctionTo(account(8_030_00), 8_030_01, 20_000)?.amountMinor)
    }

    @Test fun theSameAsShownIsNothingToCorrect() {
        assertNull(correctionTo(account(8_030_00), 8_030_00, 20_000))
    }

    @Test fun aNegativeBalanceIsCorrectedUpToZeroOrMore() {
        // Cash at −₹20,274 really holding ₹500: ₹20,774 added.
        assertEquals(20_774_00L, correctionTo(account(-20_274_00), 500_00, 20_000)?.amountMinor)
    }

    @Test fun aCardIsCorrectedByWhatsOwed() {
        // A card owing ₹4,000 (a balance of −4,000) that really owes ₹3,500: ₹500 less owed, so +500.
        assertEquals(500_00L, correctionTo(account(-4_000_00, AccountKind.CARD), 3_500_00, 20_000)?.amountMinor)
        // Owing more, ₹4,250: −250.
        assertEquals(-250_00L, correctionTo(account(-4_000_00, AccountKind.CARD), 4_250_00, 20_000)?.amountMinor)
        assertEquals(4_000_00L, shownAmount(account(-4_000_00, AccountKind.CARD)))
    }

    @Test fun anAccountInItsOwnCurrencyIsCorrectedInIt() {
        // A dollar account showing $120.00 (₹10,080 at 84) that really holds $150.00: +$30.00, counted as ₹2,520.
        val k = correctionTo(account(10_080_00, currency = "USD", native = 120_00), 150_00, 20_000, rate = "84")!!
        assertEquals(30_00L, k.nativeMinor)
        assertEquals(2_520_00L, k.amountMinor)
    }

    @Test fun theNoteIsTrimmed() {
        assertEquals("Missed entries", correctionTo(account(0), 100, 20_000, "  Missed entries ")?.note)
    }
}

/** Corrections against a real database: they move the balance and nothing else (#104). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BalanceCorrectionTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: AccountRepository
    private lateinit var transactions: TransactionRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao(), kotlinx.coroutines.flow.flowOf(mapOf("USD" to "84")))
        transactions = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao())
        runBlocking {
            db.categoryDao().upsert(Category(1, "Food", "food", 0, TxType.EXPENSE))
            db.accountDao().upsert(Account(1, "Bank", "landmark", 0, openingMinor = 50_000_00))
            db.accountDao().upsert(Account(2, "Cash", "banknote", 0, openingMinor = 2_000_00))
            db.accountDao().upsert(Account(3, "Dollars", "globe", 0, openingMinor = 8_400_00, currency = "USD", openingNative = 100_00))
            // ₹1,200 groceries from the bank.
            db.transactionDao().upsert(Transaction(amountMinor = 1_200_00, type = TxType.EXPENSE, categoryId = 1, epochDay = 20_000, accountId = 1))
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun account(id: Long) = accounts.accounts.first().first { it.id == id }

    @Test fun aCorrectionMovesTheBalanceAndUndoingItMovesItBack() = runBlocking {
        assertEquals(48_800_00L, account(1).balanceMinor)
        // The bank says ₹47,350: ₹1,450 of entries were never logged.
        val k = correctionTo(account(1), 47_350_00, 20_001, "Missed entries")!!
        val id = accounts.saveCorrection(k)
        assertEquals(47_350_00L, account(1).balanceMinor)
        // The other accounts are as they were.
        assertEquals(2_000_00L, account(2).balanceMinor)
        accounts.deleteCorrection(k.copy(id = id))
        assertEquals(48_800_00L, account(1).balanceMinor)
    }

    @Test fun itIsntSpendingOrIncome() = runBlocking {
        accounts.saveCorrection(correctionTo(account(1), 47_350_00, 20_001)!!)
        // Spending and income, what budgets and Insights count, are just the ₹1,200 groceries.
        val all = transactions.allTransactions.first()
        assertEquals(1_200_00L, all.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor })
        assertEquals(0L, all.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor })
        assertEquals(1, all.size)
    }

    @Test fun howTheBalanceAddsUpShowsIt() = runBlocking {
        accounts.saveCorrection(correctionTo(account(1), 47_350_00, 20_001)!!)
        val b = balanceBreakdown(account(1).toAccount(), transactions.allTransactions.first(), emptyList(), emptyList(), accounts.corrections.first())
        assertEquals(-1_450_00L, b.corrected)
        // Opening 50,000 − 1,200 spent − 1,450 corrected: the account's own balance.
        assertEquals(account(1).balanceMinor, b.balance)
        assertEquals(47_350_00L, b.balance)
    }

    @Test fun anAccountInItsOwnCurrencyShowsItInThatCurrency() = runBlocking {
        assertEquals(100_00L, account(3).nativeMinor)
        accounts.saveCorrection(correctionTo(account(3), 112_50, 20_001, rate = "84")!!)
        assertEquals(112_50L, account(3).nativeMinor)
        // In rupees, $12.50 at 84 is ₹1,050 more.
        assertEquals(9_450_00L, account(3).balanceMinor)
    }

    @Test fun theBalanceLineMovesOnTheCorrectionsDay() = runBlocking {
        val today = LocalDate.ofEpochDay(20_005)
        accounts.saveCorrection(correctionTo(account(1), 47_350_00, 20_003)!!)
        val points = balanceHistory(
            mapOf(1L to account(1).balanceMinor), transactions.allTransactions.first(), emptyList(), emptyList(),
            LocalDate.ofEpochDay(20_000), today, accountId = 1, today = today, corrections = accounts.corrections.first(),
        ).associate { it.day.toEpochDay() to it.balanceMinor }
        assertEquals(48_800_00L, points[20_002])
        assertEquals(47_350_00L, points[20_003])
        assertEquals(47_350_00L, points[20_005])
    }

    @Test fun deletingTheAccountTakesItsCorrections() = runBlocking {
        accounts.saveCorrection(correctionTo(account(2), 2_500_00, 20_001)!!)
        db.accountDao().delete(account(2).toAccount())
        assertEquals(emptyList<BalanceCorrection>(), accounts.corrections.first())
    }
}
