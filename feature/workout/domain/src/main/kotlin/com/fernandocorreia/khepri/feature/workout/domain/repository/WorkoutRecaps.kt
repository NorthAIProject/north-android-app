package com.fernandocorreia.khepri.feature.workout.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap

fun interface WorkoutRecaps {
    /** The server's recap of the finished timed session [sessionId]. */
    suspend fun recap(sessionId: String): Outcome<WorkoutRecap>
}
