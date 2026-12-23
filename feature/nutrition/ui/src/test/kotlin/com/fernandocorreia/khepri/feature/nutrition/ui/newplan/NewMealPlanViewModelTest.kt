package com.fernandocorreia.khepri.feature.nutrition.ui.newplan

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.NewMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.CreateMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadPlanOptions
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NewMealPlanViewModelTest : ModelTest() {
    private val plans = FakeMealPlans().also { it.options = Outcome.Ok(previewOptions) }
    private val saved = SavedStateHandle()
    private val model by lazy { open() }
    private val state
        get() = model.state.value

    private fun open() =
        NewMealPlanViewModel(LoadPlanOptions(plans), CreateMealPlan(plans, writes), navigator, saved, bus)

    private fun send(vararg events: NewMealPlanEvent) {
        events.forEach(model::onEvent)
        advance()
    }

    @Test
    fun `an easy plan takes days from Monday, and the sheet closes`() {
        send(NewMealPlanEvent.Name("  "))
        assertFalse(state.canCreate)
        send(NewMealPlanEvent.Name(" Training weeks "), NewMealPlanEvent.DayCount(5), NewMealPlanEvent.Create)
        val plan = NewMealPlan("Training weeks", PlanMode.Easy, "mid_carb", dayCount = 5)
        assertEquals(listOf(plan), plans.created)
        assertEquals(listOf<Route>(Sheet.NewMealPlan), navigator.closed)
        assertEquals(listOf(DataScope.Nutrition), bus.emitted)
    }

    @Test
    fun `an advanced plan takes its weekdays and a share of its own`() {
        send(
            NewMealPlanEvent.Name("Race"),
            NewMealPlanEvent.Mode(PlanMode.Advanced),
            NewMealPlanEvent.Carbs("custom"),
            NewMealPlanEvent.CustomShare(55),
        )
        listOf(1, 2, 3, 4, 5).forEach { send(NewMealPlanEvent.Weekday(it)) }
        assertFalse(state.canCreate)
        send(NewMealPlanEvent.Weekday(0), NewMealPlanEvent.Weekday(6), NewMealPlanEvent.Create)
        val plan = NewMealPlan("Race", PlanMode.Advanced, "custom", customCarbPct = 55.0, weekdays = listOf(6, 0))
        assertEquals(listOf(plan), plans.created)
    }

    @Test
    fun `going back to easy drops a share of its own for mid carb`() {
        advance()
        assertFalse(state.carbTypes.any { it.id == "custom" })
        send(NewMealPlanEvent.Mode(PlanMode.Advanced), NewMealPlanEvent.Carbs("custom"))
        assertTrue(state.carbTypes.any { it.id == "custom" })
        send(NewMealPlanEvent.Mode(PlanMode.Easy))
        assertEquals("mid_carb", state.form.carbType)
        send(NewMealPlanEvent.Carbs("low_carb"), NewMealPlanEvent.Mode(PlanMode.Advanced))
        assertEquals("low_carb", state.form.carbType)
    }

    @Test
    fun `a target worked out meanwhile opens the form`() {
        plans.options = Outcome.Ok(previewOptions.copy(target = null))
        send(NewMealPlanEvent.Name("Weeks"))
        assertFalse(state.canCreate)
        send(NewMealPlanEvent.SetGoal)
        assertEquals(listOf<Route>(Route.BodyAndGoal), navigator.pushed)
        plans.options = Outcome.Ok(previewOptions)
        bus.changed(DataScope.Nutrition)
        advance()
        assertTrue(state.canCreate)
    }

    @Test
    fun `a failure keeps what was typed, which survives process death too`() {
        plans.options = Outcome.Err(offline)
        advance()
        send(NewMealPlanEvent.Name("Weeks"), NewMealPlanEvent.Mode(PlanMode.Advanced), NewMealPlanEvent.Weekday(6))
        assertEquals(offline, state.error)
        assertNull(state.options)
        plans.options = Outcome.Ok(previewOptions)
        plans.write = Outcome.Err(offline)
        send(NewMealPlanEvent.Retry)
        send(NewMealPlanEvent.Create)
        assertEquals(offline, state.error)
        assertFalse(state.saving)
        val restored = open().also { advance() }.state.value.form
        assertEquals(MealPlanForm("Weeks", PlanMode.Advanced, weekdays = setOf(1, 2, 3, 4, 5, 6)), restored)
    }
}
