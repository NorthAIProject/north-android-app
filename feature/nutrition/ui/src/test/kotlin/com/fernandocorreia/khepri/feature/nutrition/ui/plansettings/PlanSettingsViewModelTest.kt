package com.fernandocorreia.khepri.feature.nutrition.ui.plansettings

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.previewPlan
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class PlanSettingsViewModelTest : ModelTest() {
    private val route = Sheet.MealPlanSettings("weeks")
    private val plan = previewPlan.copy(description = "For the race")
    private val plans = FakeMealPlan().also { it.plan.held.value = Cached(plan, Instant.EPOCH) }
    private val saved = SavedStateHandle()

    private fun open() =
        PlanSettingsViewModel(
                route,
                LoadMealPlan(plans),
                EditMealPlan(plans, immediateAccountWrites(), bus),
                navigator,
                saved,
            )
            .also { watch(it.state) }

    private fun PlanSettingsViewModel.send(vararg events: PlanSettingsEvent) {
        events.forEach(::onEvent)
        advance()
    }

    private val sent
        get() = plans.edits.last().first

    @Test
    fun `the plan's mode and description go back with its name and share`() {
        val model = open()
        assertEquals(40, model.state.value.customPct)
        model.send(PlanSettingsEvent.Name(" "), PlanSettingsEvent.Save)
        assertFalse(model.state.value.canSave)
        model.send(PlanSettingsEvent.Name(" Race "), PlanSettingsEvent.CustomShare(45), PlanSettingsEvent.Save)
        assertEquals(MealPlanEdit.Settings("Race", "For the race", "custom", PlanMode.Advanced, 45.0), sent)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `nothing is changed before the plan is read, and one that cannot be read is asked for again`() {
        plans.plan.held.value = null
        plans.plan.answer = Outcome.Err(offline)
        val model = open()
        assertEquals(offline, model.state.value.unread)
        model.send(PlanSettingsEvent.Name("R"))
        plans.plan.answer = Outcome.Ok(plan)
        model.send(PlanSettingsEvent.Retry)
        assertEquals(listOf(plan.name, plan.carbType), listOf(model.state.value.name, model.state.value.carbType))
        assertEquals(null, model.state.value.unread)
    }

    @Test
    fun `only a custom plan sends a share, and only an advanced one offers it`() {
        open().send(PlanSettingsEvent.Carbs("low_carb"), PlanSettingsEvent.Save)
        assertEquals(MealPlanEdit.Settings(plan.name, "For the race", "low_carb", PlanMode.Advanced), sent)
        plans.plan.held.value = Cached(plan.copy(mode = PlanMode.Easy), Instant.EPOCH)
        val restored = open().state.value
        assertEquals("low_carb", restored.carbType)
        assertFalse("custom" in restored.carbTypes)
    }
}
