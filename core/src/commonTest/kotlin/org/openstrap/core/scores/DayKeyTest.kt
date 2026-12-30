package org.openstrap.core.scores

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Stored days as dates (item 17): the key, and old keys read back as dates. */
class DayKeyTest {
    private val zones = listOf("Asia/Dubai", "Europe/London", "America/New_York", "Pacific/Auckland", "Asia/Kathmandu", "America/Santiago")
        .map(::zone)

    private fun zone(id: String) = TimeZoneContext.System.get(id)

    private fun LocalDate.plusDays(days: Int) = plus(days, DateTimeUnit.DAY)

    @Test
    fun aKeyIsTheDatesUtcMidnightTheSameInEveryZone() {
        val d = LocalDate(2026, 11, 3)
        assertEquals(Instant.parse("2026-11-03T00:00:00Z").epochSeconds, DayKey.of(d))
        assertEquals(d, DayKey.date(DayKey.of(d)))
        assertEquals(LocalDate(1969, 12, 31), DayKey.date(-1))
    }

    @Test
    fun anOldKeyComesBackAsItsOwnDateInTheZoneItWasWrittenInEveryDayOf2026() {
        for (zone in zones) {
            var d = LocalDate(2026, 1, 1)
            while (d.year == 2026) {
                assertEquals(d, DayKey.fromLegacy(DayKey.legacyMidnight(d, zone), zone), "$d in $zone")
                d = d.plusDays(1)
            }
        }
    }

    @Test
    fun aSkippedMidnightsFirstMomentIsThatDay() {
        // Santiago springs forward at midnight on 6 September 2026: the day starts at 01:00.
        val santiago = zone("America/Santiago")
        val d = LocalDate(2026, 9, 6)
        assertEquals(d, DayKey.fromLegacy(Days.start(d, santiago), santiago))
    }

    @Test
    fun anOldKeyFromAnotherZoneRoundsToTheNearestMidnightADayOffAt12HoursOrMore() {
        val d = LocalDate(2026, 1, 15)
        // 9 hours: Dubai's midnight is 15:00 the day before in New York, which rounds up.
        assertEquals(d, DayKey.fromLegacy(Days.start(d, zone("Asia/Dubai")), zone("America/New_York")))
        // And New York's midnight is 09:00 in Dubai, which rounds down.
        assertEquals(d, DayKey.fromLegacy(Days.start(d, zone("America/New_York")), zone("Asia/Dubai")))
        // 13 hours: Auckland's midnight is 11:00 the day before in London.
        val auckland = Days.start(d, zone("Pacific/Auckland"))
        assertEquals(d.minus(1, DateTimeUnit.DAY), DayKey.fromLegacy(auckland, zone("Europe/London")))
        // Exactly 12 hours: noon rounds up, to the right date.
        assertEquals(d, DayKey.fromLegacy(Days.start(d, zone("+12:00")), TimeZone.UTC))
    }

    @Test
    fun aRecordsOwnOffsetSaysItsDay() {
        val t = Instant.parse("2026-01-15T22:30:00Z").epochSeconds
        assertEquals(LocalDate(2026, 1, 16), DayKey.dayOf(t, zone("+04:00")))
        assertEquals(LocalDate(2026, 1, 15), DayKey.dayOf(t, zone("-05:00")))
    }

    @Test
    fun theDatesInASpanOfMomentsAreThoseWhoseMidnightIsInIt() {
        val kathmandu = zone("Asia/Kathmandu")
        val d = LocalDate(2026, 10, 30)
        val midnight = Days.start(d, kathmandu)
        assertEquals<ClosedRange<LocalDate>>(d..d.plusDays(2), DayKey.datesIn(midnight, Days.start(d.plusDays(2), kathmandu), kathmandu))
        // From just after a midnight, that day's midnight isn't in it.
        val after = DayKey.datesIn(midnight + 1, Days.start(d.plusDays(2), kathmandu) + 3600, kathmandu)
        assertEquals<ClosedRange<LocalDate>>(d.plusDays(1)..d.plusDays(2), after)
        assertTrue(DayKey.datesIn(midnight + 1, midnight + 3600, kathmandu).isEmpty())
    }
}
