package com.fernandocorreia.khepri.feature.training.ui.week

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummaryDay
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.ResetWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.SaveWeek
import com.fernandocorreia.khepri.feature.training.domain.usecase.SuggestWeek
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import com.fernandocorreia.khepri.feature.training.ui.FakeWeekRepository
import com.fernandocorreia.khepri.feature.training.ui.thisWeek
import com.fernandocorreia.khepri.feature.training.ui.training
import com.fernandocorreia.khepri.feature.training.ui.weekSession
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `viewModelScope` launches only run when the scheduler runs. */
class WeekEditorViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val plans = FakeTrainingRepository()
    private val weeks = FakeWeekRepository()
    private val navigator = FakeNavigator()
    private val offline = Outcome.Err(AppError.Network(interrupted = false))
    private val run = SessionChoice("plan-2", 0)

    private fun advance(ms: Long = 0) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    private fun open(shown: Training? = training): WeekEditorViewModel {
        plans.training.value = shown?.let { Cached(it, Instant.EPOCH) }
        val bus = FakeDataChangeBus()
        val writes = immediateAccountWrites()
        return WeekEditorViewModel(
                ObserveTraining(plans),
                LoadWeek(plans, weeks),
                SuggestWeek(weeks),
                SaveWeek(weeks, writes, bus),
                ResetWeek(weeks, writes, bus),
                navigator,
            )
            .also { advance() }
    }

    private fun WeekEditorViewModel.send(event: WeekEditorEvent) {
        onEvent(event)
        advance()
    }

    private fun week(vararg weekdays: String) =
        Week(custom = true, sessions = weekdays.mapIndexed { i, day -> weekSession(day, 21 + i, i, "Session $i") })

    private fun suggestion(vararg weekdays: String) = Outcome.Ok(WeekSuggestion(week(*weekdays), emptyList()))

    @Test
    fun `it opens on the week shown, a session of another plan pinned to its day`() {
        val state = open().state.value
        assertEquals(setOf("Monday", "Thursday", "Saturday"), state.weekdays)
        assertEquals(3, state.count)
        assertEquals("plan-1", state.sourceId)
        assertEquals(mapOf("Saturday" to run), state.pinned)
        assertEquals(setOf("Monday"), state.trained)
        assertEquals(listOf("plan-1", "plan-2"), state.plans.map { it.id })
        assertTrue(state.canSave)
        assertTrue(weeks.suggested.isEmpty())
    }

    @Test
    fun `a day tapped asks for the days in week order, with the pins that are left`() {
        val model = open()
        model.send(WeekEditorEvent.Toggle("Tuesday"))
        val request =
            WeekRequest(
                "plan-1",
                listOf("Monday", "Tuesday", "Thursday", "Saturday"),
                pinned = mapOf("Saturday" to run),
            )
        assertEquals(request to false, weeks.suggested.single())
        model.send(WeekEditorEvent.Toggle("Saturday"))
        assertEquals(WeekRequest("plan-1", listOf("Monday", "Thursday")), weeks.suggested.last().first)
        model.send(WeekEditorEvent.Toggle("Monday"))
        assertEquals(2, weeks.suggested.size)
    }

    @Test
    fun `a number of days lets the server choose them, once the button is let go`() {
        weeks.suggest = { suggestion("Monday", "Wednesday", "Friday", "Saturday", "Sunday") }
        val model = open()
        model.send(WeekEditorEvent.Count(4))
        model.send(WeekEditorEvent.Count(5))
        assertEquals(5, model.state.value.count)
        assertFalse(model.state.value.canSave)
        advance(WeekEditorViewModel.HELD_BUTTON_MS)
        assertEquals(WeekRequest("plan-1", emptyList(), days = 5), weeks.suggested.single().first)
        assertEquals(5, model.state.value.weekdays.size)
        assertTrue(model.state.value.pinned.isEmpty())
        assertTrue(model.state.value.canSave)
    }

    @Test
    fun `an older answer never replaces a newer one`() {
        val slow = CompletableDeferred<Unit>()
        weeks.gates += slow
        weeks.suggest = { request -> suggestion(*request.weekdays.toTypedArray()) }
        val model = open()
        model.send(WeekEditorEvent.Toggle("Tuesday"))
        model.send(WeekEditorEvent.Toggle("Sunday"))
        val newest = setOf("Monday", "Tuesday", "Thursday", "Saturday", "Sunday")
        assertEquals(newest, model.state.value.weekdays)
        slow.complete(Unit)
        advance()
        assertEquals(newest, model.state.value.weekdays)
    }

    @Test
    fun `another plan fills the days, and one built for that many is offered`() {
        val running =
            PlanSummary(
                "plan-2",
                "Running base",
                listOf(PlanSummaryDay("Monday", "Run"), PlanSummaryDay("Friday", "Run")),
            )
        val own = PlanSummary("plan-1", "Strength", emptyList())
        weeks.suggest = { Outcome.Ok(WeekSuggestion(thisWeek, listOf(own, running))) }
        val model = open()
        model.send(WeekEditorEvent.Pin("Thursday", run))
        assertEquals(mapOf("Saturday" to run, "Thursday" to run), weeks.suggested.last().first.pinned)
        assertEquals(listOf(running), model.state.value.matching)
        model.send(WeekEditorEvent.UseMatching(running))
        assertEquals(WeekRequest("plan-2", emptyList(), days = 2), weeks.suggested.last().first)
        assertEquals(listOf(own), model.state.value.matching)
        model.send(WeekEditorEvent.Source("plan-1"))
        assertEquals(WeekRequest("plan-1", listOf("Monday", "Thursday", "Saturday")), weeks.suggested.last().first)
        model.send(WeekEditorEvent.Pin("Thursday", run))
        model.send(WeekEditorEvent.Pin("Thursday", null))
        assertTrue(weeks.suggested.last().first.pinned.isEmpty())
    }

    @Test
    fun `next week is read, and saved and reset as next week`() {
        weeks.next = Outcome.Ok(week("Friday"))
        val model = open()
        model.send(WeekEditorEvent.Toggle("Sunday"))
        model.send(WeekEditorEvent.ShowWeek(next = true))
        assertEquals(setOf("Friday"), model.state.value.weekdays)
        model.send(WeekEditorEvent.Save)
        assertEquals(WeekRequest("plan-1", listOf("Friday")) to true, weeks.saved.single())
        assertEquals(listOf<Route>(Sheet.WeekEditor), navigator.closed)
        open().run {
            send(WeekEditorEvent.ShowWeek(next = true))
            send(WeekEditorEvent.UsualWeek)
        }
        assertEquals(listOf(true), weeks.resets)
        assertEquals(2, navigator.closed.size)
    }

    @Test
    fun `a failed suggestion goes back to what the week on screen was made from, and a failed save keeps the sheet`() {
        weeks.suggest = { offline }
        weeks.written = offline
        val model = open()
        val before = model.state.value
        assertEquals(setOf("Saturday"), before.pinned.keys)
        model.send(WeekEditorEvent.Count(6))
        advance(WeekEditorViewModel.HELD_BUTTON_MS)
        assertEquals(before.copy(error = offline.error), model.state.value)
        model.send(WeekEditorEvent.Toggle("Sunday"))
        model.send(WeekEditorEvent.Source("plan-2"))
        assertEquals(before.copy(error = offline.error), model.state.value)
        model.send(WeekEditorEvent.Save)
        assertEquals(offline.error, model.state.value.error)
        assertTrue(model.state.value.canSave)
        assertTrue(navigator.closed.isEmpty())
    }

    @Test
    fun `a week that was not read is asked for, and nothing can be saved until it is`() {
        plans.refreshResult = offline
        val model = open(training.copy(week = null))
        assertEquals(1, plans.refreshes)
        assertEquals(offline.error, model.state.value.error)
        assertNull(model.state.value.week)
        model.send(WeekEditorEvent.Save)
        model.send(WeekEditorEvent.Toggle("Sunday"))
        assertTrue(weeks.saved.isEmpty() && weeks.suggested.isEmpty())
        plans.refreshResult = Outcome.Ok(Unit)
        plans.refreshed = Cached(training, Instant.EPOCH)
        model.send(WeekEditorEvent.Retry)
        assertEquals(thisWeek, model.state.value.week)
        assertNull(model.state.value.error)
    }
}
