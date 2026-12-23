package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanWrite
import com.fernandocorreia.khepri.feature.nutrition.domain.model.toEasy
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.EditMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveMealPlan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeMealPlan
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import com.fernandocorreia.khepri.feature.nutrition.ui.overage
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MealPlanViewModelTest : ModelTest() {
    private val route = Route.MealPlan("weeks", "Training weeks")
    private val plans = FakeMealPlan().also { it.plan.answer = Outcome.Ok(previewPlan.copy(name = "Race week")) }
    private val model by lazy {
        MealPlanViewModel(
            route,
            ObserveMealPlan(plans),
            RefreshMealPlan(plans),
            EditMealPlan(plans, immediateAccountWrites(), bus),
            navigator,
            clock,
            bus,
        )
    }
    private val state
        get() = model.state.value

    private val monday = previewPlan.days[0]
    private val lunch = monday.meals[0]
    private val snack = monday.meals[1]

    private fun send(event: MealPlanEvent) {
        model.onEvent(event)
        advance()
    }

    @Test
    fun `the name it was opened with stands until the plan is read`() {
        assertEquals("Training weeks", state.name)
        watch(model.state)
        assertEquals("Race week", state.name)
    }

    @Test
    fun `a refused change is sent again as it was, once the person says so`() {
        watch(model.state)
        val change = MealPlanEdit.PortionOptional("oil", optional = false)
        plans.answers += Outcome.Ok(PlanWrite.Over(overage))
        send(MealPlanEvent.Change(change))
        assertEquals(overage, state.edit.over)
        assertEquals(emptyList<DataScope>(), bus.emitted)
        send(MealPlanEvent.SaveAnyway)
        send(MealPlanEvent.SaveAnyway)
        assertEquals(listOf(change to false, change to true), plans.edits)
        assertNull(state.edit.over)
    }

    @Test
    fun `a refused change that is left out is gone`() {
        watch(model.state)
        plans.answers += Outcome.Ok(PlanWrite.Over(overage))
        send(MealPlanEvent.Change(MealPlanEdit.AddDay(null)))
        send(MealPlanEvent.LeaveOut)
        send(MealPlanEvent.SaveAnyway)
        assertEquals(1, plans.edits.size)
        assertEquals(PlanEditState(), state.edit)
    }

    @Test
    fun `one change is made at a time, and one that fails keeps the plan`() {
        watch(model.state)
        plans.gate = CompletableDeferred()
        plans.answers += Outcome.Err(offline)
        send(MealPlanEvent.Change(MealPlanEdit.RemovePortion("oil")))
        assertTrue(state.edit.saving)
        send(MealPlanEvent.Change(MealPlanEdit.RemovePortion("rice")))
        plans.gate?.complete(Unit)
        advance()
        assertEquals(1, plans.edits.size)
        assertEquals(offline, state.edit.error)
        assertTrue(state.page.content is Loadable.Content)
        send(MealPlanEvent.Change(MealPlanEdit.RemovePortion("rice")))
        assertNull(state.edit.error)
    }

    @Test
    fun `a change made elsewhere reads the plan again`() {
        watch(model.state)
        bus.changed(DataScope.Nutrition)
        advance()
        assertEquals(2, plans.plan.refreshes)
    }

    @Test
    fun `it asks before meals go with a day, or options with a meal`() {
        watch(model.state)
        send(MealPlanEvent.RemoveDay(previewPlan.days[1]))
        send(MealPlanEvent.RemoveMeal(snack))
        assertEquals(listOf("wed", "snack"), plans.removed())
        send(MealPlanEvent.RemoveDay(monday))
        assertEquals(PlanQuestion.RemoveDay(monday), state.asking)
        send(MealPlanEvent.Dismiss)
        send(MealPlanEvent.RemoveMeal(lunch))
        assertEquals(PlanQuestion.RemoveMeal(lunch), state.asking)
        assertEquals(2, plans.edits.size)
        send(MealPlanEvent.Agree)
        assertEquals(listOf("wed", "snack", "lunch"), plans.removed())
        assertNull(state.asking)
    }

    @Test
    fun `a meal needs a name, an option does not`() {
        watch(model.state)
        send(MealPlanEvent.Ask(PlanQuestion.NewMeal("mon")))
        send(MealPlanEvent.Agree)
        send(MealPlanEvent.Type(" Breakfast "))
        send(MealPlanEvent.Agree)
        send(MealPlanEvent.Ask(PlanQuestion.NewOption("lunch")))
        send(MealPlanEvent.Agree)
        val expected = listOf(MealPlanEdit.AddMeal("mon", "Breakfast"), MealPlanEdit.AddOption("lunch", null))
        assertEquals(expected, plans.edits.map { it.first })
    }

    @Test
    fun `easy is asked about, advanced is not`() {
        watch(model.state)
        send(MealPlanEvent.SwitchMode)
        assertEquals(PlanQuestion.SwitchToEasy("custom"), state.asking)
        send(MealPlanEvent.SwitchToEasy("low_carb"))
        assertEquals(previewPlan.copy(name = "Race week").toEasy("low_carb"), plans.edits.single().first)
        assertNull(state.asking)
        plans.plan.held.value = Cached(previewPlan.copy(mode = PlanMode.Easy), Instant.EPOCH)
        advance()
        send(MealPlanEvent.SwitchMode)
        assertNull(state.asking)
        assertEquals(PlanMode.Advanced, (plans.edits.last().first as MealPlanEdit.Settings).mode)
    }

    @Test
    fun `it opens its sheets, and Back leaves it`() {
        val sent =
            listOf(
                MealPlanEvent.Settings,
                MealPlanEvent.ChangeTarget("mon"),
                MealPlanEvent.AddIngredient("lunch"),
                MealPlanEvent.SayIngredients("lunch"),
                MealPlanEvent.SetGoal,
                MealPlanEvent.Back,
            )
        sent.forEach(model::onEvent)
        val opened =
            listOf(
                Sheet.MealPlanSettings("weeks"),
                Sheet.MealDayTarget("weeks", "mon"),
                Sheet.MealPortion("weeks", "lunch"),
                Sheet.SpeakMeal("weeks", "lunch"),
                Route.BodyAndGoal,
            )
        assertEquals(opened, navigator.pushed)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertFalse(state.edit.saving)
    }

    private fun FakeMealPlan.removed() = edits.map { (edit, _) ->
        when (edit) {
            is MealPlanEdit.RemoveDay -> edit.dayId
            is MealPlanEdit.RemoveMeal -> edit.mealId
            else -> "$edit"
        }
    }
}
