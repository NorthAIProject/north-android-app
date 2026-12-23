package com.fernandocorreia.khepri.feature.nutrition.ui.today

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.AppTab.Training
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.DeleteEatenFood
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveFoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshFoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeFoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FoodLogViewModelTest : ModelTest() {
    private val food = FakeFoodLog().also { it.log.answer = Outcome.Ok(previewLog) }
    private val model by lazy {
        FoodLogViewModel(
            ObserveFoodLog(food),
            RefreshFoodLog(food),
            DeleteEatenFood(food, writes),
            navigator,
            clock,
            bus,
        )
    }

    private val state
        get() = model.state.value

    @Test
    fun `the day is read, and a failed refresh keeps it`() {
        watch(model.state)
        assertEquals(previewLog, (state.page.content as Loadable.Content).value)
        food.log.answer = Outcome.Err(offline)
        model.onEvent(FoodLogEvent.Refresh)
        advance()
        assertEquals(previewLog, (state.page.content as Loadable.Content).value)
        assertEquals(true, state.page.stale?.offline)
    }

    @Test
    fun `a change elsewhere reads the day again`() {
        watch(model.state)
        bus.changed(DataScope.Training)
        advance()
        assertEquals(1, food.log.refreshes)
        bus.changed(DataScope.Nutrition)
        advance()
        assertEquals(2, food.log.refreshes)
    }

    @Test
    fun `a screen left open over midnight reads the new day`() {
        watch(model.state)
        advance(60_000)
        assertEquals(1, food.log.refreshes)
        clock.now = clock.now.plus(Duration.ofDays(1))
        advance(60_000)
        assertEquals(2, food.log.refreshes)
    }

    @Test
    fun `a food is deleted once, and a delete that fails says so`() {
        watch(model.state)
        food.gate = CompletableDeferred()
        food.write = Outcome.Err(offline)
        repeat(2) { model.onEvent(FoodLogEvent.Delete("oats")) }
        advance()
        assertEquals(setOf("oats"), state.deleting)
        food.gate?.complete(Unit)
        advance()
        assertEquals(listOf("delete oats"), food.writes)
        assertEquals(offline, state.error)
        assertEquals(emptySet<String>(), state.deleting)
        food.write = Outcome.Ok(Unit)
        model.onEvent(FoodLogEvent.Delete("oats"))
        advance()
        assertNull(state.error)
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), bus.emitted)
    }

    @Test
    fun `it opens the sheets and Body and Goal`() {
        listOf(FoodLogEvent.LogFood, FoodLogEvent.ImportPlan, FoodLogEvent.SetGoal).forEach(model::onEvent)
        val opened = listOf(Sheet.LogFood, Sheet.PlanImport(PlanKind.Meal), Route.BodyAndGoal)
        assertEquals(opened, navigator.pushed)
    }
}
