package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A group's name changed (#102): all its entries go with it, a taken name joins the two, and Undo parts them again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GroupRenameTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TransactionRepository

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao())
        db.categoryDao().upsert(Category(1, "Food", "utensils", 0, TxType.EXPENSE, null))
        // A ₹900 dinner with ₹300 of it drinks, and a ₹500 taxi, on a trip; ₹2,000 of shopping in "Goa".
        repo.saveTransaction(Transaction(1, 600_00, TxType.EXPENSE, 1, 20_000, "Dinner", bag = "Trip"))
        repo.saveTransaction(Transaction(2, 300_00, TxType.EXPENSE, 1, 20_000, "Drinks", splitOf = 1, bag = "Trip"))
        repo.saveTransaction(Transaction(3, 500_00, TxType.EXPENSE, 1, 20_001, "Taxi", bag = "Trip"))
        repo.saveTransaction(Transaction(4, 2_000_00, TxType.EXPENSE, 1, 20_002, "Shopping", bag = "Goa"))
        repo.saveTransaction(Transaction(5, 80_00, TxType.EXPENSE, 1, 20_002, "Tea"))
        Unit
    }

    @After fun tearDown() = db.close()

    private suspend fun bags() = repo.getAllTransactions().associate { it.id to it.bag }

    @Test fun renamingMovesEveryEntryAndItsPartsAndUndoPutsThemBack() = runBlocking {
        val undo = repo.renameBag("Trip", "Goa trip")
        assertEquals(mapOf(1L to "Goa trip", 2L to "Goa trip", 3L to "Goa trip", 4L to "Goa", 5L to null), bags())
        // What's in it is the same: ₹1,400 over 3 entries.
        assertEquals(BagTotals(3, 1_400_00, 0), repo.getAllTransactions().bagTotals("Goa trip"))
        undo()
        assertEquals(mapOf(1L to "Trip", 2L to "Trip", 3L to "Trip", 4L to "Goa", 5L to null), bags())
    }

    @Test fun aNameAlreadyTakenJoinsTheGroupsAndUndoPartsThem() = runBlocking {
        val undo = repo.renameBag("Trip", "Goa")
        // One group of 4: ₹1,400 + ₹2,000.
        assertEquals(BagTotals(4, 3_400_00, 0), repo.getAllTransactions().bagTotals("Goa"))
        assertEquals(listOf("Goa"), repo.getAllTransactions().allBags())
        undo()
        assertEquals(BagTotals(3, 1_400_00, 0), repo.getAllTransactions().bagTotals("Trip"))
        assertEquals(BagTotals(1, 2_000_00, 0), repo.getAllTransactions().bagTotals("Goa"))
    }

    @Test fun theSheetJoinsByAnyCasingAndKeepsTheOtherGroupsSpelling() {
        assertEquals("Goa", bagName("  goa ", listOf("Goa")))
        assertEquals("Goa Trip", bagName("Goa   Trip", listOf("Goa")))
    }
}
