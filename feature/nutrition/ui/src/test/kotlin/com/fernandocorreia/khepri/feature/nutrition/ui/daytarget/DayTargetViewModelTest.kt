package com.fernandocorreia.khepri.feature.nutrition.ui.daytarget

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.nutrition.domain.model.DayTarget
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.plan.previewPlan
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DayTargetViewModelTest : ModelTest() {
    private val route = Sheet.MealDayTarget("weeks", "mon")
    private val plans = FakeMealPlan().also { it.plan.held.value = Cached(previewPlan, Instant.EPOCH) }
    private val saved = SavedStateHandle()

    private fun open(route: Sheet.MealDayTarget = this.route) =
        DayTargetViewModel(
                route,
                LoadMealPlan(plans),
                EditMealPlan(plans, immediateAccountWrites(), bus),
                navigator,
                saved,
            )
            .also { watch(it.state) }

    private fun DayTargetViewModel.send(vararg events: DayTargetEvent) {
        events.forEach(::onEvent)
        advance()
    }

    private fun sent() = plans.edits.map { (it.first as MealPlanEdit.ChangeDay).target }

    @Test
    fun `it starts from what the day asks for, and sends it back when nothing is touched`() {
        val model = open()
        assertEquals(CarbRule.Band("low_carb"), model.state.value.rule)
        assertEquals(130.0, model.state.value.limits?.proteinG)
        model.send(DayTargetEvent.Save)
        assertEquals(listOf(previewPlan.days[0].own), sent())
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `exact grams go alone, and left blank follow the plan`() {
        val model = open()
        plans.answers += listOf(Outcome.Err(offline), Outcome.Err(offline))
        model.send(DayTargetEvent.Rule(CarbRule.Exact), DayTargetEvent.Protein(null), DayTargetEvent.Save)
        assertEquals(offline, model.state.value.edit.error)
        model.send(DayTargetEvent.Carbs(80.0), DayTargetEvent.Save)
        assertEquals(listOf(DayTarget(), DayTarget(DayTarget.Carbs.Grams(80.0))), sent())
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `what was typed comes back after process death, blanks too`() {
        open().send(DayTargetEvent.Rule(CarbRule.Plan), DayTargetEvent.Protein(null), DayTargetEvent.Fat(55.5))
        val restored = open().state.value
        assertEquals(DayTarget(fatG = 55.5), restored.toTarget())
    }

    @Test
    fun `nothing is changed before the plan is read, and one that cannot be read is asked for again`() {
        plans.plan.held.value = null
        plans.plan.answer = Outcome.Err(offline)
        val model = open()
        assertEquals(offline, model.state.value.unread)
        model.send(DayTargetEvent.Rule(CarbRule.Plan))
        plans.plan.answer = Outcome.Ok(previewPlan)
        model.send(DayTargetEvent.Retry)
        assertEquals(previewPlan.days[0].own, model.state.value.toTarget())
    }

    @Test
    fun `a day that is gone closes the sheet`() {
        open(Sheet.MealDayTarget("weeks", "sun"))
        assertEquals(listOf<Route>(Sheet.MealDayTarget("weeks", "sun")), navigator.closed)
    }
}
