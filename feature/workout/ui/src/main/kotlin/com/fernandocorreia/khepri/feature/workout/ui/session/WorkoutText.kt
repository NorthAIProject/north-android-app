package com.fernandocorreia.khepri.feature.workout.ui.session

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import java.time.Duration

@Composable
@ReadOnlyComposable
internal fun WorkoutNotice.text(): String =
    when (this) {
        is WorkoutNotice.Continuing ->
            stringResource(R.string.continuing_the_x_session_already_running, activityName.lowercase())
        is WorkoutNotice.NotRecorded ->
            stringResource(R.string.this_workout_is_not_being_recorded_x, error.description())
        is WorkoutNotice.NotStopped ->
            stringResource(R.string.the_workout_finished_here_but_the_server, error.description())
        is WorkoutNotice.Problem -> error.description()
    }

/** The day's focus, or "Workout" for an imported day that has none. */
@Composable
@ReadOnlyComposable
internal fun WorkoutDay.title(): String = focus.ifBlank { stringResource(R.string.workout) }

/** "04:05", "1:12:05". */
internal fun Duration.clock(): String = DateUtils.formatElapsedTime(seconds)

/** Figures of one width, for numbers that change in place. */
internal const val TABULAR = "tnum"
