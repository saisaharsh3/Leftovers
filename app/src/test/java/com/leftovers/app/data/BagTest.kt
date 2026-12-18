package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bags (#102): what's in one adds up right, names match, and taking entries out leaves the rest alone. */
class BagTotalsTest {
    private fun item(id: Long, amount: Long, type: TxType = TxType.EXPENSE, bag: String? = "Goa trip", splitOf: Long? = null) =
        TransactionItem(id, amount, type, 1, 20_000, "", 0, "Food", "utensils", 0, null, null, splitOf = splitOf, bag = bag)

    @Test fun spentAndReceivedAreKeptApart() {
        val items = listOf(
            item(1, 4_500_00), item(2, 1_250_50), item(3, 80_00),
            // A refund for the trip comes in; it isn't taken off what was spent.
            item(4, 300_00, TxType.INCOME),
            // Not in the bag, or in another one.
            item(5, 99_999_00, bag = null), item(6, 10_00, bag = "Party"),
        )
        assertEquals(BagTotals(count = 4, spent = 5_830_50, received = 300_00), items.bagTotals("Goa trip"))
        assertEquals(BagTotals(1, 10_00, 0), items.bagTotals("Party"))
    }

    @Test fun anEmptyOrUnknownBagIsZero() {
        assertEquals(BagTotals(0, 0, 0), emptyList<TransactionItem>().bagTotals("Goa trip"))
        assertEquals(BagTotals(0, 0, 0), listOf(item(1, 100)).bagTotals("goa trip")) // names are matched when typed, not here
    }

    @Test fun aSplitBillCountsOnceAsItsParts() {
        // ₹1,000 bill: ₹600 food (the entry) and ₹400 drinks (a part of it). Both in the bag: ₹1,000 spent, not more.
        val items = listOf(item(1, 600_00), item(2, 400_00, splitOf = 1))
        assertEquals(1_000_00L, items.bagTotals("Goa trip").spent)
    }

    @Test fun bagsInUseFullestFirst() {
        val items = listOf(item(1, 1, bag = "Party"), item(2, 1), item(3, 1), item(4, 1, bag = null))
        assertEquals(listOf("Goa trip", "Party"), items.allBags())
    }

    @Test fun typedNamesFindTheBagAlreadyThere() {
        val bags = listOf("Goa trip", "Party")
        assertEquals("Goa trip", bagName("  goa   TRIP ", bags))
        assertEquals("Wedding", bagName(" Wedding ", bags))
        assertEquals("New flat", bagName("New  flat", bags))
        assertNull(bagName("   ", bags))
        assertNull(bagName("", emptyList()))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BagStorageTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TransactionRepository

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TransactionRepository(db.transactionDao(), db.categoryDao(), db.recurringDao(), db.deletedDao())
        db.categoryDao().upsert(Category(1, "Food", "utensils", 0, TxType.EXPENSE, null))
    }

    @After fun tearDown() = db.close()

    private fun tx(id: Long, amount: Long = 250_00, splitOf: Long? = null) = Transaction(id, amount, TxType.EXPENSE, 1, 20_000, "Lunch", splitOf = splitOf)
    private suspend fun bags() = repo.getAllTransactions().associate { it.id to it.bag }

    @Test fun aSplitBillsPartsGoInWithIt() = runBlocking {
        repo.saveTransaction(tx(1, 600_00))
        repo.saveTransaction(tx(2, 400_00, splitOf = 1))
        repo.saveTransaction(tx(3))
        repo.setBag(listOf(1), "Goa trip")
        assertEquals(mapOf(1L to "Goa trip", 2L to "Goa trip", 3L to null), bags())
        assertEquals(1_000_00L, repo.getAllTransactions().bagTotals("Goa trip").spent)
    }

    @Test fun takingOutLeavesTheOthersIn() = runBlocking {
        listOf(1L, 2L, 3L).forEach { repo.saveTransaction(tx(it)) }
        repo.setBag(listOf(1, 2, 3), "Party")
        repo.setBag(listOf(2), null)
        assertEquals(mapOf(1L to "Party", 2L to null, 3L to "Party"), bags())
        assertEquals(BagTotals(2, 500_00, 0), repo.getAllTransactions().bagTotals("Party"))
    }

    @Test fun movingToAnotherBag() = runBlocking {
        listOf(1L, 2L).forEach { repo.saveTransaction(tx(it)) }
        repo.setBag(listOf(1, 2), "Party")
        repo.setBag(listOf(1), "Goa trip")
        assertEquals(mapOf(1L to "Goa trip", 2L to "Party"), bags())
    }

    @Test fun deletingAndRestoringKeepsItsBag() = runBlocking {
        repo.saveTransaction(tx(1))
        repo.setBag(listOf(1), "Goa trip")
        repo.deleteTransaction(repo.getTransaction(1)!!)
        repo.restoreDeleted(listOf(1L))
        assertEquals("Goa trip", repo.getTransaction(1)?.bag)
    }

    @Test fun manyEntriesAtOnce() = runBlocking {
        val ids = (1L..1_200L).toList()
        repo.addTransactions(ids.map { tx(it, 1_00) })
        repo.setBag(ids, "Year")
        assertEquals(BagTotals(1_200, 1_200_00, 0), repo.getAllTransactions().bagTotals("Year"))
    }
}
