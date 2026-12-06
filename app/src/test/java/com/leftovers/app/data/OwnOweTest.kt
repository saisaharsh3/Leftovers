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

/**
 * Own & owe: net worth from every account and everything owed, card and loan balances, and entries not paid yet
 * (a bill paid to the shop later, income from a client that comes in later), against a real database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OwnOweTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: AccountRepository
    private lateinit var planning: PlanningRepository
    private val day = 20_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        accounts = AccountRepository(db.accountDao(), db.transferDao(), db.transactionDao(), db.debtDao())
        planning = PlanningRepository(db)
        runBlocking {
            db.categoryDao().upsert(Category(1, "Transport", "car", 0, TxType.EXPENSE))
            db.categoryDao().upsert(Category(2, "Fees", "briefcase", 0, TxType.INCOME))
            db.accountDao().upsert(Account(1, "Bank", "landmark", 0, openingMinor = 10_000_000)) // ₹1,00,000
            db.accountDao().upsert(Account(2, "Cash", "banknote", 0, openingMinor = 500_000)) // ₹5,000
            // ₹20,000 owed on the card, entered as owed and kept below zero.
            db.accountDao().upsert(Account(3, "Card", "credit-card", 0, openingMinor = openingFor(AccountKind.CARD, 2_000_000), kind = AccountKind.CARD))
            db.accountDao().upsert(Account(4, "Demat", "trending-up", 0, openingMinor = 0, kind = AccountKind.INVEST, outOfTotal = true, outOfBudget = true))
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun list() = accounts.accounts.first()
    private suspend fun balance(id: Long) = list().first { it.id == id }.balanceMinor
    private suspend fun sheet() = ownAndOwe(list(), db.debtDao().getAll().openBalances())

    /** Logs [amount] not paid yet with [party], as the add screen does: no account, and the whole of it owed. */
    private suspend fun notPaidYet(type: TxType, amount: Long, party: String): Long {
        val id = db.transactionDao().upsert(Transaction(amountMinor = amount, type = type, categoryId = if (type == TxType.EXPENSE) 1 else 2, epochDay = day, accountId = null))
        planning.saveDebt(unpaidFor(type, amount, party, "Service", day, id))
        return id
    }

    @Test fun cardAndLoanOpeningIsEnteredAsOwed() {
        assertEquals(-2_000_000L, openingFor(AccountKind.CARD, 2_000_000))
        assertEquals(-50_000_000L, openingFor(AccountKind.LOAN, 50_000_000))
        assertEquals(300_000L, openingFor(AccountKind.THING, 300_000))
        assertEquals(2_000_000L, typedOpening(AccountKind.CARD, openingFor(AccountKind.CARD, 2_000_000)))
        assertEquals(0L, openingFor(AccountKind.CARD, 0))
    }

    @Test fun netWorthIsWhatYouOwnLessWhatYouOwe() = runBlocking {
        val s = sheet()
        // Own: Bank ₹1,00,000 + Cash ₹5,000 + Demat ₹0; owe: card ₹20,000.
        assertEquals(10_500_000L, s.ownMinor)
        assertEquals(2_000_000L, s.oweMinor)
        assertEquals(8_500_000L, s.netWorthMinor)
        assertEquals(listOf("Card"), s.owe.map { it.name })
        // Every account counts, even one left out of Home's total.
        assertTrue(s.own.any { it.name == "Demat" })
    }

    @Test fun movingMoneyToInvestmentsIsATransferAndKeepsNetWorth() = runBlocking {
        db.transferDao().upsert(Transfer(fromAccountId = 1, toAccountId = 4, amountMinor = 2_500_000, epochDay = day))
        assertEquals(7_500_000L, balance(1))
        assertEquals(2_500_000L, balance(4))
        assertEquals(8_500_000L, sheet().netWorthMinor)
        assertEquals(0, db.transactionDao().getAll().size) // not spending
    }

    @Test fun spendingOnTheCardAddsToWhatsOwedAndPayingItClearsIt() = runBlocking {
        db.transactionDao().upsert(Transaction(amountMinor = 100_000, type = TxType.EXPENSE, categoryId = 1, epochDay = day, accountId = 3))
        assertEquals(-2_100_000L, balance(3))
        assertEquals(2_100_000L, sheet().oweMinor)
        db.transferDao().upsert(Transfer(fromAccountId = 1, toAccountId = 3, amountMinor = 2_100_000, epochDay = day))
        assertEquals(0L, balance(3))
        assertEquals(0L, sheet().oweMinor)
        // Paying the card isn't spending again: net worth only fell by the ₹1,000 spent.
        assertEquals(8_400_000L, sheet().netWorthMinor)
    }

    @Test fun aBillNotPaidYetCountsTodayButNoAccountMovesUntilPaid() = runBlocking {
        notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership") // ₹3,000 service, paid later
        assertEquals(10_000_000L, balance(1))
        assertEquals(500_000L, balance(2))
        val s = sheet()
        assertEquals(listOf("Card", "Bike dealership"), s.owe.map { it.name })
        assertEquals(2_300_000L, s.oweMinor)
        assertEquals(8_200_000L, s.netWorthMinor)
        // It's spending today, in the budget like any other.
        val item = db.transactionDao().observeAll().first().single()
        assertEquals(TxType.EXPENSE, item.type)
        assertEquals(false, item.outOfBudget)

        planning.settleUp("Bike dealership", 300_000, accountId = 2, chosen = true, epochDay = day + 30)
        assertEquals(200_000L, balance(2)) // paid from cash
        assertEquals(10_000_000L, balance(1))
        assertEquals(2_000_000L, sheet().oweMinor) // only the card left
        assertEquals(8_200_000L, sheet().netWorthMinor) // spent once, not twice
        assertTrue(db.debtDao().getAll().filter { it.person == "Bike dealership" }.all { it.settled })
        assertEquals("Paid", db.debtDao().getAll().single { it.repayment }.note)
    }

    @Test fun incomeNotReceivedYetIsOwnedUntilTheClientPays() = runBlocking {
        notPaidYet(TxType.INCOME, 50_000_000, "Client") // ₹5,00,000 fees, paid after 30 days
        assertEquals(10_000_000L, balance(1))
        assertEquals(50_000_000L, sheet().own.single { it.person == "Client" }.amountMinor)
        assertEquals(58_500_000L, sheet().netWorthMinor)

        // Part of it comes in first.
        planning.settleUp("Client", 20_000_000, accountId = 1, chosen = true, epochDay = day + 30)
        assertEquals(30_000_000L, balance(1))
        assertEquals(30_000_000L, sheet().own.single { it.person == "Client" }.amountMinor)
        assertEquals(58_500_000L, sheet().netWorthMinor)
        assertEquals("Received", db.debtDao().getAll().single { it.repayment }.note)

        planning.settleUp("Client", 30_000_000, accountId = 1, chosen = true, epochDay = day + 40)
        assertEquals(60_000_000L, balance(1))
        assertTrue(sheet().own.none { it.person == "Client" })
        assertEquals(58_500_000L, sheet().netWorthMinor)
    }

    @Test fun changingAnEntryNotPaidYetChangesWhatsOwed() = runBlocking {
        val id = notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        val was = db.debtDao().getAll().single()
        planning.saveDebt(unpaidFor(TxType.EXPENSE, 350_000, "Bike dealership", "Service", day, id, was))
        val now = db.debtDao().getAll().single()
        assertEquals(was.id, now.id)
        assertEquals(-350_000L, now.amountMinor)
        assertEquals(id, now.splitOf)
        assertTrue(now.unpaid)
        assertEquals(null, now.accountId)
    }

    @Test fun peopleWhoOweEitherWayAreSplitBetweenOwnAndOwe() {
        val s = ownAndOwe(
            emptyList(),
            listOf(
                PersonBalance("Nick", 30_000, emptyList()),
                PersonBalance("Asha", -12_000, emptyList()),
                PersonBalance("Ravi", 0, emptyList()), // only an amount still to come
            ),
        )
        assertEquals(listOf("Nick"), s.own.map { it.name })
        assertEquals(listOf("Asha"), s.owe.map { it.name })
        assertEquals(18_000L, s.netWorthMinor)
    }

    @Test fun anAccountRunBelowZeroIsStillOwnedNotOwed() {
        val s = ownAndOwe(listOf(AccountWithBalance(1, "Bank", "landmark", 0, 0, 0, null, -5_000)), emptyList())
        assertEquals(-5_000L, s.ownMinor)
        assertEquals(0L, s.oweMinor)
        assertEquals(-5_000L, s.netWorthMinor)
    }

    @Test fun billsNotPaidYetComeOffWhatSafeToSpendCanUse() = runBlocking {
        notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        db.debtDao().upsert(Debt(person = "Nick", amountMinor = 50_000, accountId = 1)) // lent: not a bill
        db.debtDao().upsert(Debt(person = "Asha", amountMinor = -20_000, accountId = 1)) // borrowed: not a bill
        assertEquals(300_000L, db.debtDao().getAll().billsToPay())
        // Bank ₹1,00,000 less ₹500 lent plus ₹200 borrowed, Cash ₹5,000, card -₹20,000; the Demat account is left out.
        val held = list().spendableMoney()!!
        assertEquals(8_470_000L, held)
        assertEquals(held - 300_000, list().availableFor(BudgetPlan(), db.debtDao().getAll().billsToPay()))

        // Half paid from cash: the cash is gone, and so is half the bill.
        planning.settleUp("Bike dealership", 150_000, accountId = 2, chosen = true, epochDay = day)
        assertEquals(150_000L, db.debtDao().getAll().billsToPay())
        assertEquals(held - 300_000, list().availableFor(BudgetPlan(), db.debtDao().getAll().billsToPay()))

        planning.settleUp("Bike dealership", 150_000, accountId = 2, chosen = true, epochDay = day)
        assertEquals(0L, db.debtDao().getAll().billsToPay())
        assertEquals(held - 300_000, list().availableFor(BudgetPlan(), 0))
    }

    @Test fun aBillNotPaidYetDoesNotLiftTodaysLimit() {
        val bill = TransactionItem(1, 300_000, TxType.EXPENSE, 1, day, "", 0, "Transport", "car", 0, null, null)
        val plan = 100_000_000L // a budget far above the money, so the balance caps it
        val end = java.time.LocalDate.ofEpochDay(day + 25) // 26 days left
        val before = dailyBudget(plan, emptyList(), today = java.time.LocalDate.ofEpochDay(day), periodEnd = end, available = 2_600_000)!!
        val after = dailyBudget(plan, listOf(bill), today = java.time.LocalDate.ofEpochDay(day), periodEnd = end, available = 2_600_000 - 300_000)!!
        assertEquals(100_000L, before.dailyLimit)
        assertEquals(before.dailyLimit, after.dailyLimit)
        // Without taking the bill off, today's limit would have gone up by ₹3,000 / 26 days.
        val wrong = dailyBudget(plan, listOf(bill), today = java.time.LocalDate.ofEpochDay(day), periodEnd = end, available = 2_600_000)!!
        assertEquals(111_538L, wrong.dailyLimit)
    }

    @Test fun deletingAnEntryNotPaidYetTakesWhatsOwedWithIt() = runBlocking {
        val repo = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao(), debtDao = db.debtDao())
        val id = notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        // Someone's share of another bill stays.
        db.debtDao().upsert(Debt(person = "Nick", amountMinor = 40_000, accountId = 1, splitOf = 999))
        repo.deleteTransaction(db.transactionDao().getById(id)!!)
        assertEquals(listOf("Nick"), db.debtDao().getAll().map { it.person })
        assertEquals(0L, db.debtDao().getAll().billsToPay())
    }

    /** "How this balance adds up" must end at the balance the app shows, whatever was settled where. */
    private suspend fun addsUp(id: Long) {
        val account = db.accountDao().getAll().first { it.id == id }
        val b = com.leftovers.app.ui.screens.balanceBreakdown(account, db.transactionDao().getAll(), db.transferDao().getAll(), db.debtDao().getAll())
        assertEquals(balance(id), b.balance)
    }

    @Test fun theBreakdownAddsUpAfterBillsPaidLaterAndMoneyPaidBack() = runBlocking {
        // A bill paid later from cash, in two parts.
        notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        planning.settleUp("Bike dealership", 100_000, accountId = 2, chosen = true, epochDay = day)
        addsUp(2)
        val part = db.debtDao().getAll().single { it.repayment }
        assertTrue(part.unpaid) // settling a bill, not lending to the shop
        planning.settleUp("Bike dealership", 200_000, accountId = 2, chosen = true, epochDay = day)
        addsUp(2)
        assertEquals(200_000L, balance(2))
        // Fees that came in later, into the bank.
        notPaidYet(TxType.INCOME, 50_000_000, "Client")
        planning.settleUp("Client", 50_000_000, accountId = 1, chosen = true, epochDay = day)
        addsUp(1)
        // Lent from the bank, paid back into cash.
        db.debtDao().upsert(Debt(person = "Nick", amountMinor = 40_000, accountId = 1))
        addsUp(1)
        planning.settleUp("Nick", 40_000, accountId = 2, chosen = true, epochDay = day)
        addsUp(1)
        addsUp(2)
        // Lent with no account long ago, paid back into the bank.
        db.debtDao().upsert(Debt(person = "Asha", amountMinor = 25_000, accountId = null))
        planning.settleUp("Asha", 25_000, accountId = 1, chosen = true, epochDay = day)
        addsUp(1)
        addsUp(3)
        addsUp(4)
    }

    @Test fun aBillToSomeoneYouAlsoLentToCountsOnlyWhatsLeftToPay() = runBlocking {
        db.debtDao().upsert(Debt(person = "Ravi", amountMinor = 50_000, accountId = 1)) // lent ₹500
        notPaidYet(TxType.EXPENSE, 300_000, "Ravi") // owe him ₹3,000 for a repair
        // Net, you owe him ₹2,500: that's what's still to come out of the accounts.
        assertEquals(250_000L, db.debtDao().getAll().billsToPay())
        assertEquals(250_000L, sheet().owe.single { it.person == "Ravi" }.amountMinor)
    }

    @Test fun anAccountInAnotherCurrencyCountsConverted() {
        // $100 at ₹84 is ₹8,400 in the app's currency; a $50 card balance owed is ₹4,200.
        val dollars = AccountWithBalance(1, "Dollars", "wallet", 0, 840_000, 0, null, 840_000, currency = "USD", nativeMinor = 10_000)
        val card = AccountWithBalance(2, "US card", "credit-card", 0, -420_000, 0, null, -420_000, currency = "USD", nativeMinor = -5_000, kind = AccountKind.CARD)
        val s = ownAndOwe(listOf(dollars, card), emptyList())
        assertEquals(840_000L, s.ownMinor)
        assertEquals(420_000L, s.oweMinor)
        assertEquals(420_000L, s.netWorthMinor)
    }

    private suspend fun spend(amount: Long, account: Long?, type: TxType = TxType.EXPENSE) =
        db.transactionDao().upsert(Transaction(amountMinor = amount, type = type, categoryId = if (type == TxType.EXPENSE) 1 else 2, epochDay = day, accountId = account))

    /** Every total the app shows has to agree: each breakdown ends at its balance, and net worth only moves by income less spending. */
    private suspend fun inStep(startWorth: Long) {
        (1L..4L).forEach { addsUp(it) }
        val people = db.debtDao().getAll().openBalances()
        assertEquals(list().sumOf { it.balanceMinor } + people.sumOf { it.netMinor }, sheet().netWorthMinor)
        val entries = db.transactionDao().getAll()
        val earned = entries.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor } - entries.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
        assertEquals(startWorth + earned, sheet().netWorthMinor)
    }

    @Test fun aMonthOfMixedEntriesKeepsEveryTotalInStep() = runBlocking {
        val start = sheet().netWorthMinor // ₹85,000
        spend(120_000, 1) // ₹1,200 from the bank
        inStep(start)
        spend(250_000, 3) // ₹2,500 on the card
        inStep(start)
        notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership") // ₹3,000 to pay later
        inStep(start)
        notPaidYet(TxType.INCOME, 5_000_000, "Client") // ₹50,000 fees to come
        inStep(start)
        // A ₹1,800 dinner from the bank, split with Nick: your ₹1,200 is spending, his ₹600 is owed.
        val dinner = spend(120_000, 1)
        db.debtDao().upsert(Debt(person = "Nick", amountMinor = 60_000, accountId = 1, splitOf = dinner, epochDay = day))
        inStep(start)
        db.debtDao().upsert(Debt(person = "Asha", amountMinor = -100_000, accountId = 2, epochDay = day)) // borrowed ₹1,000 in cash
        inStep(start)
        db.transferDao().upsert(Transfer(fromAccountId = 1, toAccountId = 3, amountMinor = 1_000_000, epochDay = day)) // ₹10,000 off the card
        inStep(start)
        planning.settleUp("Bike dealership", 100_000, accountId = 2, chosen = true, epochDay = day) // ₹1,000 of the bill, in cash
        inStep(start)
        planning.settleUp("Client", 2_000_000, accountId = 1, chosen = true, epochDay = day) // ₹20,000 of the fees in
        inStep(start)
        planning.settleUp("Nick", 60_000, accountId = 2, chosen = true, epochDay = day) // Nick pays his share in cash
        inStep(start)

        assertEquals(10_700_000L, balance(1)) // 1,00,000 − 1,200 − 1,200 − 600 − 10,000 + 20,000
        assertEquals(560_000L, balance(2)) // 5,000 + 1,000 − 1,000 + 600
        assertEquals(-1_250_000L, balance(3)) // −20,000 − 2,500 + 10,000
        val s = sheet()
        assertEquals(14_260_000L, s.ownMinor) // accounts + Client's ₹30,000 still to come
        assertEquals(1_550_000L, s.oweMinor) // card ₹12,500 + bike ₹2,000 + Asha ₹1,000
        assertEquals(12_710_000L, s.netWorthMinor) // 85,000 − 7,900 spent + 50,000 earned
        // Only the bill still to pay comes off Safe to spend; Asha's loan is already in the cash.
        assertEquals(200_000L, db.debtDao().getAll().billsToPay())
        assertEquals(10_010_000L - 200_000, list().availableFor(BudgetPlan(), db.debtDao().getAll().billsToPay()))
    }

    @Test fun payingABillToSomeoneYouLentToSettlesBothWays() = runBlocking {
        val start = sheet().netWorthMinor
        db.debtDao().upsert(Debt(person = "Ravi", amountMinor = 50_000, accountId = 1, epochDay = day)) // lent ₹500 from the bank
        notPaidYet(TxType.EXPENSE, 300_000, "Ravi") // his ₹3,000 repair, not paid yet
        inStep(start)
        planning.settleUp("Ravi", 250_000, accountId = 2, chosen = true, epochDay = day) // pay him the ₹2,500 difference
        inStep(start)
        assertEquals(250_000L, balance(2))
        assertEquals(0L, db.debtDao().getAll().billsToPay())
        assertTrue(db.debtDao().getAll().openBalances().none { it.person == "Ravi" })
    }

    @Test fun settlingMoreThanIsOwedOnlySettlesWhatsOwed() = runBlocking {
        notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        planning.settleUp("Bike dealership", 900_000, accountId = 2, chosen = true, epochDay = day)
        assertEquals(200_000L, balance(2)) // ₹5,000 − ₹3,000, not − ₹9,000
        assertEquals(0L, db.debtDao().getAll().billsToPay())
    }

    @Test fun payingABillNowOrLaterGivesTheSameMonthEnd() = runBlocking {
        val today = java.time.LocalDate.ofEpochDay(day)
        fun items() = runBlocking { db.transactionDao().getAll() }
        fun total() = runBlocking { list().filterNot { it.outOfTotal }.sumOf { it.balanceMinor } }
        val bill = notPaidYet(TxType.EXPENSE, 300_000, "Bike dealership")
        val later = forecastMonthEnd(total() - db.debtDao().getAll().billsToPay(), items(), emptyList(), today)
        // The same bill paid from the bank on the day.
        db.debtDao().deleteUnpaidFor(bill)
        db.transactionDao().upsert(db.transactionDao().getById(bill)!!.copy(accountId = 1))
        val now = forecastMonthEnd(total() - db.debtDao().getAll().billsToPay(), items(), emptyList(), today)
        assertEquals(now, later)
    }
}
