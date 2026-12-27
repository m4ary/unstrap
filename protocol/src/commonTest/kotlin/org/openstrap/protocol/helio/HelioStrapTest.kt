package org.openstrap.protocol.helio

import org.openstrap.core.strap.Advert
import org.openstrap.core.strap.Battery
import org.openstrap.core.strap.BluetoothCharacteristic
import org.openstrap.core.strap.MinuteState
import org.openstrap.core.strap.StandardBluetooth
import org.openstrap.protocol.ByteWriter
import org.openstrap.protocol.SimulatedStrap
import org.openstrap.protocol.crypto.crc32
import org.openstrap.protocol.hexToBytes
import org.openstrap.protocol.history.ActivityMode
import org.openstrap.protocol.history.FetchCodec
import org.openstrap.protocol.history.GdspTime
import org.openstrap.protocol.history.HistoryDataType
import org.openstrap.protocol.services.Endpoints
import org.openstrap.protocol.u8
import org.openstrap.straps.testing.PretendLink
import org.openstrap.straps.testing.StrapBench
import org.openstrap.straps.testing.StrapContractTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/** A Helio Strap over its real Bluetooth layout: login, encrypted battery, live heart rate and history. */
private class HelioBench : StrapBench {
    override val advert = Advert("Amazfit Helio Strap")
    override val key = "3c4a6f0e9b1d22e7a8c5f01b6d9e4a77".hexToBytes()
    override val battery = Battery(77, charging = false)
    override val firmware = "3.27.0.1"

    override val link = PretendLink(
        mapOf(
            HelioBluetooth.CHANNEL_CONTROL to null,
            HelioBluetooth.CHANNEL_DATA to null,
            HelioBluetooth.HISTORY_CONTROL to null,
            HelioBluetooth.HISTORY_DATA to null,
            HelioBluetooth.SOFTWARE_REVISION to "3.27.0.1\u0000".encodeToByteArray(),
        ),
    )

    /** The live heart rate endpoints beside those every simulated strap has. */
    private val strap = SimulatedStrap(key, moreServices = "1D00 00 4800 00")
    private var streaming = false

    init {
        strap.sendControl = { link.send(HelioBluetooth.CHANNEL_CONTROL, it) }
        strap.sendData = { link.send(HelioBluetooth.CHANNEL_DATA, it) }
        strap.answer = { endpoint, payload ->
            when (endpoint) {
                Endpoints.OPEN_APP -> "05 00".hexToBytes()
                Endpoints.HEART_RATE -> {
                    streaming = payload.u8(1) == 1
                    "04 01".hexToBytes()
                }
                else -> null
            }
        }
        link.onWrite = { characteristic, value ->
            when (characteristic) {
                HelioBluetooth.CHANNEL_CONTROL -> strap.writeControl(value)
                HelioBluetooth.CHANNEL_DATA -> strap.writeData(value)
                HelioBluetooth.HISTORY_CONTROL -> history(value)
                else -> error("$characteristic isn't written to")
            }
        }
    }

    override suspend fun beat(bpm: Int) {
        if (streaming) strap.push(Endpoints.HEART_RATE, byteArrayOf(5, bpm.toByte(), 0))
    }

    /** Ten hours ago, on a whole minute: inside the two days a first sync goes back. */
    private val base = Clock.System.now().epochSeconds / 60 * 60 - 10 * 3600

    /** By type, each record's time and bytes. */
    private val records: Map<Int, List<Pair<Long, ByteArray>>> = mapOf(
        HistoryDataType.ACTIVITY.code to List(4) { base + it * 60 to byteArrayOf(0x71, 20, 90, 84, 0, 0, 0, 0) },
        HistoryDataType.HRV_RMSSD.code to List(3) { (base + it * 300).let { at -> at to ByteWriter().u32(at).u8(16).u8(41 + it).toByteArray() } },
    )
    private var pending = ByteArray(0)

    /** The strap's side of a history fetch (docs/protocol/02). */
    private suspend fun history(value: ByteArray) {
        when (value.u8(0)) {
            FetchCodec.OP_QUERY_VERSION -> {
                val w = ByteWriter().u8(0x10).u8(0).u8(1).u8(1).u8(1).u16(records.size)
                records.keys.forEach { w.u8(it).u8(1) }
                control(w.toByteArray())
            }
            FetchCodec.OP_START -> {
                val since = GdspTime(
                    value.u8(2) or (value.u8(3) shl 8), value.u8(4), value.u8(5), value.u8(6), value.u8(7), value.u8(8), value[9].toInt(),
                ).toEpochSecond()
                val chunk = records[value.u8(1)].orEmpty().filter { it.first >= since }
                pending = chunk.fold(ByteArray(0)) { all, r -> all + r.second }
                val t = Instant.fromEpochSeconds(chunk.firstOrNull()?.first ?: since).toLocalDateTime(TimeZone.UTC)
                control(
                    ByteWriter().u8(0x10).u8(1).u8(1).u32(pending.size.toLong())
                        .u16(t.year).u8(t.month.number).u8(t.day).u8(t.hour).u8(t.minute).u8(t.second).u8(0).u8(0).toByteArray(),
                )
            }
            FetchCodec.OP_TRANSFER -> {
                pending.toList().chunked(19).forEachIndexed { i, part ->
                    link.send(HelioBluetooth.HISTORY_DATA, byteArrayOf(i.toByte()) + part.toByteArray())
                }
                control(ByteWriter().u8(0x10).u8(2).u8(1).u32(crc32(pending)).toByteArray())
            }
            FetchCodec.OP_ACK -> control(byteArrayOf(0x10, 3, 1))
        }
    }

