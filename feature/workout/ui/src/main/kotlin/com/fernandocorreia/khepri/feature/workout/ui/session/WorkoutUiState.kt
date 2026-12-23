package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import java.time.Duration
import java.time.Instant

/** The workout under way, or the one just over. With neither a [workout] nor an [error] it is being opened. */
@Immutable
data class WorkoutUiState(
    val workout: Workout? = null,
    /** The movement in hand drawn, once the catalog has answered. */
    val art: ExerciseArtwork? = null,
    /** Set when the workout is finished: the phone's own until the server's answers. */
    val recap: WorkoutRecap? = null,
    val imperial: Boolean = false,
    /** Why the workout asked for could not be opened. */
    val error: AppError? = null,
)

/** What runs by the second. A second counts as passed when it is over, and a rest shows the one it is in. */
@Immutable
data class WorkoutTimes(val moving: Duration = Duration.ZERO, val rest: Duration? = null) {
    companion object {
        private const val NANOS = 1_000_000_000L

        fun of(workout: Workout, now: Instant): WorkoutTimes {
            val rest = workout.restEndsAt?.let { Duration.between(now, it).coerceAtLeast(Duration.ZERO) }
            return WorkoutTimes(
                moving = Duration.ofSeconds(workout.movingTime(now).seconds.coerceAtLeast(0)),
                rest = rest?.plusNanos(NANOS - 1)?.let { Duration.ofSeconds(it.seconds) },
            )
        }
    }
}

sealed interface WorkoutEvent {
    /** The screen shows, with whatever ask it had already taken. */
    data object Shown : WorkoutEvent

    data class Begin(val ask: ScreenAsk.BeginWorkout) : WorkoutEvent

    data object Retry : WorkoutEvent

    data object Foreground : WorkoutEvent

    data object PauseOrResume : WorkoutEvent

    data object EnterSet : WorkoutEvent

    data object LongerRest : WorkoutEvent

    data object SkipRest : WorkoutEvent

    data object HowTo : WorkoutEvent

    data object Finish : WorkoutEvent

    data object Discard : WorkoutEvent

    data object Close : WorkoutEvent

    data object SeeProgress : WorkoutEvent
}

/** What "+15s" adds to a rest, on the screen and in the notification. */
internal val LONGER_REST_BY: Duration = Duration.ofSeconds(15)
