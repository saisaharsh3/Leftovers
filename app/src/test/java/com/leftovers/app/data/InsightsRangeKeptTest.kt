package com.leftovers.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Insights opens on the range picked last time (#100). */
class InsightsRangeKeptTest {
    private val today = LocalDate.of(2027, 1, 20)

    @Test fun pickedDatesComeBackAsPicked() {
        val picked = InsightsPeriod(PeriodKind.DATES, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 9))
        assertEquals("DATES:2026-12-10:2027-01-09", picked.rangeKey())
        val back = insightsPeriodFrom(picked.rangeKey(), today)
        assertEquals(PeriodKind.DATES, back.kind)
        assertEquals(LocalDate.of(2026, 12, 10), back.start())
        assertEquals(LocalDate.of(2027, 1, 9), back.end())
    }

    @Test fun otherLengthsOpenOnTheCurrentOne() {
        // Looking at a year two years back: next time it's this year.
        val year = InsightsPeriod(PeriodKind.YEAR, YearMonth.of(2025, 3))
        assertEquals("YEAR", year.rangeKey())
        assertEquals(InsightsPeriod(PeriodKind.YEAR, YearMonth.of(2027, 1)), insightsPeriodFrom(year.rangeKey(), today))
        assertEquals(InsightsPeriod(PeriodKind.THREE_MONTHS, YearMonth.of(2027, 1)), insightsPeriodFrom("THREE_MONTHS", today))
        assertEquals(PeriodKind.ALL, insightsPeriodFrom("ALL", today).kind)
    }

    @Test fun nothingKeptOrUnreadableIsThisMonth() {
        val month = InsightsPeriod(PeriodKind.MONTH, YearMonth.of(2027, 1))
        assertEquals(month, insightsPeriodFrom("", today))
        assertEquals(month, insightsPeriodFrom(null, today))
        assertEquals(month, insightsPeriodFrom("WEEKS", today))
        assertEquals(month, insightsPeriodFrom("DATES:2026-12-10", today))
        assertEquals(month, insightsPeriodFrom("DATES:2026-12-10:junk", today))
        assertEquals(month, insightsPeriodFrom("DATES:2027-01-09:2026-12-10", today)) // backwards
    }
}
