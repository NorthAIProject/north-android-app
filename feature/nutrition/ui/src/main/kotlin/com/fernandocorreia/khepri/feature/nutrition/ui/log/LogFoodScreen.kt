package com.fernandocorreia.khepri.feature.nutrition.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.Waiting
import com.fernandocorreia.khepri.core.ui.capture.CaptureComposer
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Ingredient
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.ui.components.FoodChoices
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.PickedFood
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.rememberPickingScroll
import com.fernandocorreia.khepri.feature.nutrition.ui.components.title

@Composable
fun LogFoodScreen(viewModel: LogFoodViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.isLogging)
    LogFoodContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LogFoodContent(state: LogFoodUiState, onEvent: (LogFoodEvent) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberPickingScroll(state.picked?.id)
    Column(modifier.fillMaxSize().imePadding().testTag("log-food-sheet")) {
        SheetHeader(
            stringResource(R.string.log_food),
            onCancel = { onEvent(LogFoodEvent.Cancel) },
            canCancel = !state.isLogging,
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
            state.picked?.let { food ->
                PickedFood(
                    food,
                    state.grams,
                    action = stringResource(R.string.log_it),
                    saving = state.saving,
                    onGrams = { onEvent(LogFoodEvent.Grams(it)) },
                    onTake = { onEvent(LogFoodEvent.LogPicked) },
                    tag = "log",
                ) {
                    GroupedRow(Modifier.testTag("log-calories")) {
                        LabeledValue(stringResource(R.string.calories), kcalText(state.calories))
                    }
                }
            }
            if (state.offersCapture) {
                Described(state, onEvent)
            }
            if (state.isReady) Choices(state, onEvent) else Waiting("foods-loading")
        }
    }
}

/** iOS's "Describe what you ate". */
@Composable
private fun Described(state: LogFoodUiState, onEvent: (LogFoodEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Eyebrow(
            stringResource(R.string.describe_what_you_ate),
            Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() },
        )
        CaptureComposer(
            stringResource(R.string.two_eggs_and_a_slice_of_toast),
            state.capture,
            onEvent = { onEvent(LogFoodEvent.Capture(it)) },
            enabled = !state.saving,
        )
        Text(
            stringResource(R.string.or_search_for_each_ingredient_below_to),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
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
                    enabled = !state.isLogging,
                ) {
                    LabeledValue(meal.title(), kcalText(meal.calories))
                }
            }
        }
    }
    FoodChoices(
        state.search,
        enabled = !state.isLogging,
        onPick = { onEvent(LogFoodEvent.Pick(it)) },
        header = stringResource(R.string.ingredients),
    )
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
