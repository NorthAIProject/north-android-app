package com.fernandocorreia.khepri.feature.workout.domain.model

import com.fernandocorreia.khepri.core.model.AppError
import java.time.Duration
import java.time.Instant

/** The server's timed session behind a workout, which is where calories and the coach's view of it come from. */
data class RecordedSession(
    val id: String,
    val activityName: String,
    val status: Status,
    val caloriesBurned: Double? = null,
    /** When the server's timer started; null in one kept from an earlier launch. */
    val startedAt: Instant? = null,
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

/**
 * A workout that is over on the phone and not yet on the server. It is kept until the server answers: a session left
 * open would take the next workout for its own and time it from this one's start. [startedAt] tells one from another.
 */
data class OwedEnd(
    /** Null when the server never answered the start, so whether it has a session is not known. */
    val sessionId: String?,
    val startedAt: Instant,
    val endedAt: Instant,
    val moving: Duration,
    /** Thrown away, not finished. */
    val discarded: Boolean,
    /** Its session is gone already, and the workout is still to be recorded in its place. */
    val cancelled: Boolean = false,
)

/** Whether this is the session [end]'s workout started. The server's clock and the phone's need not agree exactly. */
internal fun RecordedSession.isOf(end: OwedEnd): Boolean =
    if (end.sessionId != null) id == end.sessionId
    else startedAt?.let { it >= end.startedAt - CLOCK_SLACK && it <= end.endedAt + CLOCK_SLACK } == true

internal val CLOCK_SLACK: Duration = Duration.ofMinutes(2)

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
