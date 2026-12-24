package com.leftovers.app.widget

import com.leftovers.app.data.RecurringItem
import com.leftovers.app.data.TxType
import com.leftovers.app.util.Money
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** What the subscriptions widget shows (#105), on Thu 24 Dec 2026. */
class SubscriptionsWidgetTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val money = Money("INR", false)
    private val locale = Locale.getDefault()

    @org.junit.After fun putLocaleBack() = Locale.setDefault(locale)

    private fun sub(
        id: Long, name: String, amount: Long, day: Int, lastPosted: String?, every: Int = 1,
        type: TxType = TxType.EXPENSE, active: Boolean = true, manual: Boolean = false, start: String = "2026-01",
    ) = RecurringItem(id, name, amount, type, 1, day, start, lastPosted, active, every, null, "Bills", "receipt", 0xFF8888FF, manual = manual)

    private val items = listOf(
        sub(1, "Netflix", 649_00, 26, "2026-11"),
        // Already charged on the 20th this month: next in January.
        sub(2, "Spotify", 119_00, 20, "2026-12"),
        // ₹1,200 a year, charged in March: ₹100 a month.
        sub(3, "Domain", 1_200_00, 5, "2026-03", every = 12, start = "2026-03"),
        // Marked paid by hand, and not paid yet for the 10th.
        sub(4, "Gym", 1_500_00, 10, "2026-11", manual = true),
        sub(5, "Mobile", 399_00, 25, "2026-11"),
        // Not on it: income, one switched off, and a one-off for a later day.
        sub(6, "Salary", 75_000_00, 1, "2026-12", type = TxType.INCOME),
        sub(7, "Old app", 99_00, 3, "2026-06", active = false),
        sub(8, "Car service", 4_000_00, 3, null, every = 0, start = "2027-01"),
    )

    @Test fun theNextToBeChargedComeFirstWithWhenInWords() {
        Locale.setDefault(Locale.UK)
        val state = subscriptionsState(items, today, money)
        assertEquals(listOf("Gym", "Mobile", "Netflix", "Spotify", "Domain"), state.rows.map { it.name })
        assertEquals(listOf("Due", "Tomorrow", "In 2 days", "20 Jan", "5 Mar"), state.rows.map { it.whenText })
        assertEquals(listOf(true, true, false, false, false), state.rows.map { it.soon })
        assertEquals(money.format(1_500_00), state.rows.first().amount)
        assertEquals(5, state.count)
    }

    @Test fun aMonthAndWhatsLeftToPayThisMonth() {
        val state = subscriptionsState(items, today, money)
        // 649 + 119 + 100 (the yearly one's share) + 1,500 + 399 = 2,767 a month.
        assertEquals(money.formatWhole(2_767_00), state.monthly)
        // Still to pay in December: Netflix 649, the gym 1,500 and Mobile 399 = 2,548. Spotify's is paid.
        assertEquals(money.formatWhole(2_548_00), state.leftThisMonth)
    }

    @Test fun nothingToShow() {
        val state = subscriptionsState(listOf(sub(6, "Salary", 75_000_00, 1, null, type = TxType.INCOME)), today, money)
        assertEquals(0, state.count)
        // Nothing left to pay: the widget says it's all paid.
        assertEquals(null, state.leftThisMonth)
    }

    @Test fun whenInWords() {
        Locale.setDefault(Locale.UK)
        assertEquals("Today", dueText(today, today))
        assertEquals("In 6 days", dueText(today.plusDays(6), today))
        assertEquals("31 Dec", dueText(today.plusDays(7), today))
        assertEquals("Due", dueText(today.minusDays(1), today))
        // A yearly one a year off shows its year.
        assertEquals("24 Dec 2027", dueText(today.plusYears(1), today))
    }
}
