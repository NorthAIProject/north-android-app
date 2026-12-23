package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbType
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import kotlin.math.roundToInt

/** "2200 kcal · 130 g protein · 260 g carbs · 70 g fat". */
@Composable
@ReadOnlyComposable
internal fun PlanMacros.line(): String =
    stringResource(
        R.string.x_kcal_x_g_protein_x_g_carbs_x_g_fat,
        calories.roundToInt(),
        proteinG.roundToInt(),
        carbG.roundToInt(),
        fatG.roundToInt(),
    )

@Composable
@ReadOnlyComposable
internal fun dayCountText(days: Int): String =
    if (days == 1) stringResource(R.string.text_1_day) else stringResource(R.string.x_days, days)

@Composable
@ReadOnlyComposable
internal fun PlanMode.title(): String = stringResource(if (this == PlanMode.Easy) R.string.easy else R.string.advanced)

/** The day's own target in a few words; null when it follows the plan. */
@Composable
internal fun DayTarget.words(): String? =
    listOfNotNull(
            when (val own = carbs) {
                DayTarget.Carbs.Plan -> null
                is DayTarget.Carbs.Band -> stringResource(R.string.x_day_2, carbTypeName(own.type))
                is DayTarget.Carbs.Grams -> stringResource(R.string.x_g_carbs, own.grams.roundToInt())
            },
            proteinG?.let { stringResource(R.string.x_g_protein, it.roundToInt()) },
            fatG?.let { stringResource(R.string.x_g_fat, it.roundToInt()) },
        )
        .joinToString(" · ")
        .ifEmpty { null }

/** "26–45% of your carbs · about 92 g a day". */
@Composable
@ReadOnlyComposable
internal fun CarbType.detail(): String {
    val from = minPct.roundToInt()
    val to = maxPct.roundToInt()
    return aboutGrams?.let { stringResource(R.string.x_x_x_of_your_carbs_about_x_g_a_day, from, to, it.roundToInt()) }
        ?: stringResource(R.string.x_x_x_of_your_carbs, from, to)
}
