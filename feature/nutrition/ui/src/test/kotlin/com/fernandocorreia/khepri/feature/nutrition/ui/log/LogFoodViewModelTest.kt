package com.fernandocorreia.khepri.feature.nutrition.ui.log

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggableMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealOption
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadLoggableMeals
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogIngredient
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogPlanMeal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeFoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.components.IngredientSearch
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LogFoodViewModelTest : ModelTest() {
    private val food = FakeFoodLog()
    private val ingredients = FakeIngredients()
    private val plans =
        FakeMealPlans().also {
            val lunch = PlanMeal("Lunch", listOf(MealOption("lunch", 1, 610.0, emptyList())))
            // 2026-10-14 is a Wednesday, 3 from Sunday.
            val days = listOf(PlanDay("wed", weekday = 3, listOf(lunch)))
            it.every = Outcome.Ok(listOf(MealPlan("p", "Week", "", "mid_carb", PlanMode.Easy, days)))
        }
    private val model by lazy {
        LogFoodViewModel(
            SearchIngredients(ingredients),
            LoadLoggableMeals(plans, clock),
            LogIngredient(food, writes),
            LogPlanMeal(food, writes),
            navigator,
        )
    }

    private val state
        get() = model.state.value

    private fun send(event: LogFoodEvent) {
        model.onEvent(event)
        advance()
    }

    @Test
    fun `today's meals are offered until something is searched`() {
        assertFalse(LogFoodUiState().isReady)
        watch(model.state)
        assertEquals(listOf("lunch"), state.offeredMeals.map { it.id })
        assertEquals(listOf(""), ingredients.searches)
        send(LogFoodEvent.Search("o"))
        send(LogFoodEvent.Search("oa"))
        assertEquals(emptyList<LoggableMeal>(), state.offeredMeals)
        advance(IngredientSearch.PAUSE_MS)
        assertEquals(listOf("", "oa"), ingredients.searches)
    }

    @Test
    fun `a picked food starts at its serving, or at 100 g without one`() {
        watch(model.state)
        send(LogFoodEvent.Pick(previewFoods[0]))
        assertEquals(40, state.grams)
        assertEquals(151.6, state.calories, 0.001)
        send(LogFoodEvent.Pick(previewFoods[1].copy(servingGrams = 0.0)))
        assertEquals(100, state.grams)
    }

    @Test
    fun `the grams shown are logged once, and the sheet closes`() {
        watch(model.state)
        send(LogFoodEvent.LogPicked)
        send(LogFoodEvent.Pick(previewFoods[0]))
        send(LogFoodEvent.Grams(45))
        food.gate = CompletableDeferred()
        send(LogFoodEvent.LogPicked)
        assertTrue(state.saving)
        send(LogFoodEvent.LogMeal("lunch"))
        send(LogFoodEvent.Cancel)
        assertEquals(emptyList<Route>(), navigator.closed)
        food.gate?.complete(Unit)
        advance()
        assertEquals(listOf("log oats 45.0"), food.writes)
        assertEquals(listOf<Route>(Sheet.LogFood), navigator.closed)
    }

    @Test
    fun `a meal that is not logged keeps the sheet`() {
        food.write = Outcome.Err(offline)
        watch(model.state)
        send(LogFoodEvent.LogMeal("lunch"))
        assertEquals(offline, state.error)
        assertFalse(state.saving)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `plans that do not load leave the ingredients to choose from`() {
        val loaded = plans.every
        plans.every = Outcome.Err(offline)
        watch(model.state)
        assertTrue(state.isReady)
        assertEquals(offline, state.error)
        assertEquals(previewFoods, state.search.found)
        plans.every = loaded
        send(LogFoodEvent.Retry)
        assertEquals(1, state.offeredMeals.size)
        assertEquals(null, state.error)
    }
}
