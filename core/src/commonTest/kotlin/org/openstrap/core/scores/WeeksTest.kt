package org.openstrap.core.scores

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeeksTest {
    private val dstStart = LocalDate(2026, 3, 29)
    private val dstEnd = LocalDate(2026, 10, 25)

    @Test
    fun theWeekHoldsTheDay() {
        for (first in DayOfWeek.entries) {
            for (date in listOf(dstStart, dstEnd, LocalDate(2026, 1, 1), LocalDate(2026, 12, 31), LocalDate(2028, 2, 29))) {
                val start = Weeks.start(date, first)
                assertEquals(first, start.dayOfWeek)
                assertTrue(start <= date && date < start.plus(7, DateTimeUnit.DAY))
                assertEquals(start.plus(6, DateTimeUnit.DAY), Weeks.end(date, first))
                assertEquals(List(7) { start.plus(it, DateTimeUnit.DAY) }, Weeks.days(date, first))
            }
        }
    }

    @Test
    fun clockChangeSundays() {
        // Both are Sundays: the first day of a US week, the last of a German one.
        assertEquals(dstStart, Weeks.start(dstStart, DayOfWeek.SUNDAY))
        assertEquals(LocalDate(2026, 3, 23), Weeks.start(dstStart, DayOfWeek.MONDAY))
        assertEquals(dstEnd, Weeks.end(dstEnd, DayOfWeek.MONDAY))
        assertEquals(LocalDate(2026, 10, 31), Weeks.end(dstEnd, DayOfWeek.SUNDAY))
    }
}
