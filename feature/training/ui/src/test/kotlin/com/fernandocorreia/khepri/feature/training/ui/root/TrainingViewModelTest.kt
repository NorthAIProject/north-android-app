package com.fernandocorreia.khepri.feature.training.ui.root

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.usecase.FollowPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshTraining
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import com.fernandocorreia.khepri.feature.training.ui.thisWeek
import com.fernandocorreia.khepri.feature.training.ui.training
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class TrainingViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTrainingRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = Outcome.Err(AppError.Network(interrupted = false))
    private val next = Route.PlanSession("plan-1", 1, "Thursday")

    /** Built inside each test, after the extension has set Main. */
    private val model by lazy {
        TrainingViewModel(
            ObserveTraining(repository),
            RefreshTraining(repository),
            FollowPlan(repository, immediateAccountWrites(), bus),
            navigator,
            Clock.fixed(NOW, ZoneOffset.UTC),
            bus,
        )
    }

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun advance(ms: Long) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        settle()
    }

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun stored(value: Training = training) {
        repository.training.value = Cached(value, NOW.minusSeconds(3_600))
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `stored training shows before the network answers`() {
        stored()
        repository.gate = CompletableDeferred()
        watch()
        assertEquals(Loadable.Content(training), state.training)
        assertNull(state.stale)
    }

    @Test
    fun `a failed refresh fails an empty tab, and only marks a filled one`() {
        repository.refreshResult = offline
        watch()
        assertEquals(Loadable.Failed(offline.error), state.training)
        stored()
        settle()
        assertEquals(Loadable.Content(training), state.training)
        assertEquals(true, state.stale?.offline)
        repository.refreshResult = Outcome.Ok(Unit)
        model.onEvent(TrainingEvent.Refresh)
        settle()
        assertNull(state.stale)
    }

    @Test
    fun `only a pull shows the spinner`() {
        stored()
        repository.gate = CompletableDeferred()
        watch()
        model.onEvent(TrainingEvent.Reload)
        settle()
        assertEquals(false, (state.training as Loadable.Content).refreshing)
        model.onEvent(TrainingEvent.Refresh)
        settle()
        assertEquals(true, (state.training as Loadable.Content).refreshing)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(false, (state.training as Loadable.Content).refreshing)
        assertEquals(1, repository.refreshes)
    }

    @Test
    fun `a change made during a refresh is read after it`() {
        stored()
        repository.gate = CompletableDeferred()
        watch()
        bus.changed(DataScope.Training)
        settle()
        assertEquals(1, repository.refreshes)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(2, repository.refreshes)
    }

    @Test
    fun `following another plan reads the week again`() {
        stored()
        watch()
        model.onEvent(TrainingEvent.Follow("plan-2"))
        settle()
        assertEquals(listOf("plan-2"), repository.followed)
        assertEquals(2, repository.refreshes)
        assertEquals(false, (state.training as Loadable.Content).refreshing)
    }

    @Test
    fun `the next session is the week's, and its workout opens over it when asked to start`() {
        stored()
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = false))
        settle()
        assertEquals(listOf<Route>(next), navigator.pushed)
        model.onEvent(TrainingEvent.OpenNext(start = true))
        settle()
        assertEquals(listOf<Route>(next, next), navigator.pushed)
        assertEquals(listOf<AppDestination>(AppDestination.PlanWorkout("plan-1", 1, "Thursday")), navigator.opened)
    }

    @Test
    fun `a next session with nothing in it opens but does not start`() {
        stored(training.copy(week = thisWeek.copy(next = thisWeek.next?.copy(exerciseCount = 0))))
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = true))
        settle()
        assertEquals(listOf<Route>(next), navigator.pushed)
    }

    @Test
    fun `without a week the plan's own next day opens`() {
        stored(training.copy(week = null))
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = false))
        settle()
        assertEquals(listOf<Route>(Route.PlanSession("plan-1", 1, "Wednesday")), navigator.pushed)
    }

    @Test
    fun `the next session waits for the newest plan, then settles for the stored one`() {
        stored()
        repository.gate = CompletableDeferred()
        repository.refreshed = Cached(training.copy(week = thisWeek.copy(next = thisWeek.sessions[2])), NOW)
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = false))
        advance(TrainingViewModel.PATIENCE_MS - 1)
        assertTrue(navigator.pushed.isEmpty())
        advance(1)
        assertEquals(listOf<Route>(next), navigator.pushed)
        repository.gate?.complete(Unit)
        settle()
        model.onEvent(TrainingEvent.OpenNext(start = false))
        settle()
        assertEquals(Route.PlanSession("plan-2", 0, "Saturday"), navigator.pushed.last())
    }

    @Test
    fun `with nothing stored the next session waits for the plan however long it takes`() {
        repository.gate = CompletableDeferred()
        repository.refreshed = Cached(training, NOW)
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = false))
        advance(20_000)
        assertTrue(navigator.pushed.isEmpty())
        repository.gate?.complete(Unit)
        settle()
        assertEquals(listOf<Route>(next), navigator.pushed)
    }

    @Test
    fun `leaving the tab gives up on the next session, and no plan opens nothing`() {
        repository.gate = CompletableDeferred()
        repository.refreshed = Cached(training, NOW)
        watch()
        model.onEvent(TrainingEvent.OpenNext(start = true))
        settle()
        model.onEvent(TrainingEvent.Left)
        repository.gate?.complete(Unit)
        settle()
        assertTrue(navigator.pushed.isEmpty())
        repository.refreshed = Cached(Training(plan = null), NOW)
        model.onEvent(TrainingEvent.OpenNext(start = true))
        settle()
        assertTrue(navigator.pushed.isEmpty())
    }

    @Test
    fun `each row and menu item opens its screen`() {
        val session = thisWeek.sessions[2]
        listOf(
                TrainingEvent.OpenDay(2) to Route.TrainingDay(2),
                TrainingEvent.OpenSession(session) to Route.PlanSession("plan-2", 0, "Saturday"),
                TrainingEvent.EditWeek to Sheet.WeekEditor,
                TrainingEvent.NewPlan to Sheet.NewPlan,
                TrainingEvent.ImportPlan to Sheet.PlanImport(PlanKind.Workout),
                TrainingEvent.OpenLibrary to Route.ExerciseLibrary(),
                TrainingEvent.OpenMuscles to Route.Muscles,
                TrainingEvent.OpenHistory to Route.ActivityHistory,
            )
            .forEach { (event, route) ->
                model.onEvent(event)
                assertEquals(route, navigator.pushed.last())
            }
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-23T18:00:00Z")
    }
}
