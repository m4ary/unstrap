package org.openstrap.core.strap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeartRateMeasurementTest {
    private fun parse(vararg bytes: Int) = HeartRateMeasurement.parse(ByteArray(bytes.size) { bytes[it].toByte() })

    @Test
    fun oneAndTwoByteHeartRate() {
        assertEquals(64, parse(0x00, 0x40)?.bpm)
        assertEquals(200, parse(0x01, 0xC8, 0x00)?.bpm)
        // 300 bpm is no heart rate.
        assertNull(parse(0x01, 0x2C, 0x01))
        assertNull(parse(0x00, 0x00))
        assertNull(parse(0x00))
        assertNull(parse())
    }

    @Test
    fun offTheSkinIsAReadingWithNoHeartRate() {
        assertEquals(HeartRateReading(null), parse(0x04, 0x40))
        // Contact seen, and a sensor that can't tell.
        assertEquals(64, parse(0x06, 0x40)?.bpm)
        assertEquals(64, parse(0x00, 0x40)?.bpm)
    }

    @Test
    fun beatTimesFollowTheHeartRateAndTheEnergy() {
        assertEquals(listOf(1000.0, 500.0), parse(0x10, 0x3C, 0x00, 0x04, 0x00, 0x02)?.beatsMs)
        assertEquals(listOf(1000.0), parse(0x18, 0x3C, 0x11, 0x22, 0x00, 0x04)?.beatsMs)
        assertEquals(listOf(1000.0), parse(0x11, 0x3C, 0x00, 0x00, 0x04)?.beatsMs)
        // Half a beat time at the end is left out.
        assertEquals(listOf(1000.0), parse(0x10, 0x3C, 0x00, 0x04, 0x00)?.beatsMs)
        assertEquals(emptyList(), parse(0x00, 0x3C, 0x00, 0x04)?.beatsMs)
    }
}
