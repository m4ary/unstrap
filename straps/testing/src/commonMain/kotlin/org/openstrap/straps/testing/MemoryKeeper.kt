package org.openstrap.straps.testing

import org.openstrap.core.strap.HistoryKeeper
import org.openstrap.core.strap.MinuteRecord
import org.openstrap.core.strap.StrapRecord

/** Keeps a strap's history in memory, for tests. */
class MemoryKeeper : HistoryKeeper {
    val records = mutableListOf<StrapRecord>()
    val places = mutableMapOf<String, Long>()

    override suspend fun store(records: List<StrapRecord>, partialMinute: Long?) {
        this.records += records
    }

    override suspend fun place(key: String) = places[key]

    override suspend fun setPlace(key: String, time: Long) {
        places[key] = time
    }

    override suspend fun firstMinuteAfter(time: Long) =
        records.filterIsInstance<MinuteRecord>().map { it.time }.filter { it > time }.minOrNull()
}
