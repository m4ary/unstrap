package org.openstrap.protocol.services

import org.openstrap.protocol.ByteWriter
import org.openstrap.protocol.hexToBytes
import org.openstrap.protocol.history.HistoryParsers
import org.openstrap.protocol.history.ParseContext
import org.openstrap.protocol.history.ParseResult
import org.openstrap.protocol.toHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ZeppChannelJobsTest {
    @Test
    fun versions() {
        // Probed on firmware 3.27.0.1.
        assertEquals(3, ReadinessCodec.parseVersion("0100033c3c01fe".hexToBytes()))
        assertEquals(5, PaiCodec.parseVersion("010005".hexToBytes()))
        assertEquals(3, SleepModuleCodec.parseVersion("020301312e302e3200342e302e313700".hexToBytes()))
        assertNull(PaiCodec.parseVersion("0d00".hexToBytes()))
    }

    @Test
    fun requests() {
        assertEquals("0c00e1f505", PaiCodec.query(100_000_000).toHex())
        assertEquals("0600e1f505", ReadinessCodec.request(ReadinessCodec.DATA, 100_000_000).toHex())
        assertEquals("0c00e1f505", ReadinessCodec.request(ReadinessCodec.STRESS_THRESHOLD, 100_000_000).toHex())
    }

    @Test
    fun readinessRecordsKeptWhole() {
        // Stress threshold: u32 time, i8 tz, u8 threshold, u32 update, u32 reserved.
        val reply = "0d0002" + "00e1f505" + "10" + "32" + "01e1f505" + "00000000" + "80e1f505" + "10" + "33" + "81e1f505" + "00000000"
        val records = ReadinessCodec.parseRecords(ReadinessCodec.STRESS_THRESHOLD, reply.hexToBytes())!!
        assertEquals(listOf(100_000_000L, 100_000_128L), records.map { it.first })
        assertEquals(14, records[0].second.size)
        assertEquals(emptyList(), ReadinessCodec.parseRecords(ReadinessCodec.DATA, "070200".hexToBytes()))
        assertNull(ReadinessCodec.parseRecords(ReadinessCodec.DATA, "070500".hexToBytes()))
        assertNull(ReadinessCodec.parseRecords(ReadinessCodec.DATA, "0d0000".hexToBytes()))
    }

    private fun ByteWriter.f32(v: Float) = u32(v.toRawBits().toLong() and 0xFFFFFFFFL)

    private fun paiRecord(time: Int, daily: Float, version: Int = 5) = ByteWriter().apply {
        u8(version); u32(time.toLong()); u32(16)
        repeat(10) { f32(0f) }
        repeat(3) { u16(0) }
        f32(daily); f32(80f); u16(52); u16(180); u8(0); u8(0)
    }.toByteArray().copyOf(102)

    @Test
    fun paiRecordsAre102Bytes() {
        val reply = byteArrayOf(0x0D, 0, 2) + paiRecord(1_000, 12.5f, version = 3) + paiRecord(87_400, 3f)
        val records = PaiCodec.parse(reply)!!
        assertEquals(listOf(1_000L, 87_400L), records.map { it.timestamp })
        assertEquals(listOf(12.5f, 3f), records.map { it.dailyPai })
        assertEquals(listOf(3, 5), records.map { it.version })
        assertEquals(52, records[0].restHr)
        // Seen on firmware 3.27.0.1 with nothing new: Zepp's codec gives an empty list, not an error.
        assertEquals(emptyList(), PaiCodec.parse(byteArrayOf(0x0D, 1)))
        assertNull(PaiCodec.parse(byteArrayOf(0x09, 0, 0)))
        assertEquals(emptyList(), PaiCodec.parse(byteArrayOf(0x0D, 0, 0)))
    }

    @Test
    fun sleepPlanStructs() {
        val struct = ByteWriter().u32(1_000).toByteArray().copyOf(59)
        val two = struct + ByteWriter().u32(2_000).toByteArray().copyOf(59)
        val r = HistoryParsers.sleepPlan.parse(two, ParseContext(500)) as ParseResult.Success
        assertEquals(listOf(1_000L, 2_000L), r.records.map { it.timestamp })
        assertEquals(2_001L, r.nextCursor)
        assertEquals(59, r.records[0].raw.size)
        val padded = HistoryParsers.sleepPlan.parse(ByteArray(64), ParseContext(500)) as ParseResult.Success
        assertEquals(64, padded.records.single().raw.size)
    }
}
