package com.fernandocorreia.khepri.feature.nutrition.ui.plans

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlans
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshMealPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlans
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MealPlansViewModelTest : ModelTest() {
    private val plans = FakeMealPlans().also { it.list.answer = Outcome.Ok(previewPlans) }
    private val model by lazy {
        MealPlansViewModel(
            ObserveMealPlans(plans),
            RefreshMealPlans(plans),
            DeleteMealPlan(plans, writes),
            navigator,
            clock,
            bus,
        )
    }
    private val state
        get() = model.state.value

    private fun send(event: MealPlansEvent) {
        model.onEvent(event)
        advance()
    }

    @Test
    fun `a plan is deleted only after the question`() {
        watch(model.state)
        send(MealPlansEvent.AskDelete(previewPlans[0]))
        send(MealPlansEvent.Keep)
        send(MealPlansEvent.Delete)
        assertEquals(emptyList<String>(), plans.deleted)
        plans.write = Outcome.Err(offline)
        send(MealPlansEvent.AskDelete(previewPlans[0]))
        send(MealPlansEvent.Delete)
        assertEquals(listOf("weeks"), plans.deleted)
        assertEquals(offline, state.error)
        assertEquals(emptySet<String>(), state.deleting)
        assertNull(state.asking)
        assertEquals(previewPlans, (state.page.content as Loadable.Content).value)
    }

    @Test
    fun `it opens a plan, and the ways to a new one`() {
        val asked =
            listOf(
                MealPlansEvent.Open(previewPlans[1]),
                MealPlansEvent.NewPlan,
                MealPlansEvent.ImportPlan,
                MealPlansEvent.BuildPlan,
            )
        asked.forEach(model::onEvent)
        val opened =
            listOf(
                Route.MealPlan("race", "Race week"),
                Sheet.NewMealPlan,
                Sheet.PlanImport(PlanKind.Meal),
                Sheet.BuildMealPlan,
            )
        assertEquals(opened, navigator.pushed)
    }
}
