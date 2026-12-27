package org.openstrap.straps.heartrate

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.openstrap.core.strap.Advert
import org.openstrap.core.strap.Battery
import org.openstrap.core.strap.HeartRateReading
import org.openstrap.core.strap.StandardBluetooth
import org.openstrap.straps.testing.PretendLink
import org.openstrap.straps.testing.StrapBench
import org.openstrap.straps.testing.StrapContractTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A chest strap as the Bluetooth heart rate standard describes it. The bytes are written from the standard, not recorded
 * from a real strap, so this strap isn't ready for the app: that needs a recording.
 */
private class ChestStrap : StrapBench {
    override val advert = Advert("HRM 12345", setOf(StandardBluetooth.HEART_RATE_SERVICE))
    override val battery = Battery(83, charging = null)
    override val firmware = "1.4.2"
    override val link = PretendLink(
        mapOf(
            StandardBluetooth.HEART_RATE to null,
            StandardBluetooth.BATTERY_LEVEL to byteArrayOf(83),
            StandardBluetooth.FIRMWARE_REVISION to "1.4.2\u0000".encodeToByteArray(),
        ),
    )

    override suspend fun beat(bpm: Int) = link.send(StandardBluetooth.HEART_RATE, byteArrayOf(0x16, bpm.toByte(), 0, 4))
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HeartRateStrapTest : StrapContractTest() {
    override val kind = HeartRateStrapKind
    override fun bench(): StrapBench = ChestStrap()

    @Test
    fun beatTimesAndSkinContactComeThrough() = runTest {
        val bench = ChestStrap()
        val seen = mutableListOf<HeartRateReading>()
        val streaming = launch { kind.strap(bench.link, null).liveHeartRate?.stream { seen += it } }
        runCurrent()
        bench.beat(60)
        // Contact lost: the sensor still sends its last number.
        bench.link.send(StandardBluetooth.HEART_RATE, byteArrayOf(0x04, 60))
        runCurrent()
        streaming.cancel()
        assertEquals(listOf(HeartRateReading(60, listOf(1000.0)), HeartRateReading(null)), seen)
    }

    @Test
    fun theBatteryIsFollowed() = runTest {
        val bench = ChestStrap()
        val strap = kind.strap(bench.link, null)
        strap.open(backgroundScope)
        val next = launch { assertEquals(Battery(82, charging = null), strap.batteryChanges.first()) }
        runCurrent()
        bench.link.send(StandardBluetooth.BATTERY_LEVEL, byteArrayOf(82))
        next.join()
    }

    @Test
    fun aStrapWithHeartRateOnlyStillWorks() = runTest {
        val strap = kind.strap(PretendLink(mapOf(StandardBluetooth.HEART_RATE to null)), null)
        strap.open(backgroundScope)
        assertNull(strap.battery())
        assertNull(strap.firmware())
        assertNull(strap.history)
    }
}
