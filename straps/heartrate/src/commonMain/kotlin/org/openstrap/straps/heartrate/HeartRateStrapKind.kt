package org.openstrap.straps.heartrate

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.openstrap.core.strap.Advert
import org.openstrap.core.strap.Battery
import org.openstrap.core.strap.BluetoothLink
import org.openstrap.core.strap.HeartRateMeasurement
import org.openstrap.core.strap.HeartRateReading
import org.openstrap.core.strap.LiveHeartRate
import org.openstrap.core.strap.Pairing
import org.openstrap.core.strap.Reading
import org.openstrap.core.strap.ReadingFact
import org.openstrap.core.strap.StandardBluetooth
import org.openstrap.core.strap.Strap
import org.openstrap.core.strap.StrapFacts
import org.openstrap.core.strap.StrapKind

/**
 * Any strap that follows the Bluetooth heart rate standard, which most chest straps do. It has live heart rate and
 * nothing else, and it is the one to copy when adding a strap (docs/adding-a-strap.md).
 */
object HeartRateStrapKind : StrapKind {
    override val id = "heart-rate"
    override val name = "Heart rate strap"
    override val pairing = Pairing.None

    /** The standard has the sensor send about once a second. Beat times are optional in it, so they aren't promised. */
    override val facts = StrapFacts(mapOf(Reading.HEART_RATE to ReadingFact(everySeconds = 1)))

    override fun recognises(advert: Advert) = StandardBluetooth.HEART_RATE_SERVICE in advert.services

    override fun strap(link: BluetoothLink, key: ByteArray?, log: (String) -> Unit): Strap = HeartRateStrap(link)
}

private class HeartRateStrap(private val link: BluetoothLink) : Strap {
    override val connected get() = link.connected

    override suspend fun open(scope: CoroutineScope) {
        if (link.has(StandardBluetooth.BATTERY_LEVEL)) link.listen(StandardBluetooth.BATTERY_LEVEL)
    }

    override suspend fun battery(): Battery? =
        if (link.has(StandardBluetooth.BATTERY_LEVEL)) battery(link.read(StandardBluetooth.BATTERY_LEVEL)) else null

    override val batteryChanges: Flow<Battery> =
        link.values.filter { it.characteristic == StandardBluetooth.BATTERY_LEVEL.id }.mapNotNull { battery(it.value) }

    private fun battery(value: ByteArray): Battery? =
        value.firstOrNull()?.toInt()?.takeIf { it in 0..FULL }?.let { Battery(it, charging = null) }

    override suspend fun firmware(): String? =
        if (link.has(StandardBluetooth.FIRMWARE_REVISION)) {
            link.read(StandardBluetooth.FIRMWARE_REVISION).decodeToString().trimEnd('\u0000')
        } else {
            null
        }

    override val liveHeartRate = object : LiveHeartRate {
        override suspend fun stream(onReading: (HeartRateReading) -> Unit) = coroutineScope {
            // Collecting before listening, so the first reading isn't missed.
            launch(start = CoroutineStart.UNDISPATCHED) {
                link.values.filter { it.characteristic == StandardBluetooth.HEART_RATE.id }
                    .collect { value -> HeartRateMeasurement.parse(value.value)?.let(onReading) }
            }
            link.listen(StandardBluetooth.HEART_RATE)
            awaitCancellation()
        }

        /** The sensor sends for as long as someone listens. */
        override suspend fun stop() = link.stopListening(StandardBluetooth.HEART_RATE)
    }

    private companion object {
        const val FULL = 100
    }
}
