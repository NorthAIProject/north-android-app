package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.PlanOverage

/**
 * Asks about a save refused for putting days over their target: save it anyway when it can be confirmed, or only OK.
 * [tag] starts the answers' test tags.
 */
@Composable
public fun OverageDialog(
    overage: PlanOverage,
    title: String,
    tag: String,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    QuestionDialog(
        title = title,
        text = overage.explanation(),
        onDismiss = onDismiss,
        confirm = {
            if (overage.canConfirm) {
                DialogAnswer(
                    stringResource(R.string.save_anyway),
                    "$tag-save-anyway",
                    destructive = true,
                    onClick = onSaveAnyway,
                )
            } else {
                DialogAnswer(stringResource(R.string.ok), "$tag-overage-ok", onDismiss)
            }
        },
        dismiss = {
            if (overage.canConfirm) {
                DialogAnswer(stringResource(R.string.cancel), "$tag-overage-cancel", onDismiss)
            }
        },
    )
}

/** "Monday: 16 g over on carbs (94 of 78 g)", a line for each day, and what to do about it. */
@Composable
public fun PlanOverage.explanation(): String {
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
