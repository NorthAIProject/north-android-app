package com.fernandocorreia.khepri.feature.training.ui.day

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReminders
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshTraining
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import com.fernandocorreia.khepri.feature.training.ui.strength
import com.fernandocorreia.khepri.feature.training.ui.training
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class DayViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTrainingRepository()
    private val navigator = FakeNavigator()
    private val catalog = FakeExerciseCatalog()
    private val reminders = FakeReminders()
    private var allowed = ReminderPermissions()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = Outcome.Err(AppError.Network(interrupted = false))
    private lateinit var model: DayViewModel

    private val state
        get() = model.state.value

    private val content
        get() = state.page as DayPage.Content

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun open(target: DayTarget) {
        model =
            DayViewModel(
                target,
                ObserveTraining(repository),
                RefreshTraining(repository),
                LoadPlan(repository),
                EditPlan(repository, immediateAccountWrites(), FakeDataChangeBus()),
                navigator,
                Clock.fixed(NOW, ZoneOffset.UTC),
                catalog,
                reminders,
                { allowed },
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun stored(value: Training = training) {
        repository.training.value = Cached(value, NOW)
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `a day of the followed plan is edited on the version it shows`() {
        stored()
        open(DayTarget(1))
        assertEquals("Wednesday", content.weekday)
        assertTrue(content.isFollowed)
        model.onEvent(DayEvent.StartAt(LocalTime.of(7, 0)))
        model.onEvent(DayEvent.Move(1, up = true))
        settle()
        stored(training.copy(plan = strength.copy(id = "plan-1b"), replacedBy = mapOf("plan-1" to "plan-1b")))
        settle()
        model.onEvent(DayEvent.Remove(0))
        settle()
        assertEquals(
            listOf(
                "plan-1" to PlanEdit.StartTime(1, LocalTime.of(7, 0)),
                "plan-1" to PlanEdit.Move(1, 1, up = true),
                "plan-1b" to PlanEdit.Remove(1, 0),
            ),
            repository.edits,
        )
    }

    @Test
    fun `it knows how early the phone reminds, and when it does not`() {
        stored()
        open(DayTarget(0))
        assertEquals(15, state.reminderLead)
        reminders.choice.value = ReminderChoice(enabled = true, leadMinutes = 0)
        settle()
        assertEquals(0, state.reminderLead)
        reminders.choice.value = ReminderChoice(enabled = false)
        settle()
        assertEquals(null, state.reminderLead)
    }

    @Test
    fun `with notifications off it promises no reminder`() {
        allowed = ReminderPermissions(notifications = false)
        stored()
        open(DayTarget(0))
        assertEquals(null, state.reminderLead)
    }

    @Test
    fun `the sheets name the plan, the day and the exercise`() {
        stored()
        open(DayTarget(0))
        listOf(DayEvent.Add, DayEvent.Swap(2), DayEvent.Prescribe(1), DayEvent.Open("push-up")).forEach(model::onEvent)
        assertEquals(
            listOf<Route>(
                Sheet.ExercisePicker("plan-1", 0),
                Sheet.ExercisePicker("plan-1", 0, 2),
                Sheet.Prescription("plan-1", 0, 1),
                Sheet.Exercise("push-up"),
            ),
            navigator.pushed,
        )
    }

    @Test
    fun `a session of another plan is read, shown to train and never edited`() {
        stored()
        open(DayTarget(Route.PlanSession("plan-2", 0, "Saturday")))
        assertEquals(DayPage.Loading, state.page)
        assertEquals(listOf("plan-2"), repository.loaded)
        val running = strength.copy(id = "plan-2", name = "Running base")
        stored(training.copy(otherDetails = mapOf("plan-2" to running)))
        settle()
        assertEquals("Saturday", content.weekday)
        assertEquals(false, content.isFollowed)
        model.onEvent(DayEvent.Remove(0))
        model.onEvent(DayEvent.StartAt(null))
        settle()
        assertTrue(repository.edits.isEmpty())
        model.onEvent(DayEvent.StartWorkout)
        assertEquals(listOf<AppDestination>(AppDestination.PlanWorkout("plan-2", 0, "Saturday")), navigator.opened)
    }

    @Test
    fun `a session opened from a version since replaced elsewhere shows the newest, to edit`() {
        stored()
        open(DayTarget(Route.PlanSession("plan-0", 1, "Thursday")))
        assertEquals("plan-1", content.planId)
        assertTrue(content.isFollowed)
        assertTrue(repository.loaded.isEmpty())
        stored(training.copy(week = null))
        settle()
        assertEquals("plan-1", content.planId)
        assertTrue(repository.loaded.isEmpty())
    }

    @Test
    fun `a replaced version of a borrowed plan is read as the week names it now`() {
        stored()
        open(DayTarget(Route.PlanSession("plan-0", 0, "Saturday")))
        assertEquals(listOf("plan-2"), repository.loaded)
    }

    @Test
    fun `another plan that cannot be read fails, and is asked for again`() {
        stored()
        repository.loadResult = offline
        open(DayTarget(Route.PlanSession("plan-2", 0, "Saturday")))
        assertEquals(DayPage.Failed(offline.error), state.page)
        model.onEvent(DayEvent.Retry)
        settle()
        assertEquals(listOf("plan-2", "plan-2"), repository.loaded)
    }

    @Test
    fun `with nothing stored a failed refresh fails the screen, and Try Again reads it`() {
        repository.refreshResult = offline
        open(DayTarget(0))
        assertEquals(DayPage.Failed(offline.error), state.page)
        repository.refreshResult = Outcome.Ok(Unit)
        repository.refreshed = Cached(training, NOW)
        model.onEvent(DayEvent.Retry)
        settle()
        assertEquals("Monday", content.weekday)
    }

    @Test
    fun `a day the plan no longer has says so, as does a day of no plan`() {
        stored()
        open(DayTarget(7))
        assertEquals(DayPage.Gone, state.page)
        stored(Training(plan = null))
        settle()
        assertEquals(DayPage.Gone, state.page)
    }

    @Test
    fun `only a day that has come and is open can be marked done`() {
        stored()
        // Monday 21 December is completed, Thursday 24 has not come: today is Wednesday 23.
        open(DayTarget(Route.PlanSession("plan-1", 0, "Monday")))
        assertEquals(InWeek.Completed, content.week)
        open(DayTarget(Route.PlanSession("plan-1", 1, "Thursday")))
        assertEquals(null, content.week)
        val open =
            checkNotNull(training.week).let { week ->
                week.copy(sessions = week.sessions.map { it.copy(completed = false) })
            }
        stored(training.copy(week = open))
        open(DayTarget(Route.PlanSession("plan-1", 0, "Monday")))
        assertEquals(InWeek.Open(LocalDate.of(2026, 12, 21)), content.week)
        model.onEvent(DayEvent.MarkDone)
        assertEquals(listOf<Route>(Sheet.MarkDone("2026-12-21")), navigator.pushed)
    }

    @Test
    fun `a reminder's start waits for the day, and leaving gives it up`() {
        open(DayTarget(1))
        model.onEvent(DayEvent.StartWhenReady)
        settle()
        assertTrue(navigator.pushed.isEmpty())
        stored()
        settle()
        assertEquals(listOf<AppDestination>(AppDestination.PlanWorkout("plan-1", 1, "Wednesday")), navigator.opened)
        repository.training.value = null
        open(DayTarget(1))
        model.onEvent(DayEvent.StartWhenReady)
        settle()
        model.onEvent(DayEvent.Left)
        stored()
        settle()
        assertEquals(1, navigator.opened.size)
    }

    @Test
    fun `a drawing is read once, and again after it failed`() {
        stored()
        catalog.answer = offline
        open(DayTarget(0))
        model.onEvent(DayEvent.WantArt("push-up"))
        settle()
        catalog.answer = FakeExerciseCatalog().answer
        repeat(2) { model.onEvent(DayEvent.WantArt("push-up")) }
        settle()
        assertEquals(listOf("push-up", "push-up"), catalog.asked)
        assertEquals(setOf("push-up"), state.art.keys)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-23T18:00:00Z")
    }
}
