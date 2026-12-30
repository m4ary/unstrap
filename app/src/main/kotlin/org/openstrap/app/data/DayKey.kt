package org.openstrap.app.data

import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinTimeZone
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.openstrap.core.scores.DayKey as SharedDayKey

/**
 * The shared [SharedDayKey] in `java.time`, for the code that isn't shared yet. Room stores a [LocalDate] as this key
 * ([org.openstrap.app.data.db.DayKeyConverter]).
 */
object DayKey {
    const val SECONDS = SharedDayKey.SECONDS

    fun of(date: LocalDate): Long = SharedDayKey.of(date.toKotlinLocalDate())

    fun date(key: Long): LocalDate = SharedDayKey.date(key).toJavaLocalDate()

    /** The day [epoch] falls on in the phone's [zone]. */
    fun dayOf(epoch: Long, zone: ZoneId): LocalDate = SharedDayKey.dayOf(epoch, zone.toKotlinTimeZone()).toJavaLocalDate()

    /** The day [epoch] falls on where it happened, by its own [offset]: a Health Connect record's. */
    fun dayOf(epoch: Long, offset: ZoneOffset): LocalDate = dayOf(epoch, offset as ZoneId)

    /** An old key as its date in [zone]: the nearest local midnight ([SharedDayKey.fromLegacy]). */
    fun fromLegacy(old: Long, zone: ZoneId): LocalDate = SharedDayKey.fromLegacy(old, zone.toKotlinTimeZone()).toJavaLocalDate()

    /** [date]'s local midnight in [zone], as the old keys had it: Health Connect ids and the backup's older columns. */
    fun legacyMidnight(date: LocalDate, zone: ZoneId): Long =
        SharedDayKey.legacyMidnight(date.toKotlinLocalDate(), zone.toKotlinTimeZone())

    /** The dates whose local midnight in [zone] falls in [from, to] ([SharedDayKey.datesIn]). */
    fun datesIn(from: Long, to: Long, zone: ZoneId): ClosedRange<LocalDate> =
        SharedDayKey.datesIn(from, to, zone.toKotlinTimeZone()).let { it.start.toJavaLocalDate()..it.endInclusive.toJavaLocalDate() }
}
