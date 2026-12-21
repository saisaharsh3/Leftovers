package com.leftovers.app.data

import com.leftovers.app.util.HelpGuide
import com.leftovers.app.util.PageIntros
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one-time tips on Home, and the intro a new user sees the first time they open each page. */
class GuidanceTest {
    private fun tip(seen: Set<String> = emptySet(), entries: Int = 0, planSet: Boolean = false, owed: Boolean = false, accounts: Int = 1, detecting: Boolean = false) =
        Tips.next(seen, entries, planSet, owed, accounts, detecting)?.key

    @Test fun noTipsForABrandNewUser() = assertNull(tip())

    @Test fun eachTipComesWhenItFirstHelps() {
        assertNull(tip(entries = 4))
        assertEquals(Tips.BUDGET, tip(entries = 5))
        assertEquals(Tips.OWED, tip(entries = 1, owed = true)) // the first lent or borrowed comes first
        assertEquals(Tips.ACCOUNTS, tip(entries = 8, planSet = true))
        assertNull(tip(entries = 8, planSet = true, accounts = 2))
        assertEquals(Tips.DETECT, tip(entries = 10, planSet = true, accounts = 2))
        assertNull(tip(entries = 10, planSet = true, accounts = 2, detecting = true))
    }

    @Test fun aTipClosedNeverComesBackAndTheNextOneWaits() {
        assertEquals(Tips.ACCOUNTS, tip(seen = setOf(Tips.BUDGET), entries = 8))
        assertNull(tip(seen = setOf(Tips.BUDGET, Tips.ACCOUNTS), entries = 9))
    }

    @Test fun eachMainPageHasItsIntro() {
        mapOf(
            "home" to "home", "activity" to "activity", "insights" to "insights", "plan" to "plan",
            "accounts" to "accounts", "debts" to "debts", "subscriptions" to "subscriptions",
            "goals" to "goals", "shopping" to "shopping",
            "activity?filter=food" to "activity", "accounts/3" to "accounts",
        ).forEach { (route, key) -> assertEquals(route, key, PageIntros.forRoute(route)?.key) }
    }

    @Test fun pagesWithoutAnIntroGetNone() {
        listOf(null, "", "editor", "settings", "goals/4", "assistant?ask=hi", "notices").forEach {
            assertNull(it, PageIntros.forRoute(it))
        }
    }

    @Test fun anIntroComesOnceAndOnlyForANewUser() {
        assertEquals("plan", PageIntros.due("plan", on = true, seen = emptySet())?.key)
        assertNull(PageIntros.due("plan", on = true, seen = setOf("plan")))
        assertNull(PageIntros.due("plan", on = false, seen = emptySet())) // an install from before intros
        assertEquals("home", PageIntros.due("home", on = true, seen = setOf("plan"))?.key)
    }

    @Test fun everyIntroSaysWhatItDoesAndHow() {
        assertEquals(PageIntros.all.size, PageIntros.all.map { it.key }.toSet().size)
        PageIntros.all.forEach {
            assertTrue(it.key, it.title.isNotBlank() && it.what.isNotBlank())
            assertTrue(it.key, it.canDo.size in 2..4 && it.how.size in 2..4)
            assertTrue(it.key, HelpGuide.items.any { item -> item.place == it.place })
        }
    }

    @Test fun holdingAddIsPointedOutAfterAFewEntriesAndOnlyOnce() {
        assertFalse(Tips.showHoldAdd(emptySet(), 0))
        assertFalse(Tips.showHoldAdd(emptySet(), 2))
        assertTrue(Tips.showHoldAdd(emptySet(), 3))
        assertTrue(Tips.showHoldAdd(setOf(Tips.BUDGET), 40))
        assertFalse(Tips.showHoldAdd(setOf(Tips.HOLD_ADD), 40))
    }

    @Test fun pickingIsPointedOutAfterTheAddTipAndOnlyOnce() {
        assertFalse(Tips.showPick(emptySet(), 40)) // the tip about + comes first
        assertFalse(Tips.showPick(setOf(Tips.HOLD_ADD), 2))
        assertTrue(Tips.showPick(setOf(Tips.HOLD_ADD), 3))
        assertFalse(Tips.showPick(setOf(Tips.HOLD_ADD, Tips.PICK), 40))
        // Never both at once.
        listOf(emptySet(), setOf(Tips.HOLD_ADD), setOf(Tips.HOLD_ADD, Tips.PICK)).forEach { seen ->
            assertFalse(Tips.showHoldAdd(seen, 10) && Tips.showPick(seen, 10))
        }
    }
}
