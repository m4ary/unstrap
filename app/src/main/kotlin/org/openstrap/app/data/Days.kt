package org.openstrap.app.data

import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinTimeZone
import java.time.LocalDate
import java.time.ZoneId
import org.openstrap.core.scores.Days as SharedDays

/** The shared [SharedDays] in `java.time`, for the code that isn't shared yet. */
object Days {
    /** The local date [epoch] falls on in [zone]. */
    fun date(epoch: Long, zone: ZoneId): LocalDate = SharedDays.date(epoch, zone.toKotlinTimeZone()).toJavaLocalDate()

    /** The local midnight that starts [date]. */
    fun start(date: LocalDate, zone: ZoneId): Long = SharedDays.start(date.toKotlinLocalDate(), zone.toKotlinTimeZone())

    /** The local midnight after [date], the first second not in it. */
    fun end(date: LocalDate, zone: ZoneId): Long = SharedDays.end(date.toKotlinLocalDate(), zone.toKotlinTimeZone())

    /** The local midnight that starts the day [epoch] falls in. */
    fun start(epoch: Long, zone: ZoneId): Long = SharedDays.start(epoch, zone.toKotlinTimeZone())

    /** The local midnight after the day [epoch] falls in, the first second not in it. */
    fun end(epoch: Long, zone: ZoneId): Long = SharedDays.end(epoch, zone.toKotlinTimeZone())
}
