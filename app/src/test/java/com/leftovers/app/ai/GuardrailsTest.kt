package com.leftovers.app.ai

import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TxType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The app's own checks on what the assistant proposes, whatever the AI says. */
class GuardrailsTest {
    private val today = LocalDate.of(2026, 12, 4)

    private fun entry(minor: Long, type: TxType = TxType.EXPENSE) = TransactionItem(
        id = minor, amountMinor = minor, type = type, categoryId = 1, epochDay = today.toEpochDay(), note = "", createdAt = 0,
        categoryName = "", categoryEmoji = "", categoryColor = 0, accountId = null, receiptPath = null,
    )

    /** Ten expenses, the biggest ₹2,000, and one income of ₹50,000. */
    private val history = (1..10).map { entry(it * 20_000L) } + entry(5_000_000L, TxType.INCOME)

    private fun check(json: String, name: String = "add_entry", all: List<TransactionItem> = history) =
        unusualChange(name, JSONObject(json), all, today)

    @Test
    fun anUsualAmountTodayIsntFlagged() {
        assertNull(check("""{"amount": 450, "type": "expense", "date": "2026-12-04"}"""))
        // Exactly 3× the biggest is still allowed; just past it isn't.
        assertNull(check("""{"amount": 6000, "type": "expense"}"""))
        assertTrue(check("""{"amount": 6000.01, "type": "expense"}""")!!.contains("3×"))
    }

    @Test
    fun anExtraZeroIsFlagged() {
        // ₹20,000 against a biggest expense of ₹2,000: the kind of misread a bill photo gives.
        assertTrue(check("""{"amount": 20000, "type": "expense"}""")!!.contains("biggest entry"))
    }

    @Test
    fun incomeIsComparedWithIncome() {
        // Too few incomes to know what's usual: not flagged, even if big.
        assertNull(check("""{"amount": 200000, "type": "income"}"""))
        val salaries = (1..10).map { entry(5_000_000L, TxType.INCOME) }
        assertNull(check("""{"amount": 60000, "type": "income"}""", all = salaries))
        assertTrue(check("""{"amount": 150001, "type": "income"}""", all = salaries)!!.contains("biggest income"))
    }

    @Test
    fun tooLittleHistoryIsNeverFlaggedForAmount() {
        assertNull(check("""{"amount": 999999, "type": "expense"}""", all = history.take(9)))
        assertNull(check("""{"amount": 999999}""", all = emptyList()))
    }

    @Test
    fun datesAheadOrLongPastAreFlagged() {
        assertTrue(check("""{"amount": 100, "date": "2026-12-05"}""")!!.contains("still ahead"))
        assertTrue(check("""{"amount": 100, "date": "2025-12-03"}""")!!.contains("over a year ago"))
        // A year ago today is fine.
        assertNull(check("""{"amount": 100, "date": "2025-12-04"}"""))
        // A date it can't read is left to the change itself to refuse.
        assertNull(check("""{"amount": 100, "date": "soon"}"""))
    }

    @Test
    fun bothAreSaidTogether() {
        val w = check("""{"amount": 50000, "type": "expense", "date": "2027-01-01"}""")!!
        assertTrue(w.contains("3×") && w.contains("still ahead"))
    }

    @Test
    fun onlyEntriesAreChecked() {
        // A monthly budget is meant to be bigger than any one entry.
        assertNull(check("""{"amount": 90000}""", name = "set_monthly_budget"))
        assertNull(check("""{"amount": 90000}""", name = "add_transfer"))
        assertEquals(null, check("""{"amount": 90000}""", name = "delete_entry"))
        // An edit doesn't say its kind, so it's weighed against the biggest of either: here the ₹50,000 income.
        assertNull(check("""{"amount": 90000}""", name = "update_entry"))
        assertTrue(check("""{"amount": 150001}""", name = "update_entry") != null)
    }
}
