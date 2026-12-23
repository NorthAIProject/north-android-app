package com.fernandocorreia.khepri.feature.nutrition.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.NothingFound
import com.fernandocorreia.khepri.feature.nutrition.ui.components.Waiting
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.title
import kotlin.math.roundToInt

@Composable
fun LogFoodScreen(viewModel: LogFoodViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    LogFoodContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LogFoodContent(state: LogFoodUiState, onEvent: (LogFoodEvent) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberScrollState()
    LaunchedEffect(state.picked?.id) {
        if (state.picked == null) return@LaunchedEffect
        // What was picked opens over the list, which may be scrolled away from it.
        keyboard?.hide()
        scroll.scrollTo(0)
    }
    Column(modifier.fillMaxSize().imePadding().testTag("log-food-sheet")) {
        SheetHeader(
            stringResource(R.string.log_food),
            onCancel = { onEvent(LogFoodEvent.Cancel) },
            canCancel = !state.saving,
        )
        SearchField(
            state.search.query,
            stringResource(R.string.search_ingredients),
            { onEvent(LogFoodEvent.Search(it)) },
            "food-search",
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            (state.error ?: state.search.error)?.let {
                ErrorLine(it, "log-food-error", onRetry = { onEvent(LogFoodEvent.Retry) })
            }
            state.picked?.let { Picked(it, state, onEvent) }
            if (state.isReady) Choices(state, onEvent) else Waiting()
        }
    }
}

@Composable
private fun Picked(food: Ingredient, state: LogFoodUiState, onEvent: (LogFoodEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        GroupedSection(header = food.name) {
            StepperRow(
                stringResource(R.string.x_g_2, state.grams),
                state.grams,
                LogFoodUiState.GRAMS,
                onChange = { onEvent(LogFoodEvent.Grams(it)) },
                tag = "log-grams",
                step = LogFoodUiState.GRAMS_STEP,
                enabled = !state.saving,
            )
            GroupedRow(Modifier.testTag("log-calories")) {
                LabeledValue(stringResource(R.string.calories), kcalText(state.calories))
            }
        }
        ProminentButton(
            stringResource(R.string.log_it),
            onClick = { onEvent(LogFoodEvent.LogPicked) },
            loading = state.saving,
            modifier = Modifier.testTag("log-it"),
        )
    }
}

@Composable
private fun Choices(state: LogFoodUiState, onEvent: (LogFoodEvent) -> Unit) {
    if (state.offeredMeals.isNotEmpty()) {
        GroupedSection(header = stringResource(R.string.from_your_plans)) {
            state.offeredMeals.forEach { meal ->
                GroupedRow(
                    Modifier.testTag("log-meal-${meal.id}"),
                    onClick = { onEvent(LogFoodEvent.LogMeal(meal.id)) },
                    enabled = !state.saving,
                ) {
                    LabeledValue(meal.title(), kcalText(meal.calories))
                }
            }
        }
    }
    val found = state.search.found
    when {
        found == null -> if (state.search.error == null) Waiting()
        found.isEmpty() -> NothingFound()
        else ->
            GroupedSection(header = stringResource(R.string.ingredients)) {
                found.forEach { food ->
                    GroupedRow(
                        Modifier.testTag("pick-${food.id}"),
                        onClick = { onEvent(LogFoodEvent.Pick(food)) },
                        enabled = !state.saving,
                    ) {
                        LabeledValue(
                            food.name,
                            stringResource(R.string.x_kcal_100_g, food.per100g.calories.roundToInt()),
                        )
                    }
                }
            }
    }
}

@Preview
@Composable
private fun LogFoodPreview() {
    KhepriTheme {
        LogFoodContent(
            LogFoodUiState(
                IngredientResults(found = previewFoods),
                previewMeals,
                picked = previewFoods.first(),
                grams = 40,
            ),
            onEvent = {},
        )
    }
}

internal val previewFoods =
    listOf(
        Ingredient("oats", "Rolled oats", own = false, servingGrams = 40.0, PlanMacros(379.0, 13.2, 67.7, 6.5)),
        Ingredient("bread", "My rye bread", own = true, servingGrams = 100.0, PlanMacros(250.0, 9.0, 49.0, 3.0)),
    )

internal val previewMeals =
    listOf(
        LoggableMeal("breakfast", "Training weeks", "Breakfast", calories = 420.0),
        LoggableMeal(
            "fish",
            "Training weeks",
            "Lunch",
            calories = 610.0,
            option = MealOption("fish", place = 2, calories = 610.0, portions = emptyList()),
        ),
    )
