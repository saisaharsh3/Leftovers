package com.leftovers.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Upgrades a database from older versions to the current one and checks that Room accepts the result
 * (every table and column as the app expects) and that existing data survives.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    // A full path: Room's test driver compares names with "/" and so misses on Windows.
    private val name get() = InstrumentationRegistry.getInstrumentation().targetContext.getDatabasePath("migration-test").absolutePath

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java, emptyList(), FrameworkSQLiteOpenHelperFactory())

    @Test fun upgradesFromVersion2KeepingData() {
        helper.createDatabase(name, 2).apply {
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor) VALUES (1, 'Food', 'food', 1, 'EXPENSE', NULL)")
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor) VALUES (2, 'Gifts', 'gift', 1, 'INCOME', NULL)")
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor) VALUES (3, 'Salary', 'briefcase', 1, 'INCOME', NULL)")
            execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, epochDay, note, createdAt) VALUES (1, 25000, 'EXPENSE', 1, 20000, 'Lunch', 0)")
            execSQL(
                "INSERT INTO recurring (id, name, amountMinor, type, categoryId, dayOfMonth, startMonth, lastPostedMonth, active) " +
                    "VALUES (1, 'Netflix', 64900, 'EXPENSE', 1, 12, '2026-01', NULL, 1)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(name, 28, true, *ALL_MIGRATIONS)

        db.query("SELECT amountMinor, note, accountId FROM transactions WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(25000L, it.getLong(0))
            assertEquals("Lunch", it.getString(1))
            // v4 put existing entries in the Cash account.
            assertEquals(1L, it.getLong(2))
        }
        db.query("SELECT name, addsToBudget FROM categories WHERE type = 'INCOME' ORDER BY id").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(1)) // Gifts add to the budget
            it.moveToNext()
            assertEquals(0, it.getInt(1)) // Salary doesn't
        }
        db.query("SELECT everyMonths FROM recurring WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0)) // existing subscriptions stay monthly
        }
        db.query("SELECT COUNT(*) FROM debts").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test fun eachStepFromVersion5Validates() {
        helper.createDatabase(name, 5).close()
        helper.runMigrationsAndValidate(name, 6, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 7, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 8, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 9, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 10, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 11, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 12, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 13, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 14, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 15, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 16, true, *ALL_MIGRATIONS).close()
        helper.runMigrationsAndValidate(name, 17, true, *ALL_MIGRATIONS).close()
    }

    @Test fun version30AddsWaitingSubscriptionsAndDetailsKeepingData() {
        helper.createDatabase(name, 29).apply {
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor, addsToBudget, bucket, hidden) VALUES (1, 'Home', 'house', 1, 'EXPENSE', NULL, 0, NULL, 0)")
            execSQL("INSERT INTO recurring (id, name, amountMinor, type, categoryId, dayOfMonth, startMonth, lastPostedMonth, active, everyMonths) VALUES (1, 'Rent', 1800000, 'EXPENSE', 1, 1, '2026-01', NULL, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 30, true, *ALL_MIGRATIONS)
        db.query("SELECT name, manual FROM recurring WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Rent", it.getString(0))
            assertEquals(0, it.getInt(1)) // existing subscriptions still log themselves
        }
    }

    @Test fun version31AddsAnEmptyShoppingListKeepingData() {
        helper.createDatabase(name, 30).apply {
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor, addsToBudget, bucket, hidden) VALUES (1, 'Food', 'utensils', 1, 'EXPENSE', NULL, 0, NULL, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 31, true, *ALL_MIGRATIONS)
        db.query("SELECT COUNT(*) FROM shopping_items").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT name FROM categories WHERE id = 1").use { it.moveToFirst(); assertEquals("Food", it.getString(0)) }
    }

    @Test fun version32RemembersWhatWasBoughtKeepingTheList() {
        helper.createDatabase(name, 31).apply {
            execSQL("INSERT INTO shopping_items (id, name, quantity, unit, rateMinor, link, inCart, position, createdAt) VALUES (1, 'Rice', 2.0, 'kg', 6000, NULL, 0, 0, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 32, true, *ALL_MIGRATIONS)
        db.query("SELECT name, boughtAt FROM shopping_items WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Rice", it.getString(0))
            assertTrue(it.isNull(1)) // still on the list
        }
    }

    @Test fun version33KeepsTransfersAndAddsRepeatingOnes() {
        helper.createDatabase(name, 32).apply {
            execSQL("INSERT INTO accounts (id, name, icon, color, openingMinor, createdAt, smsDigits, currency, openingNative, outOfBudget, outOfTotal, position) VALUES (1, 'Bank', 'landmark', 0, 0, 0, NULL, NULL, NULL, 0, 0, 0)")
            execSQL("INSERT INTO accounts (id, name, icon, color, openingMinor, createdAt, smsDigits, currency, openingNative, outOfBudget, outOfTotal, position) VALUES (2, 'Savings', 'piggy', 0, 0, 0, NULL, NULL, NULL, 0, 0, 1)")
            execSQL("INSERT INTO transfers (id, fromAccountId, toAccountId, amountMinor, epochDay, note, createdAt) VALUES (1, 1, 2, 500000, 20000, 'Savings', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 33, true, *ALL_MIGRATIONS)
        db.query("SELECT amountMinor, fromNativeMinor, toNativeMinor FROM transfers WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(500000L, it.getLong(0))
            assertTrue(it.isNull(1))
            assertTrue(it.isNull(2))
        }
        db.query("SELECT COUNT(*) FROM repeating_transfers").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test fun version35MakesEveryAccountCashAndNothingUnpaid() {
        helper.createDatabase(name, 34).apply {
            execSQL("INSERT INTO accounts (id, name, icon, color, openingMinor, createdAt, smsDigits, currency, openingNative, outOfBudget, outOfTotal, position) VALUES (1, 'Bank', 'landmark', 0, 500000, 0, NULL, NULL, NULL, 0, 0, 0)")
            execSQL("INSERT INTO debts (id, person, amountMinor, note, epochDay, settled, createdAt, receiptPath, accountId, repayment, splitOf, pending, settledOn, sharedId) VALUES (1, 'Nick', 30000, '', 20000, 0, 1, NULL, 1, 0, NULL, 0, NULL, NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 35, true, *ALL_MIGRATIONS)
        db.query("SELECT kind, openingMinor FROM accounts WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("cash", it.getString(0))
            assertEquals(500000L, it.getLong(1))
        }
        db.query("SELECT unpaid, amountMinor FROM debts WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
            assertEquals(30000L, it.getLong(1))
        }
    }

    @Test fun version40PutsNothingInABagKeepingEntries() {
        helper.createDatabase(name, 39).apply {
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor) VALUES (1, 'Food', 'food', 1, 'EXPENSE', NULL)")
            execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, epochDay, note, createdAt) VALUES (1, 25000, 'EXPENSE', 1, 20000, 'Lunch', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 40, true, *ALL_MIGRATIONS)
        db.query("SELECT amountMinor, bag FROM transactions WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(25000L, it.getLong(0))
            assertTrue(it.isNull(1))
        }
    }

    @Test fun version41PricesGoalsAndShoppingInTheAppsCurrency() {
        helper.createDatabase(name, 40).apply {
            execSQL("INSERT INTO goals (id, name, emoji, color, targetMinor, targetMonth, createdAt) VALUES (1, 'Laptop', 'laptop', 1, 29900, '2027-06', 0)")
            execSQL("INSERT INTO shopping_items (id, name, quantity, unit, rateMinor, inCart, position, createdAt) VALUES (1, 'Milk', 1.0, '', 3000, 0, 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 41, true, *ALL_MIGRATIONS)
        db.query("SELECT targetMinor, currency FROM goals WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(29900L, it.getLong(0))
            assertTrue(it.isNull(1))
        }
        db.query("SELECT rateMinor, currency FROM shopping_items WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(3000L, it.getLong(0))
            assertTrue(it.isNull(1))
        }
    }

    @Test fun version42KeepsBalancesAndAddsCorrections() {
        helper.createDatabase(name, 41).apply {
            execSQL("INSERT INTO accounts (id, name, icon, color, openingMinor, createdAt, smsDigits, currency, openingNative, outOfBudget, outOfTotal, position) VALUES (1, 'Bank', 'landmark', 0, 500000, 0, NULL, NULL, NULL, 0, 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 42, true, *ALL_MIGRATIONS)
        db.execSQL("INSERT INTO balance_corrections (accountId, amountMinor, epochDay, note, createdAt) VALUES (1, -14500, 20000, 'Missed', 0)")
        db.query("SELECT openingMinor, (SELECT SUM(amountMinor) FROM balance_corrections WHERE accountId = 1) FROM accounts WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(500000L, it.getLong(0))
            assertEquals(-14500L, it.getLong(1))
        }
    }

    @Test fun version43KeepsEntriesForJustTheirDay() {
        helper.createDatabase(name, 42).apply {
            execSQL("INSERT INTO categories (id, name, emoji, color, type, budgetMinor, addsToBudget, bucket, hidden) VALUES (1, 'Food', 'utensils', 1, 'EXPENSE', NULL, 0, NULL, 0)")
            execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, epochDay, note, createdAt) VALUES (1, 210000, 'EXPENSE', 1, 20000, 'Groceries', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 43, true, *ALL_MIGRATIONS)
        db.query("SELECT amountMinor, lastsDays FROM transactions WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(210000L, it.getLong(0))
            assertEquals(1, it.getInt(1))
        }
        db.execSQL("INSERT INTO deleted_transactions (id, amountMinor, type, categoryId, epochDay, note, createdAt, deletedAt, lastsDays) VALUES (2, 70000, 'EXPENSE', 1, 20000, '', 0, 0, 7)")
        db.query("SELECT lastsDays FROM deleted_transactions WHERE id = 2").use { it.moveToFirst(); assertEquals(7, it.getInt(0)) }
    }

    @Test fun version44KeepsMoneyOwedAsNotPaidFor() {
        helper.createDatabase(name, 43).apply {
            execSQL("INSERT INTO debts (id, person, amountMinor, note, epochDay, settled, createdAt, repayment, pending, unpaid) VALUES (1, 'Bike shop', -50000, 'Service', 20000, 0, 0, 0, 0, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 44, true, *ALL_MIGRATIONS)
        db.query("SELECT amountMinor, unpaid, paidFor FROM debts WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(-50000L, it.getLong(0))
            assertEquals(1, it.getInt(1))
            assertEquals(0, it.getInt(2))
        }
    }
}
