package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeHeld
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.BodyAndGoalRepository
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ObserveBodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.RefreshBodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.SaveMeasurements
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.WorkOutGoal
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BodyAndGoalViewModelTest : ModelTest() {
    private val loaded = (previewBodyAndGoal.page.content as Loadable.Content).value
    private val measured = checkNotNull(loaded.measurements)
    private val body = FakeBodyAndGoal().also { it.held.answer = Outcome.Ok(loaded) }
    private val saved = SavedStateHandle()
    private val units = FakeUnits(imperial = false)
    private val model by lazy { open() }
    private val state
        get() = model.state.value

    private fun open() =
        BodyAndGoalViewModel(
            ObserveBodyAndGoal(body),
            RefreshBodyAndGoal(body),
            SaveMeasurements(body, writes),
            WorkOutGoal(body, writes),
            units,
            navigator,
            saved,
            clock,
            bus,
        )

    private fun send(vararg events: BodyAndGoalEvent) {
        events.forEach(model::onEvent)
        advance()
    }

    @Test
    fun `measurements that were not touched are sent as they came`() {
        units.imperial.value = true
        watch(model.state)
        assertEquals(160.0, state.body.weight)
        assertEquals(67.0, state.body.height)
        assertFalse(state.canSaveBody)
        send(BodyAndGoalEvent.Sex(Measurements.MALE), BodyAndGoalEvent.SaveMeasurements)
        assertEquals(listOf(measured.copy(sex = Measurements.MALE)), body.saves)
        assertFalse(state.canSaveBody)
    }

    @Test
    fun `pounds and inches are sent as kilograms and centimetres`() {
        units.imperial.value = true
        watch(model.state)
        send(BodyAndGoalEvent.Weight(165.0), BodyAndGoalEvent.Height(68.0), BodyAndGoalEvent.SaveMeasurements)
        assertEquals(74.843, body.saves.single().weightKg, 0.001)
        assertEquals(172.72, body.saves.single().heightCm, 0.001)
    }

    @Test
    fun `without measurements it starts at the usual ones, which can be saved`() {
        body.held.answer = Outcome.Ok(BodyAndGoal(loaded.options))
        units.imperial.value = null
        watch(model.state)
        assertEquals(1, units.refreshes)
        assertEquals(BodyForm(70.0, 170.0, LocalDate.of(1996, 10, 14), isChanged = true), state.body)
        send(BodyAndGoalEvent.Weight(null))
        assertFalse(state.canSaveBody)
        send(BodyAndGoalEvent.Weight(64.5), BodyAndGoalEvent.SaveMeasurements)
        assertEquals(64.5, body.saves.single().weightKg)
    }

    @Test
    fun `the goal is worked out from the measurements on screen`() {
        watch(model.state)
        val cutting = GoalChoice("heavy", "cutting", "low_carb")
        send(BodyAndGoalEvent.Weight(75.0), BodyAndGoalEvent.Choose(cutting), BodyAndGoalEvent.WorkOut)
        assertEquals(75.0, body.saves.single().weightKg)
        assertEquals(listOf(cutting), body.choices)
        send(BodyAndGoalEvent.WorkOut)
        assertEquals(1, body.saves.size)
    }

    @Test
    fun `measurements that are not saved work out nothing, and stay as typed`() {
        watch(model.state)
        body.write = Outcome.Err(offline)
        send(BodyAndGoalEvent.Weight(75.0), BodyAndGoalEvent.WorkOut)
        assertEquals(emptyList<GoalChoice>(), body.choices)
        // Beside the button that was tapped.
        assertEquals(BodyAndGoalUiState.Failed(BodyWrite.Goal, offline), state.failed)
        assertEquals(75.0, state.body.weight)
        assertNull(state.saving)
    }

    @Test
    fun `what was typed comes back after process death, a blank too`() {
        send(BodyAndGoalEvent.Weight(null), BodyAndGoalEvent.Born(LocalDate.of(1980, 1, 2)))
        send(BodyAndGoalEvent.Choose(GoalChoice("light", "bulking", "high_carb")))
        val restored = open()
        watch(restored.state)
        assertNull(restored.state.value.body.weight)
        assertEquals(171.0, restored.state.value.body.height)
        assertEquals(LocalDate.of(1980, 1, 2), restored.state.value.body.born)
        assertEquals("bulking", restored.state.value.choice.goal)
        assertTrue(restored.state.value.body.isChanged)
    }

    private class FakeUnits(imperial: Boolean?) : AccountUnits {
        override val imperial = MutableStateFlow(imperial)
        var refreshes = 0

        override suspend fun refresh() {
            refreshes++
        }
    }

    private class FakeBodyAndGoal : BodyAndGoalRepository {
        val held = FakeHeld<BodyAndGoal>()
        val saves = mutableListOf<Measurements>()
        val choices = mutableListOf<GoalChoice>()
        var write: Outcome<Unit> = Outcome.Ok(Unit)

        override fun observe() = held.held

        override suspend fun refresh() = held.refresh()

        override suspend fun save(measurements: Measurements): Outcome<Unit> {
            saves += measurements
            return write
        }

        override suspend fun workOut(choice: GoalChoice): Outcome<Unit> {
            choices += choice
            return write
        }
    }
}
