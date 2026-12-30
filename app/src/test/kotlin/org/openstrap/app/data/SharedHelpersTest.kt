package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openstrap.app.testing.ZoneRule
import org.openstrap.core.scores.Stats
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/** Days, HeartRate and SportTypes, the shared helpers the engines move onto in wave 3. */
class SharedHelpersTest {
    // A zone the tests' own zones differ from, so nothing leans on the default.
    @get:Rule val zoneRule = ZoneRule(ZoneId.of("Asia/Kathmandu"))

    private val berlin = ZoneId.of("Europe/Berlin")

    @Test
    fun quantileMatchesRecoverysPercentile() {
        val r = Random(11)
        repeat(200) {
            val values = List(1 + r.nextInt(30)) { r.nextFloat() * 100 }
            val p = r.nextFloat()
            assertEquals(Recovery.percentile(values, p)!!, Stats.quantile(values, p)!!, 1e-3f)
        }
    }

    /* ----------------------------------------------- Days ------------------------------------------------ */

    @Test
    fun daysMatchDayWindow() {
        for (d in listOf(LocalDate.of(2026, 3, 29), LocalDate.of(2026, 10, 25), LocalDate.of(2026, 1, 1))) {
            val w = DayWindow.of(d, berlin)
            assertEquals(w.from, Days.start(d, berlin))
            assertEquals(w.to + 1, Days.end(d, berlin))
        }
    }

    /* --------------------------------------------- HeartRate --------------------------------------------- */

    @Test
    fun validHeartRateIs30To230() {
        assertEquals(30..230, HeartRate.VALID)
        assertEquals("BETWEEN 30 AND 230", HeartRate.SQL_VALID)
        assertFalse(HeartRate.isValid(29))
        assertTrue(HeartRate.isValid(30))
        assertTrue(HeartRate.isValid(230))
        assertFalse(HeartRate.isValid(231))
    }

    /* --------------------------------------------- SportTypes -------------------------------------------- */

    @Test
    fun sportSetsAreTheOnesTheyReplace() {
        assertEquals(setOf(1, 2, 11), SportTypes.RUNS)
        assertEquals(setOf(24, 50, 52, 222, 226), SportTypes.STRENGTH)
        assertEquals(setOf(3, 15, 40, 215, 224, 225), SportTypes.WALKS)
        assertTrue(SportTypes.HIKES.all { it in SportTypes.WALKS })
    }

    @Test
    fun everySportHasAName() {
        val all = SportTypes.ON_FOOT + SportTypes.RIDES + SportTypes.SWIMS + SportTypes.STRENGTH + SportTypes.ROWING_MACHINE
        for (id in all) assertTrue("no name for $id", Workouts.sportName(id) != "Workout")
    }
}
