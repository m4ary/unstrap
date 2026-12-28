package org.openstrap.straps.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.openstrap.core.strap.Advert
import org.openstrap.core.strap.Battery
import org.openstrap.core.strap.BloodOxygenRecord
import org.openstrap.core.strap.BreathingRateRecord
import org.openstrap.core.strap.HeartRateRecord
import org.openstrap.core.strap.HistoryResult
import org.openstrap.core.strap.HrvRecord
import org.openstrap.core.strap.LinkException
import org.openstrap.core.strap.LoginRefusedException
import org.openstrap.core.strap.MinuteRecord
import org.openstrap.core.strap.Pairing
import org.openstrap.core.strap.Reading
import org.openstrap.core.strap.RestingHeartRateRecord
import org.openstrap.core.strap.SkinTemperatureRecord
import org.openstrap.core.strap.Sleep
import org.openstrap.core.strap.SleepDayRecord
import org.openstrap.core.strap.Strap
import org.openstrap.core.strap.StrapKind
import org.openstrap.core.strap.StrapRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The strap at the other end of the test: a [link], what it should be found as, and what it should answer. */
interface StrapBench {
    val link: PretendLink

    /** As a real strap of this kind announces itself. */
    val advert: Advert

    /** The key that opens it, null when the kind asks for none. */
    val key: ByteArray? get() = null

    val battery: Battery?
    val firmware: String?

    /** Sends one live heart rate, for a strap that has it. */
    suspend fun beat(bpm: Int) = Unit
}

/**
 * What every strap has to pass before it goes into the app. A strap's own test extends this and builds a [bench] that
 * answers as the real strap does, from traffic recorded on one. The strap's history has to hold at least one record.
 *
 * It checks the promises the app relies on, not the strap's own format: that needs tests beside it.
 */
// One function per promise.
@Suppress("TooManyFunctions")
abstract class StrapContractTest {
    abstract val kind: StrapKind

    /** A strap nobody has connected to yet. */
    abstract fun bench(): StrapBench

    private fun connected(block: suspend TestScope.(StrapBench, Strap) -> Unit) = runTest {
        val bench = bench()
        val strap = kind.strap(bench.link, bench.key)
        strap.open(backgroundScope)
        strap.logIn()
        block(bench, strap)
        strap.close()
    }

    @Test
    fun hasAnIdThatCanBeStored() {
        assertTrue(Regex("[a-z0-9]+(-[a-z0-9]+)*").matches(kind.id), "id: ${kind.id}")
        assertTrue(kind.name.isNotBlank())
    }

    @Test
    fun knowsItselfInASearchAndNothingElse() {
        assertTrue(kind.recognises(bench().advert))
        assertFalse(kind.recognises(Advert(null)))
        assertFalse(kind.recognises(Advert("Living room lamp")))
    }

    @Test
    fun sendsNothingBeforeItIsOpened() {
        val bench = bench()
        kind.strap(bench.link, bench.key)
        assertEquals(0, bench.link.writes.size)
        assertEquals(0, bench.link.listening.size)
    }

    @Test
    fun givesItsBatteryAndFirmware() = connected { bench, strap ->
        assertEquals(bench.battery, strap.battery())
        strap.battery()?.let { assertTrue(it.percent in PERCENT, "battery: ${it.percent}") }
        assertEquals(bench.firmware, strap.firmware())
    }

    @Test
    fun turnsAWrongKeyDown() {
        if (kind.pairing == Pairing.None) return assertNull(bench().key)
        val key = assertNotNull(bench().key)
        assertEquals((kind.pairing as Pairing.Key).bytes, key.size)
        runTest {
            val wrong = key.copyOf().also { it[0] = (it[0] + 1).toByte() }
            val strap = kind.strap(bench().link, wrong)
            strap.open(backgroundScope)
            assertFailsWith<LoginRefusedException> { strap.logIn() }
        }
    }

    @Test
    fun saysWhenTheLinkDrops() = connected { bench, strap ->
        assertTrue(strap.connected.value)
        bench.link.drop()
        assertFalse(strap.connected.first { !it })
    }

