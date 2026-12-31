package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Something a friend paid for you: your spending, no account changes, and it comes off what they owe you (or you
 * owe it to them). Made-up people and amounts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PaidForTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var planning: PlanningRepository
    private lateinit var accounts: AccountRepository
    private val today = LocalDate.of(2026, 11, 1)
    private val day = today.toEpochDay()

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao())
        planning = PlanningRepository(db)
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao())
        db.categoryDao().upsert(Category(1, "Food", "utensils", 0, TxType.EXPENSE, null))
        db.accountDao().upsert(Account(1, "Bank", "landmark", 0, 10_000_00, 0, null))
        Unit
    }

    @After fun tearDown() = db.close()

    private suspend fun bank() = accounts.accounts.first().first { it.id == 1L }.balanceMinor
    private suspend fun debts() = db.debtDao().observeAll().first()
    private suspend fun arjun() = debts().openBalances().firstOrNull { it.person == "Arjun" }?.netMinor ?: 0L

    /** A ₹1,000 dinner from the bank, split with Arjun: ₹500 yours, ₹500 his to pay you. */
    private suspend fun dinner() {
        val id = repo.saveTransaction(Transaction(0, 500_00, TxType.EXPENSE, 1, day - 3, "Dinner", accountId = 1))
        planning.saveDebt(Debt(person = "Arjun", amountMinor = 500_00, note = "Dinner", epochDay = day - 3, accountId = 1, splitOf = id))
    }

    /** What [who] paid for you, saved as the add screen saves it; the entry's id. */
    private suspend fun boughtYou(amount: Long, on: Long = day, who: String = "Arjun"): Long {
        val id = repo.saveTransaction(Transaction(0, amount, TxType.EXPENSE, 1, on, "Snacks", accountId = null))
        planning.saveDebt(unpaidFor(TxType.EXPENSE, amount, who, "Snacks", on, id, paidFor = true))
        return id
    }

    /** Changing it in the add screen: the entry and its line in Money owed, kept as the same line. */
    private suspend fun change(id: Long, amount: Long, who: String = "Arjun") {
        val was = debts().first { it.splitOf == id }
        repo.saveTransaction(Transaction(id, amount, TxType.EXPENSE, 1, day, "Snacks", accountId = null))
        planning.saveDebt(unpaidFor(TxType.EXPENSE, amount, who, "Snacks", day, id, was, paidFor = true))
    }

    private suspend fun spent() = repo.getAllTransactions().totalOf(TxType.EXPENSE)

    @Test fun itComesOffWhatTheyOweAndNoAccountMoves() = runBlocking {
        dinner()
        // 10,000 − 500 (your share) − 500 (paid for Arjun) = 9,000.
        assertEquals(9_000_00L, bank())
        assertEquals(500_00L, arjun())
        boughtYou(200_00)
        assertEquals(9_000_00L, bank())
        assertEquals(300_00L, arjun())
        assertEquals(700_00L, repo.getAllTransactions().totalOf(TxType.EXPENSE))
        assertTrue(debts().first { it.paidFor }.unpaid)
        // He pays the ₹300 left into the bank: all even, and the bank is down only the ₹700 that was yours.
        planning.settleUp("Arjun", 300_00, accountId = 1, chosen = true, epochDay = day)
        assertEquals(9_300_00L, bank())
        assertEquals(0L, arjun())
        assertTrue(debts().all { it.settled })
    }

    @Test fun whenTheyOweNothingYouOweThem() = runBlocking {
        boughtYou(200_00)
        assertEquals(10_000_00L, bank())
        assertEquals(-200_00L, arjun())
        assertEquals(200_00L, debts().billsToPay())
        assertEquals(0L, debts().paidForToday(day))
        // Paying him back comes out of the bank.
        planning.settleUp("Arjun", 200_00, accountId = 1, chosen = true, epochDay = day)
        assertEquals(9_800_00L, bank())
        assertEquals("Paid back", debts().first { it.repayment }.note)
    }

    @Test fun moreThanTheyOweLeavesYouOwingTheRest() = runBlocking {
        dinner()
        boughtYou(700_00)
        assertEquals(-200_00L, arjun())
        assertEquals(200_00L, debts().billsToPay())
        assertEquals(500_00L, debts().paidForToday(day))
    }

    @Test fun safeToSpendDoesntCountItAsMoneyInTheBank() = runBlocking {
        dinner()
        boughtYou(200_00)
        val list = debts()
        assertEquals(0L, list.billsToPay())
        assertEquals(200_00L, list.heldBack(day))
        // November, ₹30,000 for the month and ₹9,000 in the bank: the bank decides. This morning it held ₹9,000, as
        // the snacks never left it: ₹300 a day, not ₹306.66.
        val items = repo.getAllTransactions().filter { it.date.month == today.month }
        val available = accounts.accounts.first().availableFor(BudgetPlan(), list.heldBack(day))
        val b = dailyBudget(30_000_00, items, today = today, available = available)!!
        assertEquals(9_000_00L / 30, b.dailyLimit)
        assertTrue(b.byBalance)
        assertEquals(200_00L, b.spentToday)
        // Only today's: on the next day it's spending before today, which was never added back.
        assertEquals(0L, list.paidForToday(day + 1))
    }

    @Test fun severalOfThemAddUpToThePaise() = runBlocking {
        dinner()
        boughtYou(200_00)
        boughtYou(150_50)
        boughtYou(33_33)
        // 500 − 200 − 150.50 − 33.33 = 116.17 still his to pay; the bank never moves.
        assertEquals(116_17L, arjun())
        assertEquals(9_000_00L, bank())
        assertEquals(500_00L + 383_83L, spent())
        assertEquals(383_83L, debts().paidForToday(day))
        assertEquals(3, debts().count { it.paidFor })
    }

    @Test fun onlyTodaysCountForSafeToSpend() = runBlocking {
        dinner()
        boughtYou(100_00, on = day - 1)
        boughtYou(200_00)
        assertEquals(200_00L, arjun())
        assertEquals(200_00L, debts().paidForToday(day))
        assertEquals(100_00L, debts().paidForToday(day - 1))
    }

    @Test fun changingTheAmountChangesWhatTheyOwe() = runBlocking {
        dinner()
        val id = boughtYou(200_00)
        change(id, 400_00)
        assertEquals(100_00L, arjun())
        assertEquals(1, debts().count { it.splitOf == id })
        // More than he owed: now you owe him ₹100, and that's held back from Safe to spend's money.
        change(id, 600_00)
        assertEquals(-100_00L, arjun())
        assertEquals(100_00L, debts().billsToPay())
        assertEquals(500_00L, debts().paidForToday(day))
        // Back down: he owes again, nothing to pay.
        change(id, 50_00)
        assertEquals(450_00L, arjun())
        assertEquals(0L, debts().billsToPay())
        assertEquals(9_000_00L, bank())
        assertEquals(550_00L, spent())
    }

    @Test fun changingWhoPaidMovesItToThem() = runBlocking {
        dinner()
        val id = boughtYou(200_00)
        change(id, 200_00, who = "Nick")
        assertEquals(500_00L, arjun())
        assertEquals(-200_00L, debts().openBalances().first { it.person == "Nick" }.netMinor)
    }

    @Test fun paidFromAnAccountAfterAll() = runBlocking {
        dinner()
        val id = boughtYou(200_00)
        // What the add screen does when an account is picked instead: the line goes, and the account pays.
        planning.deleteDebt(debts().first { it.splitOf == id })
        repo.saveTransaction(Transaction(id, 200_00, TxType.EXPENSE, 1, day, "Snacks", accountId = 1))
        assertEquals(500_00L, arjun())
        assertEquals(8_800_00L, bank())
        assertEquals(700_00L, spent())
    }

    @Test fun paidBackBitByBit() = runBlocking {
        dinner()
        boughtYou(200_00)
        planning.settleUp("Arjun", 100_00, accountId = 1, chosen = true, epochDay = day)
        assertEquals(200_00L, arjun())
        assertEquals(9_100_00L, bank())
        assertTrue(debts().none { it.settled })
        planning.settleUp("Arjun", 200_00, accountId = 1, chosen = true, epochDay = day)
        assertEquals(0L, arjun())
        assertEquals(9_300_00L, bank())
        assertTrue(debts().all { it.settled })
        // The bank is down the ₹700 that was yours: your ₹500 share and the ₹200 he bought you.
        assertEquals(10_000_00L - 700_00L, bank())
        assertEquals(700_00L, spent())
    }

    @Test fun deletedWithUndoItComesBackPaidFor() = runBlocking {
        dinner()
        val id = boughtYou(200_00)
        // The app's list of money owed catches up a moment after a change; delete works from it.
        kotlinx.coroutines.withTimeout(5_000) { planning.debts.first { l -> l.any { it.splitOf == id } } }
        val undo = com.leftovers.app.ui.screens.PickedChanges(repo, planning).delete(repo.getAllTransactions().filter { it.id == id })
        assertEquals(500_00L, arjun())
        assertEquals(500_00L, spent())
        undo()
        assertEquals(300_00L, arjun())
        assertEquals(700_00L, spent())
        assertTrue(debts().first { it.splitOf == id }.paidFor)
        assertEquals(9_000_00L, bank())
    }

    @Test fun itsWordedAsPaidForYou() {
        val d = unpaidFor(TxType.EXPENSE, 200_00, "Arjun", "Snacks", day, 1, paidFor = true)
        assertEquals("Paid for you", d.unpaidLabel)
        assertEquals("paid by Arjun", d.unpaidWith)
        val bill = unpaidFor(TxType.EXPENSE, 200_00, "Bike shop", "Service", day, 1)
        assertEquals("Not paid yet", bill.unpaidLabel)
        assertEquals("to pay Bike shop", bill.unpaidWith)
        // Never for income.
        assertEquals(false, unpaidFor(TxType.INCOME, 200_00, "Client", "", day, 1, paidFor = true).paidFor)
    }
}
