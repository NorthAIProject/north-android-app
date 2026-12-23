package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description

@Composable
@ReadOnlyComposable
internal fun ImportNote.text(): String =
    when (this) {
        ImportNote.TwoPlans -> stringResource(R.string.this_file_has_a_workout_plan_and_a_meal)
        is ImportNote.OtherKind ->
            stringResource(
                when (kind) {
                    PlanKind.Workout -> R.string.this_is_a_workout_plan_once_saved_its_in
                    PlanKind.Meal -> R.string.this_is_a_meal_plan_once_saved_its_in
                }
            )
        is ImportNote.Unread -> reason
    }

@Composable
@ReadOnlyComposable
internal fun ImportProblem.text(): String =
    when (this) {
        ImportProblem.UnreadableFile -> stringResource(R.string.that_file_couldnt_be_read)
        ImportProblem.UnreadablePhoto -> stringResource(R.string.that_photo_couldnt_be_read)
        ImportProblem.TooLarge -> stringResource(R.string.that_file_is_larger_than_10_mb)
        ImportProblem.NoCamera -> stringResource(R.string.plan_import_no_camera)
        is ImportProblem.Failed -> error.importSentence() ?: error.description()
    }

/** The server's own sentence for a refused file or draft ("This PDF is password-protected."), not the summary. */
internal fun AppError.importSentence(): String? =
    (this as? AppError.FieldValidation)?.let { it.fields["file"] ?: it.fields["plan"] }
