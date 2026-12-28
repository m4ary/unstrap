package org.openstrap.core.strap

/** What a strap recorded while the app was away. */
interface History {
    /**
     * Fetches everything new and hands it to [keeper]. Each kind of data continues from where the last sync got to, so
     * one that stopped halfway loses nothing: store first, then move the place on.
     *
     * [only] limits it to the kinds the strap itself named as having new data, in the strap's own numbers. Throws a
     * [LinkLostException] or another [LinkException] when the connection ends.
     */
    suspend fun sync(keeper: HistoryKeeper, only: Set<Int>? = null, onStep: (HistoryStep) -> Unit = {}): HistoryResult
}

/** Where a strap's history goes. The app writes it; a strap never opens the database. */
interface HistoryKeeper {
    /**
     * Stores [records], all of them or none. Records already stored are replaced. [partialMinute] is a minute whose
     * heart rate was stored before and comes only in part this time: what is stored stays.
     */
    suspend fun store(records: List<StrapRecord>, partialMinute: Long? = null)

    /** Where a kind of data got to, in seconds since 1970, or null the first time. [key] is the strap's own name for it. */
    suspend fun place(key: String): Long?

    suspend fun setPlace(key: String, time: Long)

    /** The first minute stored after [time], or null: about when the strap was first worn. */
    suspend fun firstMinuteAfter(time: Long): Long?
}

/** What a sync is fetching now: [kind], the [number]th step of [of]. */
data class HistoryStep(val kind: HistoryKind, val number: Int, val of: Int)

/** The kinds of data the app has a name for. */
enum class HistoryKind {
    ACTIVITY, SLEEP, HRV, RESTING_HEART_RATE, HEART_RATE, PEAK_HEART_RATE, RECOVERY_HEART_RATE, BLOOD_OXYGEN, SLEEP_BREATHING,
    BREATHING_RATE, STRESS, HEART_POINTS, SKIN_TEMPERATURE, STRAP_STATISTICS, WORKOUTS, OTHER,
}

/** How a sync that ran to its end went. */
sealed interface HistoryResult {
    data object Complete : HistoryResult

    /** Some kinds of data couldn't be read, named as the log names them. The rest is stored. */
    data class Partial(val failed: List<String>) : HistoryResult

    /** The strap hands nothing over while it charges fast. */
    data object FastCharging : HistoryResult
}
