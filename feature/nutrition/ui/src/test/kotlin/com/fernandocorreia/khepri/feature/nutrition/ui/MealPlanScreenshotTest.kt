package com.fernandocorreia.khepri.feature.nutrition.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientResults
import com.fernandocorreia.khepri.feature.nutrition.ui.daytarget.CarbRule
import com.fernandocorreia.khepri.feature.nutrition.ui.daytarget.DayTargetContent
import com.fernandocorreia.khepri.feature.nutrition.ui.daytarget.DayTargetUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import com.fernandocorreia.khepri.feature.nutrition.ui.newplan.MealPlanForm
import com.fernandocorreia.khepri.feature.nutrition.ui.newplan.NewMealPlanContent
import com.fernandocorreia.khepri.feature.nutrition.ui.newplan.NewMealPlanUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.newplan.previewOptions
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.MealPlanContent
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.MealPlanEvent
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.MealPlanUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanEditState
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.PlanQuestion
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.previewPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.plans.MealPlansContent
import com.fernandocorreia.khepri.feature.nutrition.ui.plans.MealPlansUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.plans.previewPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.plansettings.PlanSettingsContent
import com.fernandocorreia.khepri.feature.nutrition.ui.plansettings.PlanSettingsUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.portion.PortionContent
import com.fernandocorreia.khepri.feature.nutrition.ui.portion.PortionUiState
import com.fernandocorreia.khepri.feature.nutrition.ui.portion.previewPortion
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionFrame
import com.fernandocorreia.khepri.feature.nutrition.ui.root.NutritionPart
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MealPlanScreenshotTest : NutritionShots() {
    @Test
    fun plans() {
        var state by mutableStateOf(MealPlansUiState(PageState(Loadable.Content(previewPlans))))
        shots.show { NutritionFrame(NutritionPart.Plans, onEvent = {}) { MealPlansContent(state, onEvent = {}) } }
        everyVariant("meal_plans")
        state = state.copy(asking = previewPlans[0])
        shots.captureScreen("meal_plans_delete")
        state = MealPlansUiState(PageState(Loadable.Content(emptyList())), error = offline)
        shots.capture("meal_plans_none")
        state = MealPlansUiState(PageState(Loadable.Failed(offline)))
        shots.capture("meal_plans_failed")
        state = MealPlansUiState()
        shots.capture("meal_plans_loading")
    }

    @Test
    fun `a plan`() {
        val events = mutableListOf<MealPlanEvent>()
        var state by mutableStateOf(MealPlanUiState("Training weeks", PageState(Loadable.Content(previewPlan))))
        shots.show { MealPlanContent(state, onEvent = { events += it }) }
        everyVariant("meal_plan")
        scrollTo("meal-plan-scroll", "options-lunch")
        tap("options-lunch")
        scrollTo("meal-plan-scroll", "add-meal-1")
        everyVariant("meal_plan_options")
        tap("portion-oil-options")
        tap("portion-optional")
        assertEquals(MealPlanEvent.Change(MealPlanEdit.PortionOptional("oil", optional = false)), events.last())
        scrollTo("meal-plan-scroll", "add-day")
        state = state.copy(edit = PlanEditState(error = offline))
        tap("add-day")
        shots.captureScreen("meal_plan_add_day")
        tap("add-day-6")
        assertEquals(MealPlanEvent.Change(MealPlanEdit.AddDay(6)), events.last())
        val easy = previewPlan.copy(mode = PlanMode.Easy, carbType = "low_carb", customCarbPct = null, target = null)
        state = MealPlanUiState("Training weeks", PageState(Loadable.Content(easy)))
        scrollTo("meal-plan-scroll", "meal-plan-switch")
        shots.capture("meal_plan_no_target")
        compose.onNodeWithTag("meal-plan-settings").assertIsNotEnabled()
        compose.onNodeWithTag("add-ingredient-lunch").assertDoesNotExist()
        state = MealPlanUiState("Training weeks", PageState(Loadable.Failed(offline)))
        shots.capture("meal_plan_failed")
        state = MealPlanUiState()
        shots.capture("meal_plan_loading")
    }

    @Test
    fun `what a plan asks`() {
        var state by mutableStateOf(MealPlanUiState("Training weeks", PageState(Loadable.Content(previewPlan))))
        shots.show { MealPlanContent(state, onEvent = {}) }
        val monday = previewPlan.days[0]
        val questions =
            mapOf(
                "new_meal" to PlanQuestion.NewMeal("mon"),
                "new_option" to PlanQuestion.NewOption("lunch", "Peixe"),
                "remove_day" to PlanQuestion.RemoveDay(monday),
                "remove_meal" to PlanQuestion.RemoveMeal(monday.meals[0]),
                "switch_to_easy" to PlanQuestion.SwitchToEasy("low_carb"),
            )
        questions.forEach { (name, question) ->
            state = state.copy(asking = question)
            shots.captureScreen("meal_plan_$name")
        }
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.captureScreen("meal_plan_switch_to_easy_2x_pt_pt")
        state = state.copy(asking = null, edit = PlanEditState(over = overage))
        shots.captureScreen("meal_plan_over_2x_pt_pt")
    }

    @Test
    fun `a new plan`() {
        var state by mutableStateOf(NewMealPlanUiState(previewOptions, MealPlanForm("Training weeks")))
        shots.show { OnBackground { NewMealPlanContent(state, onEvent = {}) } }
        everyVariant("new_meal_plan")
        state = state.copy(form = MealPlanForm("", PlanMode.Advanced, "custom", customPct = 45))
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
        compose.onNodeWithTag("meal-plan-weekday-0").performScrollTo()
        shots.capture("new_meal_plan_advanced")
        state = NewMealPlanUiState(previewOptions.copy(target = null))
        shots.capture("new_meal_plan_no_target")
        state = NewMealPlanUiState(error = offline)
        shots.capture("new_meal_plan_failed")
    }

    @Test
    fun `a portion`() {
        var state by mutableStateOf(previewPortion)
        shots.show { OnBackground { PortionContent(state, onEvent = {}) } }
        everyVariant("portion")
        state = PortionUiState(IngredientResults(found = previewFoods), isAlternative = true)
        shots.capture("portion_alternative")
        state = previewPortion.copy(edit = PlanEditState(over = overage))
        shots.captureScreen("portion_over")
    }

    @Test
    fun `a day's target and the plan's settings`() {
        var sheet by mutableStateOf<@Composable () -> Unit>({})
        shots.show { OnBackground { sheet() } }
        val day = DayTargetUiState(1, previewPlan.target, CarbRule.Exact, carbG = 80.0, proteinG = 110.0)
        sheet = { DayTargetContent(day, onEvent = {}) }
        everyVariant("day_target")
        val settings = PlanSettingsUiState("Race", "custom", 45, CarbTypes.PRESETS + CarbTypes.CUSTOM)
        sheet = { PlanSettingsContent(settings, onEvent = {}) }
        everyVariant("plan_settings")
        sheet = { PlanSettingsContent(settings.copy(edit = PlanEditState(error = offline)), onEvent = {}) }
        shots.capture("plan_settings_failed")
        sheet = { PlanSettingsContent(PlanSettingsUiState(), onEvent = {}) }
        shots.capture("plan_settings_loading")
        sheet = { PlanSettingsContent(PlanSettingsUiState(unread = offline), onEvent = {}) }
        shots.capture("plan_settings_unread")
        sheet = { DayTargetContent(DayTargetUiState(unread = offline), onEvent = {}) }
        shots.capture("day_target_unread")
    }
}
