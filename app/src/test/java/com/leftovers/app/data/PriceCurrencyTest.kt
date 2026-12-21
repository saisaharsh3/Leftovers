package com.leftovers.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Turning a price from one currency into another through the app's (#101). The app's is INR here; made-up rates. */
class PriceInTest {
    private val rates = mapOf("USD" to "83.2", "EUR" to "90.5")

    @Test fun throughTheAppsCurrency() {
        assertEquals(58_240L, priceIn(7_00, "USD", null, rates)) // $7 = ₹582.40
        assertEquals(7_00L, priceIn(58_240, null, "USD", rates)) // and back
        assertEquals(6_44L, priceIn(7_00, "USD", "EUR", rates)) // ₹582.40 / 90.5 = €6.435… → €6.44
        assertEquals(12_34L, priceIn(12_34, "USD", "USD", rates)) // the same currency is left alone
        assertEquals(12_34L, priceIn(12_34, null, null, emptyMap()))
    }

    @Test fun noRateNoPrice() {
        assertNull(priceIn(7_00, "AED", null, rates))
        assertNull(priceIn(7_00, null, "AED", rates))
        assertNull(priceIn(7_00, "USD", null, mapOf("USD" to "0")))
        assertNull(priceIn(7_00, "USD", null, mapOf("USD" to "abc")))
    }
}

/** A savings goal priced in dollars: saving is in rupees, held up against the target at the rate. */
class GoalCurrencyTest {
    private fun goal(target: Long, saved: Long, currency: String?, rate: String?) = GoalWithSaved(
        id = 1, name = "Laptop", emoji = "laptop", color = 0, targetMinor = target, targetMonth = LocalDate.now().plusMonths(5).let { "%d-%02d".format(it.year, it.monthValue) },
        createdAt = System.currentTimeMillis(), savedMinor = saved, currency = currency, rate = rate,
    )

    @Test fun theTargetCountsAtTheRate() {
        // $299 at ₹83.2 = ₹24,876.80; ₹12,000 saved.
        val g = goal(299_00, 12_000_00, "USD", "83.2")
        assertEquals(24_876_80L, g.homeTargetMinor)
        assertEquals(12_876_80L, g.remainingMinor)
        assertEquals(0.4824f, g.fraction, 0.0001f)
        assertFalse(g.reached)
        assertFalse(g.needsRate)
        // Six months including this one: ₹12,876.80 / 6 = ₹2,146.133… → ₹2,146.14 a month.
        assertEquals(2_146_14L, g.monthlyNeeded())
        // A rate that's gone up makes the same $299 cost more.
        assertEquals(13_116_00L, goal(299_00, 12_000_00, "USD", "84.0").remainingMinor) // $299 × 84 = ₹25,116
        assertTrue(goal(299_00, 25_000_00, "USD", "83.2").reached)
    }

    @Test fun inTheAppsCurrencyNothingChanges() {
        val g = goal(30_000_00, 12_000_00, null, null)
        assertEquals(30_000_00L, g.homeTargetMinor)
        assertEquals(18_000_00L, g.remainingMinor)
        assertEquals(0.4f, g.fraction, 0.0001f)
        assertFalse(g.needsRate)
    }

    @Test fun withoutARateItAsksForOne() {
        val g = goal(299_00, 100_00, "USD", null)
        assertTrue(g.needsRate)
        assertNull(g.homeTargetMinor)
        // Counted as it is until there's a rate, rather than as nothing.
        assertEquals(199_00L, g.remainingMinor)
    }
}

/** The shopping list with things priced in other currencies. */
class ShoppingCurrencyTest {
    private val rates = mapOf("USD" to "83.2")
    private val fmt: (Long, String?) -> String = { m, code -> (code?.let { "$it " } ?: "₹") + java.math.BigDecimal.valueOf(m, 2).stripTrailingZeros().toPlainString() }
    private val album = ShoppingItem(name = "Album", quantity = 2.0, rateMinor = 14_99, currency = "USD") // 2 × $14.99 = $29.98
    private val milk = ShoppingItem(name = "Milk", rateMinor = 30_00)

