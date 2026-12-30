package org.openstrap.app.data

import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import org.openstrap.core.scores.Weeks as SharedWeeks

/**
 * What "a week" is everywhere in the app (decision 7 in presentation's `Units`): it starts on the phone's locale's
 * first day, Monday on most phones outside the Americas and Sunday in the US. Rewards, history, recovery, Today, the
 * charts and the widgets all ask here, so "this week" is the same week on every screen. It lives in data because the
 * data package groups by week too. The days themselves come from the shared [SharedWeeks].
 */
object Weeks {
    const val DAYS = SharedWeeks.DAYS

    /** The first day of the week in [locale]. */
    fun firstDay(locale: Locale = Locale.getDefault()): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

    /** The first day of [date]'s week: [date] itself when it's [firstDay]. */
    fun start(date: LocalDate, firstDay: DayOfWeek = firstDay()): LocalDate =
        SharedWeeks.start(date.toKotlinLocalDate(), firstDay.toKotlinDayOfWeek()).toJavaLocalDate()

    /** The last day of [date]'s week. */
    fun end(date: LocalDate, firstDay: DayOfWeek = firstDay()): LocalDate =
        SharedWeeks.end(date.toKotlinLocalDate(), firstDay.toKotlinDayOfWeek()).toJavaLocalDate()

    /** The seven days of [date]'s week, first to last. */
    fun days(date: LocalDate, firstDay: DayOfWeek = firstDay()): List<LocalDate> =
        SharedWeeks.days(date.toKotlinLocalDate(), firstDay.toKotlinDayOfWeek()).map { it.toJavaLocalDate() }
}
