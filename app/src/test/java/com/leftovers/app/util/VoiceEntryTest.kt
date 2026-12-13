package com.leftovers.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Entries said out loud (#98). */
class VoiceEntryTest {
    private val today = LocalDate.of(2026, 12, 13) // a Sunday
    private val categories = listOf("Food", "Food & Dining", "Groceries", "Transport", "Salary", "Coffee")
    private fun read(text: String) = VoiceEntry.read(text, categories, today)

    @Test fun amountNoteAndDay() {
        val h = read("spent 250 on coffee at Starbucks yesterday")
        assertEquals(25000L, h.amountMinor)
        assertEquals("Coffee at Starbucks", h.note)
        assertEquals(today.minusDays(1), h.date)
        assertEquals("Coffee", h.category)
        assertFalse(h.isIncome)
    }

    @Test fun currencyWordsAndSymbols() {
        assertEquals(50000L, read("I paid 500 rupees for groceries at DMart").amountMinor)
        assertEquals("Groceries at DMart", read("I paid 500 rupees for groceries at DMart").note)
        assertEquals(129950L, read("₹1,299.50 Amazon").amountMinor)
        assertEquals("Amazon", read("₹1,299.50 Amazon").note)
        assertEquals(1250000L, read("12,500 car insurance").amountMinor)
    }

    @Test fun shortForms() {
        val h = read("Uber 180")
        assertEquals(18000L, h.amountMinor)
        assertEquals("Uber", h.note)
        assertNull(h.date)
        assertNull(h.category)
    }

    @Test fun income() {
        val h = read("got 50,000 salary")
        assertTrue(h.isIncome)
        assertEquals(5000000L, h.amountMinor)
        assertEquals("Salary", h.category)
        assertEquals("Salary", h.note)
    }

    @Test fun longestCategoryWins() {
        assertEquals("Food & Dining", read("400 food and dining at Paradise").category)
        assertEquals("Food", read("400 food").category)
    }

    @Test fun days() {
        assertEquals(today.minusDays(2), read("day before yesterday 90 tea").date)
        assertEquals(today, read("today 90 tea").date)
        // The latest Friday before today.
        assertEquals(LocalDate.of(2026, 12, 11), read("last Friday 300 movie").date)
        assertEquals("Movie", read("last Friday 300 movie").note)
    }

    @Test fun noAmount() {
        val h = read("coffee at Starbucks")
        assertNull(h.amountMinor)
        assertEquals("Coffee at Starbucks", h.note)
    }
}
