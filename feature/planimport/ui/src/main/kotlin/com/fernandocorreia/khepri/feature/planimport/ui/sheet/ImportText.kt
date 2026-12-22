package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage
import com.fernandocorreia.khepri.feature.planimport.ui.components.weekdayName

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

/** "Monday: 16 g over on carbs (94 of 78 g)", a line for each day, and what to do about it. */
@Composable
internal fun PlanOverage.explanation(): String {
    val lines = days.map { day ->
        val parts =
            day.excesses.map { excess ->
                stringResource(
                    R.string.x_g_over_on_x_x_of_x_g,
                    excess.over,
                    stringResource(
                        when (excess.macro) {
                            PlanOverage.Macro.Protein -> R.string.protein
                            PlanOverage.Macro.Carbs -> R.string.carbs
                            PlanOverage.Macro.Fat -> R.string.fat
                        }
                    ),
                    excess.consumed,
                    excess.target,
                )
            }
        stringResource(R.string.x_x_7, weekdayName(day.weekday, appLocale()), parts.joinToString(", "))
    }
    val advice =
        stringResource(if (canConfirm) R.string.save_it_anyway else R.string.easy_plans_stay_within_your_target)
    return (lines + advice).joinToString("\n")
}
