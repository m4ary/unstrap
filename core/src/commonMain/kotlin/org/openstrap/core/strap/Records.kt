package org.openstrap.core.strap

import kotlinx.datetime.LocalDate

/**
 * Something a strap recorded. Times are seconds since 1970 in UTC.
 *
 * The types below are the ones any strap may have. A strap leaves out a reading it marks as bad rather than sending a
 * zero, and hands values over as measured, with no correction of its own. Something only one maker has, such as its own
 * scores, is a type in that strap's module, and stays under that strap's name.
 */
interface StrapRecord

/** Heart rate. The app keeps an average for each minute, except of a [spot] reading, which is kept as it is. */
data class HeartRateRecord(val time: Long, val bpm: Int, val spot: Boolean = false) : StrapRecord

/** The minute that starts at [time]. */
data class MinuteRecord(
    val time: Long,
    val steps: Int,
    /** How much the wrist moved, on the strap's own scale. */
    val movement: Int,
    /** One of [MinuteState], or the strap's own number when none fits. */
    val state: Int,
    val heartRate: Int?,
) : StrapRecord

/** What the wearer was doing in a [MinuteRecord]. The numbers are stored, so they never change. */
object MinuteState {
    const val STILL = 0
    const val WALKING = 1
    const val RUNNING = 2
    const val NOT_WORN = 3
    const val REM_SLEEP = 4
    const val OTHER_SLEEP = 5
    const val CHARGING = 6
    const val IN_BED = 7
}

enum class SleepStageKind { AWAKE, LIGHT, DEEP, REM }

/** One stretch of a sleep, [end] not included. */
data class SleepStageSpan(val start: Long, val end: Long, val kind: SleepStageKind)

/** One sleep, as the strap worked it out. What it doesn't say is null. */
data class Sleep(
    val start: Long,
    val end: Long,
    val stages: List<SleepStageSpan>,
    /** The maker's own score, 1 to 100. */
    val score: Int? = null,
    val averageHeartRate: Int? = null,
    val deepMinutes: Int? = null,
    val lightMinutes: Int? = null,
    val remMinutes: Int? = null,
    val awakeMinutes: Int? = null,
    val wakeCount: Int? = null,
)

/** The sleep of [day], the date it ended on. A strap may send a day again as it learns more. */
data class SleepDayRecord(
    val day: LocalDate,
    /** Null leaves the night stored before as it is. */
    val night: Sleep?,
    /** All the day's naps, so an empty list removes those stored before. Null leaves them as they are. */
    val naps: List<Sleep>?,
) : StrapRecord

/** The two ways straps work out heart rate variability. Their numbers can't be compared. */
enum class HrvMeasure { RMSSD, SDNN }

data class HrvRecord(val time: Long, val ms: Double, val measure: HrvMeasure) : StrapRecord

/** Resting heart rate of the day [time] is in. */
data class RestingHeartRateRecord(val time: Long, val bpm: Int) : StrapRecord

data class BloodOxygenRecord(val time: Long, val percent: Int) : StrapRecord

data class SkinTemperatureRecord(val time: Long, val celsius: Float) : StrapRecord

/** Breaths a minute, measured asleep. */
data class BreathingRateRecord(val time: Long, val perMinute: Int) : StrapRecord
