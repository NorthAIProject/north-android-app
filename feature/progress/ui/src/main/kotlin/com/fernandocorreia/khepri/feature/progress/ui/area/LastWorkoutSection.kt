package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.charts.BandBarChart
import com.fernandocorreia.khepri.core.charts.BandBarRow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.ExerciseVolume
import com.fernandocorreia.khepri.feature.progress.domain.model.LastWorkout
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartKeys
import com.fernandocorreia.khepri.feature.progress.ui.components.KeyMark
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.volumeText

/** The last guided workout in a sentence, and each exercise's volume with a tick at the time before. */
@Composable
internal fun LastWorkoutSection(workout: LastWorkout, units: StatsUnits) {
    val lifted = workout.exercises.filter { it.volumeKg > 0 || (it.previousVolumeKg ?: 0.0) > 0 }
    GroupedSection(Modifier.testTag("area-last-workout"), header = title(workout)) {
        GroupedRow { BodyText(workout.sentence) }
        if (lifted.isNotEmpty()) {
            GroupedRow {
                Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                    val isCompared = lifted.any { it.previousVolumeKg != null }
                    QuietText(
                        stringResource(
                            if (isCompared) R.string.volume_per_exercise_this_session_against
                            else R.string.workout_volume_per_exercise
                        )
                    )
                    BandBarChart(lifted.map { row(it, units) })
                    if (isCompared) {
                        ChartKeys(
                            listOf(
                                KeyMark.Filled to stringResource(R.string.this_session),
                                KeyMark.Tick to stringResource(R.string.last_time),
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun title(workout: LastWorkout): String {
    val weekday = workout.weekday
    val focus = workout.focus
    return when {
        weekday == null -> stringResource(R.string.last_workout)
        focus.isNullOrEmpty() -> stringResource(R.string.last_workout_x, weekday)
        else -> stringResource(R.string.last_workout_x_x, weekday, focus)
    }
}

@Composable
private fun row(exercise: ExerciseVolume, units: StatsUnits): BandBarRow {
    val now = units.volumeText(exercise.volumeKg)
    val before = exercise.previousVolumeKg?.let { stringResource(R.string.last_time_x, units.volumeText(it)) }
    return BandBarRow(
        label = exercise.name,
        value = exercise.volumeKg,
        valueText = now,
        description = listOfNotNull(stringResource(R.string.x_x_7, exercise.name, now), before).joinToString(". "),
        previous = exercise.previousVolumeKg,
    )
}
