package org.openstrap.core.scores

import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinTimeZone
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Days, their stored keys and weeks were worked out with `java.time` until they moved to shared code. They have to come
 * out the same, on days the clocks change too, or a score would land on another day.
 */
class DatesJavaTimeTest {
    /** Clock changes at 1, 2 and 3 in the morning, at midnight, by half an hour, zones without any, and both date line sides. */
    private val zones = listOf(
        "Asia/Riyadh", "Asia/Kathmandu", "America/New_York", "Europe/London", "Europe/Berlin", "Australia/Lord_Howe", "America/Havana",
        "Africa/Cairo", "America/Santiago", "Asia/Beirut", "Pacific/Apia", "Pacific/Pago_Pago", "+05:30", "UTC",
    ).map(ZoneId::of)

    private val from = LocalDate.of(2025, 12, 31)

    @Test
    fun daysAreTheSameAllYear() {
        for (zone in zones) {
            val kotlin = zone.toKotlinTimeZone()
            val start = from.atStartOfDay(zone).toEpochSecond()
            for (step in 0 until 400 * 48) {
                val t = start + step * 1_800L + step % 60
                val date = Instant.ofEpochSecond(t).atZone(zone).toLocalDate()
                assertEquals(date, Days.date(t, kotlin).toJavaLocalDate(), "date of $t in $zone")
                assertEquals(date.atStartOfDay(zone).toEpochSecond(), Days.start(t, kotlin), "start of $date in $zone")
                assertEquals(date.plusDays(1).atStartOfDay(zone).toEpochSecond(), Days.end(t, kotlin), "end of $date in $zone")
                assertEquals(fromLegacy(t, zone), DayKey.fromLegacy(t, kotlin).toJavaLocalDate(), "old key $t in $zone")
            }
        }
    }

    @Test
    fun keysAndWeeksAreTheSame() {
        for (step in -800L until 800L) {
            val date = LocalDate.ofEpochDay(step * 37)
            assertEquals(date.toEpochDay() * 86_400, DayKey.of(date.toKotlinLocalDate()))
            for (first in DayOfWeek.entries) {
                val week = Weeks.start(date.toKotlinLocalDate(), first.toKotlinDayOfWeek()).toJavaLocalDate()
                assertEquals(date.with(TemporalAdjusters.previousOrSame(first)), week, "$first week of $date")
            }
        }
        for (key in listOf(-86_401L, -86_400L, -1L, 0L, 1L, 86_399L, 86_400L)) {
            assertEquals(LocalDate.ofEpochDay(Math.floorDiv(key, 86_400L)), DayKey.date(key).toJavaLocalDate())
        }
    }

    /** As the app had it. */
    private fun fromLegacy(old: Long, zone: ZoneId): LocalDate {
        val local = Instant.ofEpochSecond(old).atZone(zone)
        val date = local.toLocalDate()
        return if (local.toLocalTime().toSecondOfDay() >= 43_200) date.plusDays(1) else date
    }
}