    private suspend fun control(bytes: ByteArray) = link.send(HelioBluetooth.HISTORY_CONTROL, bytes)
}

class HelioStrapTest : StrapContractTest() {
    override val kind = HelioKind
    override fun bench(): StrapBench = HelioBench()

    /** Written out in full, as a wrong digit here would only show on a real strap. */
    @Test
    fun theBluetoothLayoutIsTheStraps() {
        fun BluetoothCharacteristic.text() = "$service $id"
        val fee0 = "0000fee0-0000-1000-8000-00805f9b34fb"
        assertEquals("$fee0 00000016-0000-3512-2118-0009af100700", HelioBluetooth.CHANNEL_CONTROL.text())
        assertEquals("$fee0 00000017-0000-3512-2118-0009af100700", HelioBluetooth.CHANNEL_DATA.text())
        assertEquals("$fee0 00000004-0000-3512-2118-0009af100700", HelioBluetooth.HISTORY_CONTROL.text())
        assertEquals("$fee0 00000005-0000-3512-2118-0009af100700", HelioBluetooth.HISTORY_DATA.text())
        assertEquals("$fee0 00000006-0000-3512-2118-0009af100700", HelioBluetooth.BATTERY.text())
        assertEquals("$fee0 00002a2b-0000-1000-8000-00805f9b34fb", HelioBluetooth.CURRENT_TIME.text())
        val info = "0000180a-0000-1000-8000-00805f9b34fb"
        assertEquals("$info 00002a28-0000-1000-8000-00805f9b34fb", HelioBluetooth.SOFTWARE_REVISION.text())
        assertEquals("$info 00002a27-0000-1000-8000-00805f9b34fb", HelioBluetooth.HARDWARE_REVISION.text())
        assertEquals("$info 00002a25-0000-1000-8000-00805f9b34fb", HelioBluetooth.SERIAL_NUMBER.text())
        val heart = "0000180d-0000-1000-8000-00805f9b34fb"
        assertEquals("$heart 00002a37-0000-1000-8000-00805f9b34fb", StandardBluetooth.HEART_RATE.text())
        assertEquals("$heart 00002a39-0000-1000-8000-00805f9b34fb", HelioBluetooth.HEART_RATE_CONTROL.text())
        assertEquals("00001530-0000-3512-2118-0009af100700", HelioBluetooth.huami(0x1530).toString())
    }

    /** The Helio's minute numbers go to the app as they are, so both lists have to say the same. */
    @Test
    fun theMinuteStatesAreTheStraps() {
        assertEquals(
            listOf(MinuteState.STILL, MinuteState.WALKING, MinuteState.RUNNING, MinuteState.NOT_WORN),
            listOf(ActivityMode.SILENT, ActivityMode.WALKING, ActivityMode.RUNNING, ActivityMode.NOT_WORN),
        )
        assertEquals(
            listOf(MinuteState.REM_SLEEP, MinuteState.OTHER_SLEEP, MinuteState.CHARGING, MinuteState.IN_BED),
            listOf(ActivityMode.REM, ActivityMode.NREM, ActivityMode.CHARGING, ActivityMode.ON_BED),
        )
    }

    @Test
    fun bothNamesOfTheStrapAreKnown() {
        assertEquals(listOf(true, true, false), listOf("Amazfit Helio Strap 2", "Stuttgart", "Amazfit Band 7").map { kind.recognises(Advert(it)) })
    }

    /** The strap's own number goes into the channel, unless it is one no Bluetooth link can carry. */
    @Test
    fun theStrapSetsTheLengthOfAWrite() {
        val strap = HelioStrap(HelioBench().link, key = null)
        assertEquals(20, strap.channel.payloadMtu)
        strap.takeMtu("02 f4 00".hexToBytes())
        assertEquals(244, strap.channel.payloadMtu)
        for (other in listOf("02 00 04", "02 05 00", "03", "02 40", "04 40 00")) strap.takeMtu(other.hexToBytes())
        assertEquals(244, strap.channel.payloadMtu)
    }
}