    @Test fun theTotalCountsThemAtTheirRate() {
        assertEquals(29_98L, album.totalMinor)
        assertEquals(2_494_34L, Shopping.homeTotal(album, rates)) // $29.98 × 83.2 = ₹2,494.336 → ₹2,494.34
        val sum = Shopping.sum(listOf(album, milk), rates)
        assertEquals(2_524_34L, sum.totalMinor)
        assertEquals(0, sum.unpriced)
    }

    @Test fun noRateCountsAsUnpriced() {
        val sum = Shopping.sum(listOf(album, milk, ShoppingItem(name = "Dates", rateMinor = 25_00, currency = "AED")), rates)
        assertEquals(2_524_34L, sum.totalMinor)
        assertEquals(1, sum.unpriced)
    }

    @Test fun oneEachKeepsWhatItCostThere() {
        val each = Shopping.entries(listOf(album, milk), oneEntry = false, title = "", categoryId = 4, accountId = 1, epochDay = 100, rates = rates, format = fmt)
        assertEquals(2, each.size)
        assertEquals(2_494_34L, each[0].amountMinor)
        assertEquals(29_98L, each[0].foreignMinor)
        assertEquals("USD", each[0].foreignCurrency)
        assertEquals("2 × USD 14.99 = USD 29.98", each[0].details)
        assertEquals(30_00L, each[1].amountMinor)
        assertNull(each[1].foreignCurrency)
    }

    @Test fun oneEntryKeepsTheForeignTotalOnlyWhenAllInIt() {
        val usb = ShoppingItem(name = "Cable", rateMinor = 5_00, currency = "USD")
        val one = Shopping.entries(listOf(album, usb), oneEntry = true, title = "Online", categoryId = 4, accountId = 1, epochDay = 100, rates = rates, format = fmt).single()
        assertEquals(2_494_34L + 41_600L, one.amountMinor) // $5 = ₹416
        assertEquals(34_98L, one.foreignMinor)
        assertEquals("USD", one.foreignCurrency)
        val mixed = Shopping.entries(listOf(album, milk), oneEntry = true, title = "Shop", categoryId = 4, accountId = 1, epochDay = 100, rates = rates, format = fmt).single()
        assertEquals(2_524_34L, mixed.amountMinor)
        assertNull(mixed.foreignMinor)
        assertNull(mixed.foreignCurrency)
        assertEquals("Album 2 × USD 14.99 = USD 29.98\nMilk ₹30", mixed.details)
    }

    @Test fun lastTimesPriceKeepsItsCurrency() {
        val bought = listOf(album.copy(id = 9, boughtAt = 1L))
        val again = Shopping.parse("Album", bought)!!
        assertEquals(14_99L, again.rateMinor)
        assertEquals("USD", again.currency)
        // A price typed now is in the app's currency.
        val typed = Shopping.parse("Album 900", bought)!!
        assertEquals(900_00L, typed.rateMinor)
        assertNull(typed.currency)
    }
}

/** Goals from the database get the rate for their currency from the rates kept in settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GoalRateStorageTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()

    @After fun tearDown() = db.close()

    @Test fun aGoalInDollarsComesWithItsRate() = runBlocking {
        val planning = PlanningRepository(db, flowOf(mapOf("USD" to "83.2")))
        val usd = planning.saveGoal(Goal(name = "Laptop", emoji = "laptop", color = 0, targetMinor = 299_00, targetMonth = "2027-06", currency = "USD"))
        planning.saveGoal(Goal(name = "Bike", emoji = "bike", color = 0, targetMinor = 30_000_00, targetMonth = "2027-06"))
        planning.saveDeposit(GoalDeposit(goalId = usd, amountMinor = 12_000_00, epochDay = 20_000))
        // The list is shared and replays its last value, so wait for the one with both goals and the deposit.
        val goals = kotlinx.coroutines.withTimeout(5_000) { planning.goals.first { l -> l.size == 2 && l.any { it.savedMinor > 0 } } }
        val laptop = goals.first { it.name == "Laptop" }
        assertEquals("USD", laptop.currency)
        assertEquals("83.2", laptop.rate)
        assertEquals(24_876_80L, laptop.homeTargetMinor)
        assertEquals(12_000_00L, laptop.savedMinor)
        val bike = goals.first { it.name == "Bike" }
        assertNull(bike.currency)
        assertNull(bike.rate)
        assertEquals(30_000_00L, bike.homeTargetMinor)
    }
}
