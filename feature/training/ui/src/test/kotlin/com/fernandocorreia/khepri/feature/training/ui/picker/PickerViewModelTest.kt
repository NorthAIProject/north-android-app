package com.fernandocorreia.khepri.feature.training.ui.picker

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.SearchExercises
import com.fernandocorreia.khepri.feature.training.domain.usecase.SuggestExercises
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseFinder
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class PickerViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val finder = FakeExerciseFinder()
    private val plans = FakeTrainingRepository()
    private val navigator = FakeNavigator()
    private val watching = CoroutineScope(SupervisorJob())
    private lateinit var model: PickerViewModel

    private val state
        get() = model.state.value

    private fun advance(ms: Long) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    private fun open(route: Sheet.ExercisePicker) {
        model =
            PickerViewModel(
                route,
                SuggestExercises(finder),
                SearchExercises(finder),
                EditPlan(plans, immediateAccountWrites(), FakeDataChangeBus()),
                navigator,
                FakeExerciseCatalog(),
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        advance(0)
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `a swap asks what could take the place, and puts the pick there`() {
        val route = Sheet.ExercisePicker("plan-1", 2, 4)
        open(route)
        assertEquals(listOf("replacements plan-1 2 4"), finder.asked)
        assertEquals("push-up", state.listed?.single()?.slug)
        model.onEvent(PickerEvent.Pick("push-up"))
        advance(0)
        assertEquals(listOf("plan-1" to PlanEdit.Swap(2, 4, "push-up")), plans.edits)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `one more exercise asks what fits the day`() {
        open(Sheet.ExercisePicker("plan-1", 2))
        assertEquals(listOf("suggestions plan-1 2"), finder.asked)
        model.onEvent(PickerEvent.Pick("push-up"))
        advance(0)
        assertEquals(listOf("plan-1" to PlanEdit.Add(2, "push-up")), plans.edits)
    }

    @Test
    fun `typing searches once it pauses, and a new word drops the search before it`() {
        open(Sheet.ExercisePicker("plan-1", 0))
        finder.asked.clear()
        model.onEvent(PickerEvent.Search("r"))
        advance(PickerViewModel.SEARCH_DELAY_MS - 1)
        model.onEvent(PickerEvent.Search("ro"))
        finder.gate = CompletableDeferred()
        advance(PickerViewModel.SEARCH_DELAY_MS)
        assertEquals(listOf("search ro"), finder.asked)
        assertNull(state.listed)
        val slow = checkNotNull(finder.gate)
        finder.gate = null
        finder.found = Outcome.Ok(emptyList())
        model.onEvent(PickerEvent.Search("rox"))
        advance(PickerViewModel.SEARCH_DELAY_MS)
        assertEquals(emptyList<Any>(), state.listed)
        finder.found = FakeExerciseFinder().found
        slow.complete(Unit)
        advance(0)
        assertEquals(emptyList<Any>(), state.listed)
        model.onEvent(PickerEvent.Search(""))
        advance(0)
        assertEquals("push-up", state.listed?.single()?.slug)
    }

    @Test
    fun `a failed list says why and can be read again`() {
        val offline = Outcome.Err(AppError.Network(interrupted = false))
        val fits = finder.fits
        finder.fits = offline
        open(Sheet.ExercisePicker("plan-1", 0))
        assertEquals(offline.error, state.error)
        finder.fits = fits
        model.onEvent(PickerEvent.Retry)
        advance(0)
        assertNull(state.error)
        assertEquals("push-up", state.listed?.single()?.slug)
    }
}
