package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.weekdayName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import kotlin.math.roundToInt

/** What the option is called: its own label, or "Option 2" by its place. */
@Composable
@ReadOnlyComposable
internal fun MealOption.title(): String = label ?: stringResource(R.string.option_x, place)

/** "Week · Monday · Lunch · Option 2": the day and the option only when they have to be told. */
@Composable
@ReadOnlyComposable
internal fun LoggableMeal.title(): String =
    listOfNotNull(plan, weekday?.let { weekdayName(it, appLocale()) }, meal, option?.title()).joinToString(" · ")

@Composable
@ReadOnlyComposable
internal fun kcalText(calories: Double): String = stringResource(R.string.x_kcal, calories.roundToInt())

@Composable
@ReadOnlyComposable
internal fun gramsText(amount: Double): String = stringResource(R.string.x_g_2, amount.roundToInt())
