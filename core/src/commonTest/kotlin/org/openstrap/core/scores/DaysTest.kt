package org.openstrap.core.scores

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class DaysTest {
    private val berlin = TimeZoneContext.System.get("Europe/Berlin")

    private fun epoch(at: String) = Instant.parse(at).epochSeconds

    @Test
    fun anOrdinaryDayIs24Hours() {
        val d = LocalDate(2026, 6, 10)
        assertEquals(24 * 3600L, Days.end(d, berlin) - Days.start(d, berlin))
        assertEquals(epoch("2026-06-09T22:00:00Z"), Days.start(d, berlin))
    }

    @Test
    fun theDayTheClocksGoForwardIs23Hours() {
        val d = LocalDate(2026, 3, 29)
        val start = Days.start(d, berlin)
        assertEquals(epoch("2026-03-28T23:00:00Z"), start)
        assertEquals(23 * 3600L, Days.end(d, berlin) - start)
        // Any moment in the day gives the same bounds, its last second too.
        for (t in listOf(start, start + 2 * 3600, Days.end(d, berlin) - 1)) {
            assertEquals(start, Days.start(t, berlin))
            assertEquals(Days.end(d, berlin), Days.end(t, berlin))
            assertEquals(d, Days.date(t, berlin))
        }
        assertEquals(d.plus(1, DateTimeUnit.DAY), Days.date(Days.end(d, berlin), berlin))
    }

    @Test
    fun theDayTheClocksGoBackIs25Hours() {
        val d = LocalDate(2026, 10, 25)
        val start = Days.start(d, berlin)
        assertEquals(epoch("2026-10-24T22:00:00Z"), start)
        assertEquals(25 * 3600L, Days.end(d, berlin) - start)
        assertEquals(start, Days.start(epoch("2026-10-25T01:30:00Z"), berlin))
    }

    @Test
    fun aDayWhoseMidnightIsSkippedStartsAtItsFirstMoment() {
        // Chile moves its clocks at midnight: on the first Sunday of September 2026, 00:00 becomes 01:00.
        val santiago = TimeZoneContext.System.get("America/Santiago")
        val d = LocalDate(2026, 9, 6)
        assertEquals(LocalTime(1, 0), Instant.fromEpochSeconds(Days.start(d, santiago)).toLocalDateTime(santiago).time)
        assertEquals(23 * 3600L, Days.end(d, santiago) - Days.start(d, santiago))
    }
}
