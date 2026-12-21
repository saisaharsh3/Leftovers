package com.leftovers.app.ui.screens

import com.leftovers.app.data.Debt
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TxType
import com.leftovers.app.data.cameIn
import com.leftovers.app.data.movedMoney
import com.leftovers.app.data.movedTitle
import com.leftovers.app.data.moves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Money lent, borrowed and paid back shows in Activity and Home's Recent, never as spending or income. Made-up data. */
class LoansShownTest {
    private fun debt(id: Long, amount: Long, day: Long, at: Long = day, repayment: Boolean = false, splitOf: Long? = null, unpaid: Boolean = false, pending: Int = 0) =
        Debt(id = id, person = " Ravi ", amountMinor = amount, epochDay = day, createdAt = at, repayment = repayment, splitOf = splitOf, unpaid = unpaid, pending = pending)

    private fun entry(id: Long, day: Long, at: Long = day, splitOf: Long? = null) = TransactionItem(
        id = id, amountMinor = 100_00, type = TxType.EXPENSE, categoryId = 1, epochDay = day, note = "", createdAt = at,
        categoryName = "Food", categoryEmoji = "food", categoryColor = 0, accountId = 1, receiptPath = null, splitOf = splitOf,
    )

    @Test fun eachWayReadsAndSignsRight() {
        val lent = debt(1, 500_00, 10)
        assertEquals("Lent to Ravi", lent.movedTitle)
        assertFalse(lent.cameIn) // −₹500: it left you
        val borrowed = debt(2, -2_000_00, 10)
        assertEquals("Borrowed from Ravi", borrowed.movedTitle)
        assertTrue(borrowed.cameIn) // +₹2,000
        val paidYou = debt(3, -500_00, 12, repayment = true)
        assertEquals("Ravi paid you back", paidYou.movedTitle)
        assertTrue(paidYou.cameIn)
        val paidThem = debt(4, 2_000_00, 12, repayment = true)
        assertEquals("Paid Ravi back", paidThem.movedTitle)
        assertFalse(paidThem.cameIn)
    }

    @Test fun onlyMoneyThatChangedHands() {
        assertTrue(debt(1, 500_00, 10).movedMoney)
        assertFalse(debt(2, 300_00, 10, splitOf = 7).movedMoney) // a share of a split bill: the bill is the entry
        assertFalse(debt(3, -800_00, 10, splitOf = 8, unpaid = true).movedMoney) // a bill not paid yet
        assertFalse(debt(4, 0, 10, pending = 1).movedMoney) // an amount not known yet
        assertTrue(debt(5, -300_00, 11, repayment = true).movedMoney) // someone paying their share back
    }

    @Test fun newestFirst() {
        val list = listOf(debt(1, 500_00, 10, at = 5), debt(2, 100_00, 12, at = 1), debt(3, 200_00, 10, at = 9), debt(4, 100_00, 11, splitOf = 3))
        assertEquals(listOf(2L, 3L, 1L), list.moves().map { it.id })
    }

    @Test fun payingABillLaterIsntALoan() {
        // A ₹3,000 bill to the dealer not paid yet, then paid from Cash (an older version didn't mark the payment).
        val bill = Debt(id = 1, person = "Bike dealership", amountMinor = -3_000_00, epochDay = 5, splitOf = 40, unpaid = true)
        val paid = Debt(id = 2, person = "bike dealership ", amountMinor = 3_000_00, epochDay = 6, repayment = true, note = "Paid", accountId = 1)
        // Ravi borrowed and paid back: both shown.
        val lent = Debt(id = 3, person = "Ravi", amountMinor = 500_00, epochDay = 4)
        val back = Debt(id = 4, person = "Ravi", amountMinor = -500_00, epochDay = 7, repayment = true)
        assertEquals(listOf(4L, 3L), listOf(bill, paid, lent, back).moves().map { it.id })
    }

    @Test fun recentPutsThemAmongEntriesByDate() {
        // Entries on days 12, 10 and 8 share a card; a loan on day 11 falls between the first two.
        val cards = billCards(listOf(entry(1, 12), entry(2, 10), entry(3, 8)), emptyMap(), oneBill = true)
        assertEquals(1, cards.size)
        val pieces = withLoans(cards, listOf(debt(9, 500_00, 11)))
        assertEquals(3, pieces.size)
        assertEquals(listOf(1L), (pieces[0] as RecentPiece.Bills).lines.map { (it as BillLine.Entry).item.id })
        assertEquals(listOf(9L), (pieces[1] as RecentPiece.Loans).debts.map { it.id })
        assertEquals(listOf(2L, 3L), (pieces[2] as RecentPiece.Bills).lines.map { (it as BillLine.Entry).item.id })
    }

    @Test fun sameDayGoesByWhenAdded() {
        val cards = billCards(listOf(entry(1, 10, at = 300), entry(2, 10, at = 100)), emptyMap(), oneBill = true)
        val pieces = withLoans(cards, listOf(debt(9, 500_00, 10, at = 400), debt(8, 200_00, 10, at = 200), debt(7, 50_00, 9)))
        val order = pieces.flatMap { p -> if (p is RecentPiece.Loans) p.debts.map { "d${it.id}" } else (p as RecentPiece.Bills).lines.map { "e${(it as BillLine.Entry).item.id}" } }
        assertEquals(listOf("d9", "e1", "d8", "e2", "d7"), order)
    }

    @Test fun aSplitBillStaysWhole() {
        // A bill with its part under it; a loan added between them in time still goes before the bill, not inside it.
        val cards = billCards(listOf(entry(1, 10, at = 100), entry(2, 10, at = 300, splitOf = 1)), emptyMap(), oneBill = true)
        val pieces = withLoans(cards, listOf(debt(9, 500_00, 10, at = 200)))
        val bill = pieces.filterIsInstance<RecentPiece.Bills>().single()
        assertEquals(listOf(1L, 2L), bill.lines.map { (it as BillLine.Entry).item.id })
        assertEquals(2, pieces.size)
    }

    @Test fun noLoansLeavesTheCardsAsTheyAre() {
        val cards = billCards(listOf(entry(1, 12), entry(2, 10)), emptyMap(), oneBill = true)
        val pieces = withLoans(cards, emptyList())
        assertEquals(listOf(RecentPiece.Bills(cards.single())), pieces)
    }
}
