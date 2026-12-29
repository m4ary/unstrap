package org.openstrap.app.data

import org.openstrap.core.scores.Activity
import java.time.LocalDate

/** A day's activity as [RecoveryEngine] works it out from [Activity]'s rules. */
data class ActivityDay(
    val steps: Int,
    val mvpa: Activity.Mvpa,
    /** MVPA-equivalent minutes over the 7 days ending today. */
    val weekEquivalent: Int,
    val distanceMeters: Float?,
    val stepGoal: Int,
    /** Each day's MVPA, worked out the same way, for the [RecoveryEngine.ACTIVITY_DAYS] ending on the day. */
    val byDay: Map<LocalDate, Activity.Mvpa> = emptyMap(),
)
