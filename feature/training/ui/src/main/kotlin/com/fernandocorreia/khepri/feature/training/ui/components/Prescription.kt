package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise

/**
 * "3 × 8-12 · 100 kg · rest 90s", leaving out what the plan does not state: an imported one can leave sets, reps or
 * rest blank, and "0 ×" would read as an instruction to do nothing.
 */
@Composable
internal fun prescription(exercise: PlanExercise): String {
    val sets = exercise.setsThisWeek
    val work =
        when {
            sets > 0 && exercise.reps.isNotEmpty() -> stringResource(R.string.x_x_8, sets, exercise.reps)
            sets > 0 -> pluralStringResource(R.plurals.x_sets, sets, sets)
            exercise.reps.isNotEmpty() -> stringResource(R.string.x_reps, exercise.reps)
            else -> stringResource(R.string.sets_reps_not_set)
        }
    val rest = if (exercise.restSeconds > 0) stringResource(R.string.rest_x_s, exercise.restSeconds) else null
    return listOfNotNull(work, exercise.load?.takeIf { it.isNotEmpty() }, rest).joinToString(" · ")
}
