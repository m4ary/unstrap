package org.openstrap.protocol.sync

import kotlinx.datetime.toKotlinTimeZone
import org.openstrap.protocol.history.HistoryDataType
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The cursors were worked out with `java.time` until they moved to shared code. They have to come out the same, on days
 * the clocks change too, or a sync would start from another place.
 */
class ZeppCursorsJavaTimeTest {
    /** Clock changes at 1, 2 and 3 in the morning, at midnight, by half an hour, and a zone without any. */
    private val zones = listOf(
        "Asia/Dubai", "America/New_York", "Europe/London", "Australia/Lord_Howe", "America/Havana", "Africa/Cairo", "America/Santiago", "Asia/Beirut",
    ).map(ZoneId::of)

    private fun halfDay(t: ZonedDateTime) =
        t.withHour(if (t.hour >= 12) 12 else 0).withMinute(0).withSecond(0).withNano(0).toEpochSecond()

    @Test
    fun sameAsJavaTimeAllYear() {
        val from = Instant.parse("2025-12-31T00:07:13Z").epochSecond
        for (zone in zones) {
            val kotlin = zone.toKotlinTimeZone()
            for (step in 0 until 400 * 48) {
                val now = from + step * 1_800L
                val local = Instant.ofEpochSecond(now).atZone(zone)
                assertEquals(halfDay(local.minusDays(2)), ZeppCursors.default(now, kotlin), "default at $local")
                assertEquals(local.toLocalDate().atStartOfDay(zone).toEpochSecond(), ZeppCursors.dayStart(now, kotlin), "day of $local")
                val monthBack = ZeppCursors.start(HistoryDataType.SPORT_EFFECT, now, kotlin) { now + 60 }
                assertEquals(halfDay(local.minusMonths(1)), monthBack, "month before $local")
            }
        }
    }
}
