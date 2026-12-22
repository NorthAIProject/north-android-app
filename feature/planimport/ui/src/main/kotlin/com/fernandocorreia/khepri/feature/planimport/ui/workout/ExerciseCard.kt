package com.fernandocorreia.khepri.feature.planimport.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.domain.model.ExerciseField
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutEdit
import com.fernandocorreia.khepri.feature.planimport.ui.components.Flags
import com.fernandocorreia.khepri.feature.planimport.ui.components.RemoveButton

/** One imported exercise, every field editable and blank when the file was silent. */
@Composable
internal fun ExerciseCard(exercise: WorkoutDraft.Exercise, onEdit: (WorkoutEdit) -> Unit) {
    val typed: (ExerciseField) -> (String) -> Unit = { field ->
        { text -> onEdit(WorkoutEdit.Exercise(exercise.id, field, text)) }
    }
    SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KhepriTextField(
                    value = exercise.name,
                    onValueChange = typed(ExerciseField.Name),
                    label = stringResource(R.string.exercise),
                    modifier = Modifier.weight(1f).testTag("import-exercise-name"),
                )
                RemoveButton(
                    exercise.name,
                    { onEdit(WorkoutEdit.RemoveExercise(exercise.id)) },
                    "import-remove-exercise",
                )
            }
            Pair {
                CountField(exercise.sets, typed(ExerciseField.Sets), stringResource(R.string.sets), it)
                KhepriTextField(exercise.reps, typed(ExerciseField.Reps), stringResource(R.string.reps), it)
            }
            Pair {
                KhepriTextField(exercise.load, typed(ExerciseField.Load), stringResource(R.string.load), it)
                CountField(exercise.restSeconds, typed(ExerciseField.Rest), stringResource(R.string.rest_s), it)
            }
            KhepriTextField(
                value = exercise.notes,
                onValueChange = typed(ExerciseField.Notes),
                label = stringResource(R.string.notes),
                singleLine = false,
            )
            Flags(exercise.flags)
        }
    }
}

/** Two fields side by side, each given its half, or one under the other at large text. */
@Composable
private fun Pair(fields: @Composable (Modifier) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale >= LARGE_TEXT) 1 else 2,
    ) {
        // A text field asks for 280 dp, which would put each on its own line; the weight then stretches it.
        fields(Modifier.weight(1f).width(1.dp))
    }
}

@Composable
private fun CountField(value: Int?, onType: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    KhepriTextField(
        value = value?.toString().orEmpty(),
        onValueChange = onType,
        label = label,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

private const val LARGE_TEXT = 1.5f
