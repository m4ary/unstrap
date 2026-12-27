package org.openstrap.bluetoothtest

import org.openstrap.core.strap.BloodOxygenRecord
import org.openstrap.core.strap.BreathingRateRecord
import org.openstrap.core.strap.HeartRateRecord
import org.openstrap.core.strap.HistoryKeeper
import org.openstrap.core.strap.HrvRecord
import org.openstrap.core.strap.MinuteRecord
import org.openstrap.core.strap.RestingHeartRateRecord
import org.openstrap.core.strap.SkinTemperatureRecord
import org.openstrap.core.strap.SleepDayRecord
import org.openstrap.core.strap.StrapRecord
import org.openstrap.protocol.history.HistoryRecord
import org.openstrap.protocol.services.StrapReadiness
import kotlin.time.Instant

/** Counts what a sync hands over, to compare with what the Android app stores. Keeps no reading. */
internal class CountingKeeper : HistoryKeeper {
    private class Count(var records: Int = 0, var first: Long = Long.MAX_VALUE, var last: Long = Long.MIN_VALUE)

    private val counts = LinkedHashMap<String, Count>()
    private val places = HashMap<String, Long>()
    private var firstMinute: Long? = null

    val total get() = counts.values.sumOf { it.records }

    override suspend fun store(records: List<StrapRecord>, partialMinute: Long?) {
        for (r in records) {
            val count = counts.getOrPut(nameOf(r)) { Count() }
            count.records++
            val at = timeOf(r) ?: continue
            count.first = minOf(count.first, at)
            count.last = maxOf(count.last, at)
            if (r is MinuteRecord) firstMinute = minOf(firstMinute ?: at, at)
        }
    }

    override suspend fun place(key: String) = places[key]

    override suspend fun setPlace(key: String, time: Long) {
        places[key] = time
    }

    override suspend fun firstMinuteAfter(time: Long) = firstMinute?.takeIf { it > time }

    /** One line a type: how many, and the first and last time in UTC. */
    fun table(): List<String> = counts.map { (name, count) ->
        val times = listOf(count.first, count.last).takeIf { count.last >= count.first }.orEmpty()
        "$name: ${count.records} " + times.joinToString(" to ") { Instant.fromEpochSeconds(it).toString() }
    }

    private fun nameOf(r: StrapRecord) = when (r) {
        is HrvRecord -> "HRV ${r.measure}"
        else -> r::class.simpleName ?: "other"
    }

    private fun timeOf(r: StrapRecord): Long? = when (r) {
        is MinuteRecord -> r.time
        is HeartRateRecord -> r.time
        is HrvRecord -> r.time
        is RestingHeartRateRecord -> r.time
        is BloodOxygenRecord -> r.time
        is SkinTemperatureRecord -> r.time
        is BreathingRateRecord -> r.time
        is SleepDayRecord -> r.night?.start
        is StrapReadiness -> r.day
        is HistoryRecord -> r.timestamp
        else -> null
    }
}
