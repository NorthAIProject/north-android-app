package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** The server's activity timer. */
interface WorkoutTimer {
    /** Starts the timer. [planWeekday] is the plan day the workout is for, which finishing it completes. */
    suspend fun start(planWeekday: String): Outcome<RecordedSession>

    /** The session open on the account, from any device. */
    suspend fun open(): Outcome<RecordedSession?>

    /** The account's last sessions, open or over, newest first. */
    suspend fun recent(): Outcome<List<RecordedSession>>

    suspend fun pause(id: String): Outcome<RecordedSession>

    suspend fun resume(id: String): Outcome<RecordedSession>

    suspend fun stop(id: String): Outcome<RecordedSession>

    suspend fun cancel(id: String): Outcome<Unit>

    /** Records a workout that is already over, with no timer. */
    suspend fun log(startedAt: Instant, moving: Duration): Outcome<RecordedSession>
}

/** The [OwedEnd]s of the account, written down. */
interface OwedEnds {
    suspend fun all(): List<OwedEnd>

    /** Takes the place of an earlier one for the same workout. */
    suspend fun add(end: OwedEnd)

    suspend fun remove(end: OwedEnd)
}

/** Sets as they are lifted. */
interface LiftSets {
    /** The last workout's sets for each of [keys] that has one. */
    suspend fun last(keys: List<String>): Outcome<Map<String, List<PastSet>>>

    /** Where to start each of [keys] that has enough history. */
    suspend fun next(keys: List<String>): Outcome<Map<String, NextSet>>

    /** Sends [set] as part of the timed session [sessionId]; answers the server's id for it. */
    suspend fun log(set: LoggedSet, sessionId: String?): Outcome<String>

    suspend fun delete(id: String): Outcome<Unit>
}

/** The workout written down, to be picked up after the app was killed. */
interface WorkoutStore {
    /** Null when there is none, or it is unreadable or too old; either of those is deleted. */
    suspend fun load(): Workout?

    suspend fun save(workout: Workout)

    suspend fun clear()
}

/** The workout outside the app, while it goes on. */
interface WorkoutPresence {
    fun show(workout: Workout)

    fun end()
}

/** Says "rest over" while the app is not in front. One at a time. */
interface RestAlerts {
    /** Calls [onOver] at the end of [rest], in a sleeping phone too. Takes the place of any earlier one. */
    fun schedule(rest: RestEnd, onOver: () -> Unit)

    /** Says that [rest] is over. */
    fun ring(rest: RestEnd)

    /** Takes it back, waiting or shown. */
    fun cancel()
}

/** What else wants to know of a finished workout, such as the phone's health record. */
fun interface FinishedWorkouts {
    suspend fun finished(start: Instant, end: Instant)
}

/** Everything a [WorkoutSession] talks to. */
class WorkoutPorts
@Inject
constructor(
    val timer: WorkoutTimer,
    val lifts: LiftSets,
    val ends: SessionEnds,
    val store: WorkoutStore,
    val presence: WorkoutPresence,
    val alerts: RestAlerts,
    val finished: FinishedWorkouts,
    val grace: BackgroundGrace,
    val bus: DataChangeBus,
)
