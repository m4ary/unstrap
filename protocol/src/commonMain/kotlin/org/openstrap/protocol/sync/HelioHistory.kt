package org.openstrap.protocol.sync

import org.openstrap.core.strap.BluetoothLink
import org.openstrap.core.strap.History
import org.openstrap.core.strap.HistoryKeeper
import org.openstrap.core.strap.HistoryResult
import org.openstrap.core.strap.HistoryStep
import org.openstrap.core.strap.StrapRecord
import org.openstrap.protocol.ChannelSession

/** The Helio's history over one connection. One sync at a time. */
class HelioHistory internal constructor(
    private val session: ChannelSession,
    private val link: BluetoothLink,
    private val log: (String) -> Unit,
) : History {
    private val facts = HelioFacts()

    override suspend fun sync(keeper: HistoryKeeper, only: Set<Int>?, onStep: (HistoryStep) -> Unit): HistoryResult =
        HelioSync(session, link, keeper, facts, log).run(only, onStep)

    /**
     * Debug aid: every type the strap offers since [fromEpoch], or those in [only], as it sends them. [onType] names each
     * type, then [onChunk] gets its chunks with their type and start time. Nothing is stored and no place moves.
     */
    suspend fun dump(fromEpoch: Long, only: Set<Int>?, onType: (Int) -> Unit, onChunk: (Int, Long, ByteArray) -> Unit) =
        HelioSync(session, link, NowhereToKeep, facts, log).dump(fromEpoch, only, onType, onChunk)

    private object NowhereToKeep : HistoryKeeper {
        override suspend fun store(records: List<StrapRecord>, partialMinute: Long?) = Unit
        override suspend fun place(key: String): Long? = null
        override suspend fun setPlace(key: String, time: Long) = Unit
        override suspend fun firstMinuteAfter(time: Long): Long? = null
    }
}
