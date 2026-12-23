package com.fernandocorreia.khepri.feature.workout.domain.model

import com.fernandocorreia.khepri.core.model.AppError

/** The server's timed session behind a workout, which is where calories and the coach's view of it come from. */
data class RecordedSession(
    val id: String,
    val activityName: String,
    val status: Status,
    val caloriesBurned: Double? = null,
) {
    enum class Status {
        Active,
        Paused,
        Completed,
        Cancelled,
    }

    val isOpen: Boolean
        get() = status == Status.Active || status == Status.Paused
}

/** Something about the server's side worth saying. The workout goes on whatever it is. */
sealed interface WorkoutNotice {
    /** Another session was already running on the account, and this workout goes on in it. */
    data class Continuing(val activityName: String) : WorkoutNotice

    data class NotRecorded(val error: AppError) : WorkoutNotice

    /** The workout ended here and the server did not record the end. */
    data class NotStopped(val error: AppError) : WorkoutNotice

    /** The server did not take a pause, a resume or a discard. */
    data class Problem(val error: AppError) : WorkoutNotice
}