    @Test
    fun streamsLiveHeartRateUntilStopped() = connected { bench, strap ->
        val live = strap.liveHeartRate ?: return@connected
        assertTrue(Reading.HEART_RATE in kind.facts, "live heart rate, but the facts leave heart rate out")
        val seen = mutableListOf<Int?>()
        repeat(2) { round ->
            val got = CompletableDeferred<Unit>()
            val streaming = launch { live.stream { seen += it.bpm; got.complete(Unit) } }
            // The strap beats once a second until the app has heard one.
            val beating = launch {
                while (!got.isCompleted) {
                    bench.beat(FIRST_BPM + round)
                    delay(BEAT_MS)
                }
            }
            got.await()
            beating.join()
            streaming.cancel()
            streaming.join()
            live.stop()
            val before = seen.size
            bench.beat(LATE_BPM)
            testScheduler.runCurrent()
            assertEquals(before, seen.size, "a reading after the stream was stopped")
        }
        assertEquals(setOf<Int?>(FIRST_BPM, FIRST_BPM + 1), seen.toSet())
    }

    @Test
    fun handsOverItsHistory() = connected { _, strap ->
        val history = strap.history ?: return@connected
        val keeper = MemoryKeeper()
        assertEquals(HistoryResult.Complete, history.sync(keeper))
        assertTrue(keeper.records.isNotEmpty(), "no records")
        keeper.records.forEach { it.check() }
        assertTrue(keeper.places.isNotEmpty(), "nothing says where the next sync goes on")
        // Again with nothing new: it may send the last ones again, but it ends, and goes no further back.
        val places = keeper.places.toMap()
        assertEquals(HistoryResult.Complete, history.sync(keeper))
        places.forEach { (key, at) -> assertTrue(keeper.places.getValue(key) >= at, "$key went back") }
    }

    @Test
    fun aSyncOnADroppedLinkFails() = connected { bench, strap ->
        val history = strap.history ?: return@connected
        bench.link.drop()
        assertFailsWith<LinkException> { history.sync(MemoryKeeper()) }
    }

    /** A record the app can trust, of a reading the strap's facts own up to. */
    private fun StrapRecord.check() {
        when (this) {
            is HeartRateRecord -> { time(time); inRange(bpm, HEART_RATE); fact(Reading.HEART_RATE) }
            is MinuteRecord -> {
                time(time)
                assertEquals(0, time % MINUTE_S, "a minute that starts at $time")
                assertTrue(steps in 0..MOST_STEPS, "$this")
                heartRate?.let { inRange(it, HEART_RATE) }
                fact(Reading.MOVEMENT)
            }
            is SleepDayRecord -> { (listOfNotNull(night) + naps.orEmpty()).forEach { it.check() }; fact(Reading.SLEEP) }
            is HrvRecord -> {
                time(time)
                assertTrue(ms > 0 && ms < MOST_HRV_MS, "$this")
                assertTrue(measure in kind.facts.hrv, "$measure isn't in the facts")
            }
            is RestingHeartRateRecord -> { time(time); inRange(bpm, HEART_RATE); fact(Reading.RESTING_HEART_RATE) }
            is BloodOxygenRecord -> { time(time); inRange(percent, BLOOD_OXYGEN); fact(Reading.BLOOD_OXYGEN) }
            is SkinTemperatureRecord -> {
                time(time)
                assertTrue(celsius in SKIN_LOW..SKIN_HIGH, "$this")
                fact(Reading.SKIN_TEMPERATURE)
            }
            is BreathingRateRecord -> { time(time); inRange(perMinute, BREATHS); fact(Reading.BREATHING_RATE) }
            // The strap's own type: its module tests it.
            else -> Unit
        }
    }

    private fun Sleep.check() {
        time(start)
        assertTrue(end > start, "a sleep from $start to $end")
        stages.forEach { assertTrue(it.start < it.end, "$it") }
        stages.zipWithNext { a, b -> assertTrue(a.end <= b.start, "$a runs into $b") }
        if (stages.isNotEmpty()) assertTrue(kind.facts.ownSleepStages, "sleep stages the facts leave out")
    }

    private fun StrapRecord.inRange(value: Int, range: IntRange) = assertTrue(value in range, "$this")

    private fun fact(reading: Reading) = assertTrue(reading in kind.facts, "$reading isn't in the facts")

    /** After 2020, so not a clock that was never set, or milliseconds. */
    private fun time(at: Long) = assertTrue(at in EARLIEST..LATEST, "time: $at")

    private companion object {
        const val FIRST_BPM = 61
        const val LATE_BPM = 99
        const val BEAT_MS = 1_000L
        const val MINUTE_S = 60L
        const val MOST_STEPS = 400
        const val MOST_HRV_MS = 400.0
        const val SKIN_LOW = 15f
        const val SKIN_HIGH = 45f
        val PERCENT = 0..100
        val HEART_RATE = 25..250
        val BLOOD_OXYGEN = 50..100
        val BREATHS = 3..60
        const val EARLIEST = 1_577_836_800L
        const val LATEST = 4_102_444_800L
    }
}
