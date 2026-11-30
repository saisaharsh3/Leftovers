package com.leftovers.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Locale

class MoneyFormatTest {
    @Test fun letterSymbolGetsASpace() {
        Locale.setDefault(Locale.US)
        val aed = Money("AED")
        assertEquals("AED 250", aed.format(25_000))
        assertEquals("AED", aed.label)
    }

    @Test fun signSymbolStaysAttached() {
        Locale.setDefault(Locale.US)
        assertEquals("$12.50", Money("USD").format(1_250))
        assertFalse(Money("INR").format(10_000_000).contains("₹ "))
        assertEquals("₹ INR", Money("INR").label)
    }

    @Test fun wholeAmountsRoundTheSameWayEitherSign() {
        val usd = Money("USD")
        assertEquals("$13", usd.formatWhole(1_250))
        assertEquals("-$13", usd.formatWhole(-1_250))
        assertEquals("$12", usd.formatWhole(1_249))
    }

    // #88: euros and dollars with their cents everywhere, headline numbers too.
    @Test fun exactAmountsKeepTheirCents() {
        Locale.setDefault(Locale.US)
        val usd = Money("USD", exact = true)
        assertEquals("$1,607.40", usd.formatWhole(160_740))
        assertEquals("$12.00", usd.format(1_200))
        assertEquals("-$12.50", usd.formatWhole(-1_250))
        // A currency without cents stays whole.
        assertEquals("¥1,200", Money("JPY", exact = true).format(120_000))
    }
}
