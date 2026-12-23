package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.ui.FakeUnits
import com.fernandocorreia.khepri.feature.workout.ui.Gym
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SetEntryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val gym = Gym(scope, dispatcher)
    private val saved = SavedStateHandle()

    private val workout: Workout
        get() = requireNotNull(gym.holder.session.value).workout.value

    @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private suspend fun train() {
        gym.holder.start("plan-1", 0, "Monday")
        scope.runCurrent()
    }

    private fun open(logged: Int = 0, imperial: Boolean = false, handle: SavedStateHandle = saved) =
        SetEntryViewModel(Sheet.SetEntry(logged), gym.holder, FakeUnits(imperial), gym.navigator, handle).also {
            scope.runCurrent()
        }

    private fun SetEntryViewModel.does(vararg events: SetEntryEvent): SetEntryUiState {
        events.forEach(::onEvent)
        scope.runCurrent()
        return state.value
    }

    @Test
    fun `it opens on the server's suggestion with its reason, and most sets are one tap`() = scope.runTest {
        gym.lifts.next = mapOf("goblet-squat" to NextSet(22.5, 6, "You did 20 kg for 8 last time."))
        gym.lifts.last = mapOf("goblet-squat" to listOf(PastSet(1, 20.0, 8)))
        train()
        val model = open()
        with(model.state.value) {
            assertEquals("Goblet squat", exerciseName)
            assertEquals(22.5, weight)
            assertEquals(6, reps)
            assertEquals("You did 20 kg for 8 last time.", suggestion)
            assertEquals(1, lastTime.size)
        }
        model.does(SetEntryEvent.Log)
        assertEquals(listOf(22.5 to 6), workout.logged.map { it.weightKg to it.reps })
        assertEquals(listOf<Route>(Sheet.SetEntry(0)), gym.navigator.closed)
    }

    @Test
    fun `a second tap on Log Set logs nothing more`() = scope.runTest {
        train()
        val model = open()
        model.does(SetEntryEvent.Weight("20"), SetEntryEvent.Kind(SetKind.WarmUp), SetEntryEvent.Log)
        model.does(SetEntryEvent.Log)
        assertEquals(1, workout.logged.size)
        assertEquals(1, gym.lifts.sent.size)
    }

    @Test
    fun `with no weight there is nothing to log, until it is typed, stepped or bodyweight`() = scope.runTest {
        train()
        val model = open()
        assertNull(model.state.value.entry)
        assertEquals(SetEntry(62.5, 8), model.does(SetEntryEvent.Weight("62,5")).entry)
        assertNull(model.does(SetEntryEvent.Weight("6.2.5")).entry)
        assertNull(model.does(SetEntryEvent.Weight("")).entry)
        assertEquals(2.5, model.does(SetEntryEvent.StepWeight(up = true)).entry?.weightKg)
        assertNull(model.does(SetEntryEvent.StepWeight(up = false), SetEntryEvent.StepWeight(up = false)).entry)
        assertEquals(0.0, model.does(SetEntryEvent.Bodyweight(true)).entry?.weightKg)
    }

    @Test
    fun `more than the server takes is refused here, not lost there`() = scope.runTest {
        train()
        val model = open()
        assertTrue(model.does(SetEntryEvent.Weight("6250")).isTooHeavy)
        assertNull(model.state.value.entry)
        assertEquals(600.0, model.does(SetEntryEvent.StepWeight(up = true)).entry?.weightKg)
        assertFalse(model.state.value.isTooHeavy)
    }

    @Test
    fun `pounds step by five and are sent as kilograms`() = scope.runTest {
        train()
        val model = open(imperial = true)
        model.does(SetEntryEvent.Weight("45"), SetEntryEvent.StepWeight(up = true))
        assertEquals(50.0, model.state.value.weight)
        assertEquals(22.7, model.state.value.entry?.weightKg)
    }

    @Test
    fun `the next set starts from the one just done, a bodyweight one too`() = scope.runTest {
        train()
        open().does(SetEntryEvent.Bodyweight(true), SetEntryEvent.Kind(SetKind.WarmUp), SetEntryEvent.Log)
        val next = open(logged = 1, handle = SavedStateHandle()).state.value
        assertTrue(next.isBodyweight)
        assertEquals(SetKind.WarmUp, next.kind)
        assertEquals(1, next.setNumber)
    }

    @Test
    fun `what was entered comes back after process death`() = scope.runTest {
        train()
        open().does(SetEntryEvent.Weight("62,"), SetEntryEvent.Reps(5), SetEntryEvent.Reserve(2))
        val back = open().state.value
        assertEquals("62,", back.typed)
        assertEquals(SetEntry(62.0, 5, rir = 2), back.entry)
    }

    @Test
    fun `restored over a workout that is gone, or a set that is in, it closes`() = scope.runTest {
        open()
        assertEquals(1, gym.navigator.closed.size)
        train()
        open().does(SetEntryEvent.Bodyweight(true), SetEntryEvent.Log)
        gym.navigator.closed.clear()
        assertFalse(open().state.value.isLoaded)
        assertEquals(listOf<Route>(Sheet.SetEntry(0)), gym.navigator.closed)
    }

    @Test
    fun `a weight is written to be typed on, in the language's own way`() {
        assertEquals("1102.5", typedWeight(1102.5, Locale.UK))
        assertEquals("62,5", typedWeight(62.5, Locale.forLanguageTag("pt-PT")))
        assertEquals("60", typedWeight(60.0, Locale.UK))
        assertEquals(0.5, parseWeight(",5"))
        assertNull(parseWeight("1.102,5"))
    }
}
