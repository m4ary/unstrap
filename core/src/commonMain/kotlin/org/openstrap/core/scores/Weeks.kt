package org.openstrap.core.scores

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * The seven days a date's week holds. Which day a week starts on follows the phone's language and region, so each phone
 * says which.
 */
object Weeks {
    const val DAYS = 7

    /** The first day of [date]'s week: [date] itself when it's [firstDay]. */
    fun start(date: LocalDate, firstDay: DayOfWeek): LocalDate =
        date.minus((date.dayOfWeek.isoDayNumber - firstDay.isoDayNumber).mod(DAYS), DateTimeUnit.DAY)

    /** The last day of [date]'s week. */
    fun end(date: LocalDate, firstDay: DayOfWeek): LocalDate = start(date, firstDay).plus(DAYS - 1, DateTimeUnit.DAY)

    /** The seven days of [date]'s week, first to last. */
    fun days(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> =
        start(date, firstDay).let { s -> List(DAYS) { s.plus(it, DateTimeUnit.DAY) } }
}
