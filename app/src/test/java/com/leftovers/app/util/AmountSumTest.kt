package com.leftovers.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountSumTest {
    @Test fun addsUp() {
        assertEquals(245_00L, AmountSum.evaluate("120+85+40"))
        assertEquals(75_50L, AmountSum.evaluate("100−24.5"))
    }

    @Test fun timesAndDivideComeFirst() {
        assertEquals(210_00L, AmountSum.evaluate("120+45×2"))
        assertEquals(110_00L, AmountSum.evaluate("100+30÷3"))
    }

    @Test fun roundsToThePaisa() {
        assertEquals(33_33L, AmountSum.evaluate("100÷3"))
        assertEquals(66_67L, AmountSum.evaluate("200÷3"))
    }

    @Test fun aTrailingOperatorUsesWhatsThere() {
        assertEquals(120_00L, AmountSum.evaluate("120+"))
        assertEquals(12_00L, AmountSum.evaluate("12."))
    }

    @Test fun noAmountWhenItCantBeWorkedOut() {
        assertNull(AmountSum.evaluate("50÷0"))
        assertNull(AmountSum.evaluate("20−50"))
        assertNull(AmountSum.evaluate(""))
        assertNull(AmountSum.evaluate("999999999×10"))
    }

    @Test fun belowZeroIsShownAsThatButIsNoAmount() {
        // 5,55,845 − 5,85,565 × 5,52,365 − 555 is far below zero: shown as that, and never saved as ₹0.
        assertEquals(-30_000L, AmountSum.signed("100−400"))
        assertNull(AmountSum.evaluate("100−400"))
        assertEquals(0L, AmountSum.signed("400−400"))
        assertEquals(0L, AmountSum.evaluate("400−400"))
        // Past the most an amount can be, either way: nothing.
        assertNull(AmountSum.signed("555845−585565×552365−555"))
        assertEquals(-99_999_999_999L, AmountSum.signed("0−999999999.99"))
        assertNull(AmountSum.signed("0−999999999.99−0.01"))
    }

    @Test fun anyNumberAlongTheSumCanBeChanged() {
        val typing = AmountSum.Parts("31649×458+", "1200", "")
        // The first number becomes the one typed; the rest wait after it, and the sum is the same.
        val first = AmountSum.select(typing, 0)
        assertEquals(AmountSum.Parts("", "31649", "×458+1200"), first)
        assertEquals(typing.whole, first.whole)
        assertEquals(AmountSum.Parts("31649×", "458", "+1200"), AmountSum.select(typing, 1))
        // Changed there, the total follows: 31,649 × 500 + 1,200.
        val changed = AmountSum.select(typing, 1).copy(current = "500")
        assertEquals(1_58_25_700_00L, AmountSum.evaluate(changed.whole))
        // Back to the last.
        assertEquals(AmountSum.Parts("31649×500+", "1200", ""), AmountSum.select(changed, 2))
        // Past the end, or below the start: unchanged.
        assertEquals(typing, AmountSum.select(typing, 3))
        assertEquals(typing, AmountSum.select(typing, -1))
    }

    @Test fun anEmptyNumberKeepsItsPlace() {
        // Just after "+", nothing typed yet: the first number can still be picked, and the gap stays where it was.
        val gap = AmountSum.Parts("120+", "", "")
        assertEquals(AmountSum.Parts("", "120", "+"), AmountSum.select(gap, 0))
        assertEquals(gap, AmountSum.select(AmountSum.select(gap, 0), 1))
        // A gap in the middle has no total until it's filled.
        assertNull(AmountSum.evaluate(AmountSum.Parts("120+", "", "×3").whole))
        assertEquals(135_00L, AmountSum.evaluate(AmountSum.Parts("120+", "5", "×3").whole))
    }

    @Test fun anOperatorTurnsIntoTheNext() {
        val p = AmountSum.Parts("100+", "20", "×3")
        assertEquals(AmountSum.Parts("100−", "20", "×3"), AmountSum.turnOperator(p, 0))
        assertEquals(AmountSum.Parts("100+", "20", "÷3"), AmountSum.turnOperator(p, 1))
        // ÷ comes round to +.
        assertEquals(AmountSum.Parts("100+", "20", "+3"), AmountSum.turnOperator(AmountSum.turnOperator(p, 1), 1))
        // 100 − 20 × 3 = 40; 100 + 20 ÷ 3 = 106.67.
        assertEquals(40_00L, AmountSum.evaluate(AmountSum.turnOperator(p, 0).whole))
        assertEquals(106_67L, AmountSum.evaluate(AmountSum.turnOperator(p, 1).whole))
    }

    @Test fun saysWhyThereIsNoTotal() {
        // The sum from a phone: 32,626 × 6,26,232 × 2,62,326 − … is far past the most an amount can be.
        assertEquals(AmountSum.Problem.TOO_BIG, AmountSum.problem("32626×626232×262326−623262−323262"))
        assertEquals(AmountSum.Problem.TOO_BIG, AmountSum.problem("0−999999999.99−0.01"))
        assertEquals(AmountSum.Problem.DIVIDE_BY_ZERO, AmountSum.problem("50÷0"))
        assertEquals(AmountSum.Problem.GAP, AmountSum.problem("120+−3"))
        // A total, even below zero, or nothing typed: no problem.
        assertNull(AmountSum.problem("100−400"))
        assertNull(AmountSum.problem("999999999.99"))
        assertNull(AmountSum.problem(""))
        assertNull(AmountSum.problem("120+"))
    }

    @Test fun readsWithSpaces() {
        assertEquals("1,200 + 45 ×", AmountSum.pretty("1200+45×") { if (it == "1200") "1,200" else it })
    }
}
