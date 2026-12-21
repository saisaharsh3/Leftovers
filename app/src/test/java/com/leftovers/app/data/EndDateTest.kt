package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * An end date on repeating transfers, subscriptions and recurring income (#97): a recurring deposit's instalments and
 * its interest stop on their last day by themselves. Made-up data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EndDateTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: AccountRepository
    private lateinit var planning: PlanningRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao())
        planning = PlanningRepository(db)
        runBlocking {
            db.categoryDao().upsert(Category(1, "Bills", "receipt", 0, TxType.EXPENSE))
            db.categoryDao().upsert(Category(2, "Interest", "percent", 0, TxType.INCOME))
            db.accountDao().upsert(Account(1, "Bank", "landmark", 0, openingMinor = 50_000_00))
            db.accountDao().upsert(Account(2, "RD", "landmark", 0, openingMinor = 0, kind = AccountKind.INVEST))
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun balance(id: Long) = accounts.accounts.first().first { it.id == id }.balanceMinor
    private suspend fun total() = accounts.accounts.first().sumOf { it.balanceMinor }

    private fun rd(endsOn: String?, every: Int = 1) = RepeatingTransfer(
        fromAccountId = 1, toAccountId = 2, amountMinor = 5_000_00, dayOfMonth = 10, startMonth = "2027-01", everyMonths = every, endsOn = endsOn,
    )

    // --- Repeating transfers ---

    @Test fun anRdsInstalmentsStopOnTheLastDay() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-06-10"))
        val before = total()
        // Opened again in December: January to June, six instalments, and nothing for July on.
        assertEquals(6, accounts.postDueTransfers(LocalDate.of(2027, 12, 1)))
        assertEquals(50_000_00L - 30_000_00, balance(1))
        assertEquals(30_000_00L, balance(2))
        assertEquals(before, total())
        assertEquals(LocalDate.of(2027, 6, 10).toEpochDay(), db.transferDao().getAll().maxOf { it.epochDay })
        // Done: it's gone, the transfers it made stay.
        assertTrue(db.transferDao().getRepeating().isEmpty())
        assertEquals(6, db.transferDao().getAll().size)
        assertEquals(0, accounts.postDueTransfers(LocalDate.of(2028, 6, 1)))
    }

    @Test fun anEndTheDayBeforeTheInstalmentLeavesThatMonthOut() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-06-09"))
        assertEquals(5, accounts.postDueTransfers(LocalDate.of(2027, 12, 1)))
        assertEquals(25_000_00L, balance(2))
        assertTrue(db.transferDao().getRepeating().isEmpty())
    }

    @Test fun beforeItsEndItCarriesOn() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-06-10"))
        assertEquals(3, accounts.postDueTransfers(LocalDate.of(2027, 3, 10)))
        assertEquals(15_000_00L, balance(2))
        assertEquals(1, db.transferDao().getRepeating().size)
        // The last one, on its day: then it's done at once, not a month later.
        assertEquals(3, accounts.postDueTransfers(LocalDate.of(2027, 6, 10)))
        assertTrue(db.transferDao().getRepeating().isEmpty())
    }

    @Test fun everyThreeMonthsUntilTheYearsEnd() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-12-31", every = 3))
        // January, April, July, October; after October none falls before the end, so it's done then.
        assertEquals(4, accounts.postDueTransfers(LocalDate.of(2027, 10, 10)))
        assertEquals(20_000_00L, balance(2))
        assertTrue(db.transferDao().getRepeating().isEmpty())
    }

    @Test fun withNoEndItGoesOn() = runBlocking {
        accounts.saveRepeating(rd(endsOn = null))
        assertEquals(12, accounts.postDueTransfers(LocalDate.of(2027, 12, 10)))
        assertEquals(1, db.transferDao().getRepeating().size)
        assertFalse(db.transferDao().getRepeating().single().isOver)
    }

    @Test fun anEndBeforeItsFirstDayMovesNothing() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-01-09"))
        assertEquals(0, accounts.postDueTransfers(LocalDate.of(2027, 3, 1)))
        assertEquals(0L, balance(2))
        assertTrue(db.transferDao().getRepeating().isEmpty())
    }

    // --- Subscriptions and recurring income ---

    private fun interest(endsOn: String?) = Recurring(
        name = "RD interest", amountMinor = 0, type = TxType.INCOME, categoryId = 2, dayOfMonth = 1, startMonth = "2027-02",
        accountId = 2, ratePercent = "7.2", endsOn = endsOn,
    )

    @Test fun anRdsInterestStopsWithIt() = runBlocking {
        accounts.saveRepeating(rd(endsOn = "2027-06-10"))
        db.recurringDao().upsert(interest(endsOn = "2027-06-30"))
        // Month by month, as the app would be opened: each instalment, then the interest on what's in the RD.
        var day = LocalDate.of(2027, 1, 1)
        while (day <= LocalDate.of(2027, 12, 31)) {
            accounts.postDueTransfers(day)
            planning.postDueRecurring(null, day)
            day = day.plusDays(1)
        }
        // Interest on 1 Feb to 1 Jun, five times, at 7.2% a year (0.6% a month) on what's in the RD then, interest
        // included: 5,000.00, 10,030.00, 15,090.18, 20,180.72, 25,301.80.
        val paid = db.transactionDao().getAll().filter { it.type == TxType.INCOME }.sortedBy { it.epochDay }.map { it.amountMinor }
        assertEquals(listOf(30_00L, 60_18L, 90_54L, 121_08L, 151_81L), paid)
        assertEquals(30_000_00L + 453_61, balance(2))
        // Switched off, not deleted: it's still listed, as ended.
        val item = planning.recurring.first().single()
        assertFalse(item.active)
        assertEquals("2027-06-30", item.endsOn)
    }

    @Test fun aSubscriptionsLastChargeIsItsLast() = runBlocking {
        db.recurringDao().upsert(Recurring(name = "Gym", amountMinor = 1_500_00, type = TxType.EXPENSE, categoryId = 1, dayOfMonth = 5, startMonth = "2027-01", endsOn = "2027-03-31"))
        planning.postDueRecurring(1, LocalDate.of(2027, 8, 1))
        assertEquals(3, db.transactionDao().getAll().size)
        assertEquals(50_000_00L - 4_500_00, balance(1))
        assertTrue(db.recurringDao().getActive().isEmpty())
    }

    @Test fun oneMarkedPaidByHandWaitsForItsLastPayment() = runBlocking {
        val gym = Recurring(name = "Gym", amountMinor = 1_500_00, type = TxType.EXPENSE, categoryId = 1, dayOfMonth = 5, startMonth = "2027-01", manual = true, endsOn = "2027-03-31")
        db.recurringDao().upsert(gym)
        // March not paid yet: still on, waiting as due.
        planning.postDueRecurring(1, LocalDate.of(2027, 4, 2))
        assertEquals(1, db.recurringDao().getActive().size)
        // Paid up to March: done.
        db.recurringDao().setLastPosted(db.recurringDao().getActive().single().id, "2027-03")
        planning.postDueRecurring(1, LocalDate.of(2027, 4, 3))
        assertTrue(db.recurringDao().getActive().isEmpty())
    }

    @Test fun nothingIsSetAsideAfterTheEnd() {
        val gym = Recurring(name = "Gym", amountMinor = 1_500_00, type = TxType.EXPENSE, categoryId = 1, dayOfMonth = 5, startMonth = "2027-01", endsOn = "2027-03-04")
        assertTrue(gym.isDueIn(YearMonth.of(2027, 2)))
        assertFalse(gym.isDueIn(YearMonth.of(2027, 3)))
        assertEquals(listOf(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 2, 5)), gym.chargesBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)))
        // Every 28 days stops the same way.
        val recharge = gym.copy(everyDays = 28)
        assertEquals(listOf(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 2, 2), LocalDate.of(2027, 3, 2)), recharge.chargesBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)))
        val item = RecurringItem(1, "Gym", 1_500_00, TxType.EXPENSE, 1, 5, "2027-01", "2027-02", true, 1, null, "Bills", "receipt", 0, endsOn = "2027-03-04")
        assertEquals(0L, listOf(item).pendingExpenses(YearMonth.of(2027, 3)))
    }
}
