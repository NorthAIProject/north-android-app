package com.fernandocorreia.khepri.feature.nutrition.ui.portion

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewPortion
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SearchIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeIngredients
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.log.previewFoods
import com.fernandocorreia.khepri.feature.nutrition.ui.overage
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.previewPlan
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PortionViewModelTest : ModelTest() {
    private val plans = FakeMealPlan().also { it.plan.held.value = Cached(previewPlan, Instant.EPOCH) }

    private fun open(mealId: String) =
        PortionViewModel(
                Sheet.MealPortion("weeks", mealId),
                ObserveMealPlan(plans),
                SearchIngredients(FakeIngredients()),
                EditMealPlan(plans, immediateAccountWrites(), bus),
                navigator,
            )
            .also { watch(it.state) }

    private fun PortionViewModel.send(event: PortionEvent) {
        onEvent(event)
        advance()
    }

    @Test
    fun `it says what the day has left, before and after`() {
        val model = open("lunch")
        assertEquals(46.0, model.state.value.left?.proteinG)
        assertNull(model.state.value.after)
        model.send(PortionEvent.Pick(previewFoods[0]))
        assertEquals(100, model.state.value.grams)
        model.send(PortionEvent.Grams(50))
        assertEquals(39.4, model.state.value.after?.proteinG ?: 0.0, 0.001)
    }

    @Test
    fun `a meal that does not count leaves the day as it is`() {
        val option = open("fish").also { it.send(PortionEvent.Pick(previewFoods[0])) }.state.value
        assertTrue(option.isAlternative)
        assertNull(option.left)
        val optional = open("snack").also { it.send(PortionEvent.Pick(previewFoods[0])) }.state.value
        assertFalse(optional.isAlternative)
        assertNull(optional.after)
    }

    @Test
    fun `a refused food keeps the sheet and its question, and closes it once accepted`() {
        val model = open("lunch")
        plans.answers += Outcome.Ok(PlanWrite.Over(overage))
        model.send(PortionEvent.Add)
        model.send(PortionEvent.Pick(previewFoods[0]))
        model.send(PortionEvent.Add)
        assertEquals(overage, model.state.value.edit.over)
        assertEquals(previewFoods[0], model.state.value.picked)
        assertEquals(emptyList<Route>(), navigator.closed)
        model.send(PortionEvent.SaveAnyway)
        val change = MealPlanEdit.AddPortions("lunch", listOf(NewPortion("oats", 100.0)))
        assertEquals(listOf(change to false, change to true), plans.edits)
        assertEquals(listOf<Route>(Sheet.MealPortion("weeks", "lunch")), navigator.closed)
    }
}
