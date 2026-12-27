package org.openstrap.core.strap

/** Something a strap can measure. */
enum class Reading {
    HEART_RATE, BEAT_TIMES, RESTING_HEART_RATE, HRV, STEPS, MOVEMENT, SLEEP, BLOOD_OXYGEN, SKIN_TEMPERATURE, BREATHING_RATE,
}

/** How a strap takes one [Reading]. */
data class ReadingFact(
    /** Seconds between two readings. Null when it varies, or when there is one for a day or a night. */
    val everySeconds: Int? = null,
    /**
     * How far the reading moves from one night to the next on someone whose body didn't change, in the reading's own
     * unit. Null until someone has measured it: never a guess.
     */
    val wobble: Double? = null,
)

/**
 * What a strap measures and how. Scores pick their limits from these, never from the strap's name. Put in only what was
 * seen on a real strap, or what the maker or the Bluetooth standard states.
 */
data class StrapFacts(
    val readings: Map<Reading, ReadingFact>,
    /** Which kinds of HRV it sends. Empty without [Reading.HRV]. */
    val hrv: Set<HrvMeasure> = emptySet(),
    /** True when the strap works out sleep stages itself. */
    val ownSleepStages: Boolean = false,
) {
    init {
        require((Reading.HRV in readings) == hrv.isNotEmpty()) { "HRV needs its kind, and a kind needs HRV" }
        require(!ownSleepStages || Reading.SLEEP in readings) { "Sleep stages without sleep" }
    }

    operator fun contains(reading: Reading) = reading in readings
}
