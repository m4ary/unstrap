package org.openstrap.core.scores

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * A stored day: its calendar date as the epoch second of that date's UTC midnight (3 Nov is 2026-11-03T00:00Z), the
 * same in every zone (item 17, user 2026-11-03). Rows keyed by a day keep their date after the phone changes zone,
 * where a local midnight would land on another date. Moments stay epoch seconds, and [Days] keeps the bounds of a day
 * in a zone.
 */
object DayKey {
    const val SECONDS = 86_400L

    /** Half a day: an old key at or past local noon is taken as the next date's midnight ([fromLegacy]). */
    private const val HALF_DAY = SECONDS / 2

    fun of(date: LocalDate): Long = date.toEpochDays() * SECONDS

    fun date(key: Long): LocalDate = LocalDate.fromEpochDays(key.floorDiv(SECONDS))

    /** The day [epoch] falls on in [zone]: the phone's, or a record's own offset for where it happened. */
    fun dayOf(epoch: Long, zone: TimeZone): LocalDate = Days.date(epoch, zone)

    /**
     * An old key, the local midnight some zone had for its day (2.2.2 and the builds up to database version 27), as its
     * date in [zone]: the nearest local midnight, so a local time at or after noon is the next date. A key written in
     * [zone] comes back exactly, on days of 23 or 25 hours too. One written in another zone comes back right while the
     * two zones are under 12 hours apart, and a day off at 12 hours or more (Auckland to London), which can't be told
     * apart without a zone column. Migration and old backups only.
     */
    fun fromLegacy(old: Long, zone: TimeZone): LocalDate {
        val local = Instant.fromEpochSeconds(old).toLocalDateTime(zone)
        return if (local.time.toSecondOfDay() >= HALF_DAY) local.date.plus(1, DateTimeUnit.DAY) else local.date
    }

    /** [date]'s local midnight in [zone], as the old keys had it: health store ids and the backup's older columns. */
    fun legacyMidnight(date: LocalDate, zone: TimeZone): Long = Days.start(date, zone)

    /**
     * The dates whose local midnight in [zone] falls in [from, to]: what a read of moments `day BETWEEN from AND to`
     * gave when days were stored as local midnights, kept for the callers that still read a day table by a span of
     * moments. Empty when no midnight is in it.
     */
    fun datesIn(from: Long, to: Long, zone: TimeZone): ClosedRange<LocalDate> {
        val first = Days.date(from, zone).let { if (Days.start(it, zone) < from) it.plus(1, DateTimeUnit.DAY) else it }
        return first..Days.date(to, zone)
    }
}
