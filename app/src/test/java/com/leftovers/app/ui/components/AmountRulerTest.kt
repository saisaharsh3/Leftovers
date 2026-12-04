package com.leftovers.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The amount ruler: what each mark is worth grows with the amount, and every mark is a round number. */
class AmountRulerTest {
    @Test
    fun marksAtEachTierEdge() {
        assertEquals(0L, amountAt(0))
        assertEquals(10_00L, amountAt(1))
        assertEquals(1_000_00L, amountAt(100))
        assertEquals(1_100_00L, amountAt(101))
        assertEquals(10_000_00L, amountAt(190))
        assertEquals(10_500_00L, amountAt(191))
        assertEquals(1_00_000_00L, amountAt(370))
        assertEquals(1_05_000_00L, amountAt(371))
        assertEquals(10_00_000_00L, amountAt(550))
        assertEquals(10_50_000_00L, amountAt(551))
        assertEquals(1_00_00_000_00L, amountAt(730))
        assertEquals(1_05_00_000_00L, amountAt(731))
    }

    @Test
    fun everyMarkRoundTripsAndKeepsGrowing() {
        var previous = -1L
        for (m in 0..lastAmountMark) {
            val v = amountAt(m)
            assertTrue("mark $m goes up", v > previous)
            assertEquals("mark $m", m.toDouble(), amountMark(v), 1e-9)
            previous = v
        }
    }

    @Test
    fun typedAmountsSitBetweenMarks() {
        // ₹12,345: 190 marks to ₹10,000, then 2,345 / 500.
        assertEquals(190 + 2_345.0 / 500, amountMark(12_345_00), 1e-9)
        // ₹5.50 is part way to the first mark.
        assertEquals(0.55, amountMark(5_50), 1e-9)
        // Nothing below zero.
        assertEquals(0.0, amountMark(-100), 1e-9)
        assertEquals(0L, amountAt(-3))
    }

    @Test
    fun lastMarkCanStillBeTyped() {
        // Nine whole digits is the most an amount can be typed with.
        val top = amountAt(lastAmountMark)
        assertTrue(top <= 999_999_999_00L)
        assertTrue(amountAt(lastAmountMark + 1) > 999_999_999_00L)
    }
}
