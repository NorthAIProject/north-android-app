package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay

/**
 * The days a workout can be started from. Answered by the training feature's data from the plan it shows, so the
 * followed plan's days are there with no connection.
 */
public fun interface WorkoutDays {
    /** The day [dayIndex] of [planId], trained on [weekday]. */
    public suspend fun day(planId: String, dayIndex: Int, weekday: String): Outcome<WorkoutDay>
}
