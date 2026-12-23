package com.fernandocorreia.khepri.feature.nutrition.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.AppTab.Today
import com.fernandocorreia.khepri.core.testing.FakeReading
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.core.ui.capture.CaptureStep
import com.fernandocorreia.khepri.core.ui.capture.CaptureUiState
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.IngredientsContent
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.IngredientsEvent
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.IngredientsUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.NewIngredientContent
import com.fernandocorreia.khepri.feature.nutrition.ui.ingredients.NewIngredientUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.log.LogFoodContent
import com.fernandocorreia.khepri.feature.nutrition.ui.log.LogFoodUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewMeals
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionFrame
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionPart
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogContent
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogEvent
import com.fernandocorreia.khepri.feature.nutrition.ui.today.FoodLogUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.today.previewLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class NutritionScreenshotTest : NutritionShots() {
    private val stale =
        Staleness(offline = true, Instant.parse("2026-10-14T07:05:00Z"), LocalDate.of(2026, 10, 14), ZoneOffset.UTC)

    @Test
    fun `today against the goal`() {
        val events = mutableListOf<FoodLogEvent>()
        var state by mutableStateOf(FoodLogUiState(PageState(Loadable.Content(previewLog))))
        shots.show {
            NutritionFrame(NutritionPart.Today, onEvent = {}) { FoodLogContent(state, onEvent = { events += it }) }
        }
        everyVariant("food_log")
        tap("eaten-oats-options")
        shots.captureScreen("food_log_menu")
        tap("delete-food")
        assertEquals(listOf<FoodLogEvent>(FoodLogEvent.Delete("oats")), events)
        // Touch and hold on the row opens the same menu.
        compose.onNodeWithTag("eaten-lunch", useUnmergedTree = true).performTouchInput { longClick() }
        tap("delete-food")
        assertEquals(FoodLogEvent.Delete("lunch"), events.last())
        state =
            FoodLogUiState(
                PageState(Loadable.Content(previewLog.copy(eaten = previewLog.eaten.take(1))), stale),
                deleting = setOf("oats"),
                error = offline,
            )
        shots.capture("food_log_offline")
        val nothing = PlanMacros(0.0, 0.0, 0.0, 0.0)
        state = FoodLogUiState(PageState(Loadable.Content(FoodLog(previewLog.date, emptyList(), nothing))))
        shots.capture("food_log_empty")
        state = FoodLogUiState(PageState(Loadable.Failed(offline)))
        shots.capture("food_log_failed")
        state = FoodLogUiState()
        shots.capture("food_log_loading")
    }

    @Test
    fun ingredients() {
        val events = mutableListOf<IngredientsEvent>()
        var state by mutableStateOf(IngredientsUiState(IngredientResults(found = previewFoods)))
        shots.show {
            NutritionFrame(NutritionPart.Ingredients, onEvent = {}) {
                IngredientsContent(state, onEvent = { events += it })
            }
        }
        everyVariant("ingredients")
        tap("ingredient-bread-options")
        tap("delete-ingredient")
        assertEquals(listOf<IngredientsEvent>(IngredientsEvent.Delete("bread")), events)
        state = IngredientsUiState(IngredientResults("zzz", emptyList()), error = offline)
        shots.capture("ingredients_nothing")
        state = IngredientsUiState(IngredientResults(error = offline))
        shots.capture("ingredients_failed")
        state = IngredientsUiState()
        shots.capture("ingredients_loading")
    }

    @Test
    fun `logging food`() {
        var state by mutableStateOf(LogFoodUiState(IngredientResults(found = previewFoods), previewMeals))
        shots.show { OnBackground { LogFoodContent(state, onEvent = {}) } }
        everyVariant("log_food")
        state = state.copy(picked = previewFoods[0], grams = 40)
        everyVariant("log_food_picked")
        state = state.copy(saving = true)
        shots.capture("log_food_saving")
        state = LogFoodUiState(IngredientResults(found = emptyList()), emptyList(), error = offline)
        shots.capture("log_food_failed")
        state = LogFoodUiState()
        shots.capture("log_food_loading")
    }

    @Test
    fun `a sentence read before it is logged`() {
        val reading =
            FakeReading(
                listOf(
                    CaptureItem("food", "two eggs"),
                    CaptureItem("food", "a slice of toast", uncertain = true),
                    CaptureItem("habit", "meditated", problem = "You are not keeping a habit called \"Meditate\"."),
                ),
                listOf("went for a walk"),
            )
        val asked = CaptureUiState("Two eggs and a slice of toast", step = CaptureStep.Reading)
        val read = asked.copy(reading = reading, chosen = setOf(0, 1), step = null)
        var capture by mutableStateOf(asked)
        val sheet = LogFoodUiState(IngredientResults(found = previewFoods), emptyList())
        shots.show { OnBackground { LogFoodContent(sheet.copy(capture = capture), onEvent = {}) } }
        shots.capture("capture_reading")
        capture = read
        everyVariant("capture_read")
        capture = read.copy(step = CaptureStep.Logging)
        shots.capture("capture_logging")
        capture = read.copy(reading = FakeReading(emptyList(), listOf("went for a walk")), chosen = emptySet())
        shots.capture("capture_not_understood")
        capture = CaptureUiState(result = CaptureOutcome(written = 2, failed = 1))
        shots.capture("capture_partly_saved")
        capture = read.copy(error = offline)
        shots.capture("capture_failed")
    }

    @Test
    fun `a new ingredient`() {
        var state by mutableStateOf(NewIngredientUiState("Rye bread", calories = 250.0, proteinG = 9.5, fatG = 3.0))
        shots.show { OnBackground { NewIngredientContent(state, onEvent = {}) } }
        everyVariant("new_ingredient")
        state = NewIngredientUiState(error = offline)
        shots.capture("new_ingredient_failed")
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
    }
}

/** A sheet's own background, which the sheet's window draws in the app. */
@Composable
internal fun OnBackground(content: @Composable () -> Unit) {
    Surface(color = KhepriTheme.colors.card, contentColor = KhepriTheme.colors.cardForeground, content = content)
}
