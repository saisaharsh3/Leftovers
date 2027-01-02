package com.leftovers.app.ui.screens

import com.leftovers.app.data.AccountKind
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountWordingTest {
    @Test fun oneEntryIsOneEntry() {
        assertEquals("Bank has 1 entry, so it can't be deleted. Move it to another account first", cantDeleteMessage("Bank", 1, 0))
        assertEquals("Bank has 12 entries, so it can't be deleted. Move them to another account first", cantDeleteMessage("Bank", 12, 0))
    }

    @Test fun aTransferSaysSoAndWhereToDeleteIt() {
        assertEquals("Savings has 1 transfer, so it can't be deleted. Delete it in Activity first", cantDeleteMessage("Savings", 0, 1))
        assertEquals("Savings has 3 transfers, so it can't be deleted. Delete them in Activity first", cantDeleteMessage("Savings", 0, 3))
    }

    @Test fun bothSayBoth() {
        assertEquals(
            "Cash has 1 entry and 2 transfers, so it can't be deleted. Move its entries to another account and delete the transfers in Activity first",
            cantDeleteMessage("Cash", 1, 2),
        )
        assertEquals(
            "Cash has 5 entries and 1 transfer, so it can't be deleted. Move its entries to another account and delete the transfer in Activity first",
            cantDeleteMessage("Cash", 5, 1),
        )
    }

    @Test fun anAccountInUseSaysItsStartNotNow() {
        assertEquals("What it was worth when you started tracking", openingLabel(AccountKind.INVEST))
        assertEquals("What it was worth when you started tracking", openingLabel(AccountKind.THING))
        assertEquals("Owed on it when you started tracking", openingLabel(AccountKind.CARD))
        assertEquals("Left to pay when you started tracking", openingLabel(AccountKind.LOAN))
        assertEquals("Balance when you started tracking", openingLabel(AccountKind.CASH))
    }
}
