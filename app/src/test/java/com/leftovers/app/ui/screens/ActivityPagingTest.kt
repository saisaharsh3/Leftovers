package com.leftovers.app.ui.screens

import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

class ActivityPagingTest {
    private fun entry(id: Long, day: LocalDate, splitOf: Long? = null) = TransactionItem(
        id = id, amountMinor = 100, type = TxType.EXPENSE, categoryId = 1, epochDay = day.toEpochDay(), note = "", createdAt = 0,
        categoryName = "Food", categoryEmoji = "food", categoryColor = 0, accountId = null, receiptPath = null, splitOf = splitOf,
    )

    private val start = LocalDate.of(2026, 12, 3)

    @Test fun wholeDaysUpToTheLimit() {
        // 60 days of 3 entries: 100 entries means 34 days (the day crossing 100 is kept whole).
        val groups = (0 until 60).map { d -> DayGroup(start.minusDays(d.toLong()), (0 until 3).map { entry(d * 10L + it, start.minusDays(d.toLong())) }) }
        val first = firstEntries(groups, 100)
        assertEquals(34, first.size)
        assertEquals(102, first.sumOf { it.items.size })
        assertSame(groups, firstEntries(groups, 200))
    }

    @Test fun oneLongListKeepsABillsPartsWithIt() {
        val day = start
        val items = (1L..99L).map { entry(it, day) } + entry(100, day) + entry(101, day, splitOf = 100) + entry(102, day, splitOf = 100) + entry(103, day)
        val first = firstEntries(listOf(DayGroup(day, items, "Highest first")), 100)
        assertEquals((1L..102L).toList(), first.single().items.map { it.id })
    }
}
