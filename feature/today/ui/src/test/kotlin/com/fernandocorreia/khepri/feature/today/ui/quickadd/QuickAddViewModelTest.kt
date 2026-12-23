package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeCapture
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReading
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.capture.CaptureEvent
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.model.DayMilestone
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogToDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayRepository
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.ZONE
import com.fernandocorreia.khepri.feature.today.ui.day
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class QuickAddViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTodayRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val capture = FakeCapture()
    private val saved = SavedStateHandle()
    private val watching = CoroutineScope(SupervisorJob())
    private val account = CoroutineScope(SupervisorJob())

    private val logged = mutableListOf<DayEntry>()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private var gate: CompletableDeferred<Unit>? = null

    private fun open(): QuickAddViewModel {
        val writes = AccountWrites(CoroutineScope(account.coroutineContext + main.dispatcher))
        val log =
            LogToDay(
                { entry ->
                    logged += entry
                    gate?.await()
                    answer
                },
                bus,
                writes,
            )
        val model =
            QuickAddViewModel(
                log,
                ObserveDay(repository),
                RefreshDay(repository),
                capture,
                navigator,
                MovableClock(NOW, ZONE),
                saved,
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return model
    }

    private val model by lazy(::open)
    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun send(vararg events: QuickAddEvent) {
        events.forEach {
            model.onEvent(it)
            settle()
        }
    }

    private fun change(edit: QuickAddForm.() -> QuickAddForm) = send(QuickAddEvent.Change(state.form.edit()))

    private fun hasTrackers(vararg names: String) {
        val trackers = names.map { DayMilestone(it, it, monthsSince = 7, fraction = 1.0, due = true) }
        repository.day(TODAY).value = Cached(day().copy(milestones = trackers), NOW)
    }

    @AfterEach
    fun stop() {
        watching.cancel()
        account.cancel()
    }

    @Test
    fun `a double tap logs one drink, and another section stays usable`() {
        gate = CompletableDeferred()
        val water = QuickAddEvent.Add(DayEntry.Water(250))
        send(water, water)
        assertEquals(AddNote.Sending, state.notes[AddSection.Water])
        assertTrue(state.isAdding)
        send(QuickAddEvent.Add(DayEntry.Caffeine("tea")))
        assertEquals(listOf(DayEntry.Water(250), DayEntry.Caffeine("tea")), logged)
        gate?.complete(Unit)
        settle()
        assertEquals(AddNote.Logged(DayEntry.Water(250)), state.notes[AddSection.Water])
        assertFalse(state.isAdding)
        assertEquals(listOf(DataScope.Day, DataScope.Day), bus.emitted)
        assertTrue(navigator.closed.isEmpty())
        send(water)
        assertEquals(3, logged.size)
    }

    @Test
    fun `a refused amount stays typed, a saved one goes`() {
        change { copy(water = "400") }
        val offline = AppError.Network(interrupted = false)
        answer = Outcome.Err(offline)
        send(QuickAddEvent.AddTyped(AddSection.Water))
        assertEquals("400", state.form.water)
        assertEquals(AddNote.Refused(offline), state.notes[AddSection.Water])
        answer = Outcome.Ok(Unit)
        send(QuickAddEvent.AddTyped(AddSection.Water))
        assertEquals("", state.form.water)
        assertEquals(List(2) { DayEntry.Water(400) }, logged)
    }

    @Test
    fun `a preset leaves the amount beside it alone, and nothing is logged out of bounds`() {
        change { copy(water = "5001") }
        send(QuickAddEvent.AddTyped(AddSection.Water), QuickAddEvent.Add(DayEntry.Water(330)))
        assertEquals(listOf<DayEntry>(DayEntry.Water(330)), logged)
        assertEquals("5001", state.form.water)
    }

    @Test
    fun `another drink takes its amount and a name only if there is one`() {
        change { copy(caffeine = "180", drink = "  Cold brew ") }
        send(QuickAddEvent.AddTyped(AddSection.Caffeine))
        assertEquals("" to "", state.form.caffeine to state.form.drink)
        change { copy(caffeine = "90", drink = " ") }
        send(QuickAddEvent.AddTyped(AddSection.Caffeine))
        assertEquals(listOf(DayEntry.CaffeineAmount(180, "Cold brew"), DayEntry.CaffeineAmount(90, null)), logged)
    }

    @Test
    fun `screen time starts from what the day has`() {
        repository.day(TODAY).value = Cached(day().copy(vitals = day().vitals.copy(screenMinutes = 137)), NOW)
        assertEquals(137, state.screenTime)
        change { copy(screenTime = 150) }
        send(QuickAddEvent.AddTyped(AddSection.ScreenTime), QuickAddEvent.AddTyped(AddSection.Supplements))
        assertEquals(listOf(DayEntry.ScreenTime(150), DayEntry.Supplement("omega3", 1)), logged)
    }

    @Test
    fun `a new tracker needs a name, and was last done today unless told`() {
        change { copy(tracker = "  ") }
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        assertTrue(logged.isEmpty())
        change { copy(tracker = " Dentist ") }
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        val may = LocalDate.of(2026, 5, 2)
        change { copy(tracker = "Haircut", lastDone = may) }
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        assertEquals(listOf(DayEntry.NewTracker("Dentist", TODAY), DayEntry.NewTracker("Haircut", may)), logged)
        assertNull(state.form.lastDone)
    }

    @Test
    fun `a tracker done is named, and one gone elsewhere has the list read again`() {
        hasTrackers("Dentist", "Haircut")
        send(QuickAddEvent.Add(DayEntry.TrackerDone("Dentist")))
        assertEquals(AddNote.Logged(DayEntry.TrackerDone("Dentist"), "Dentist"), state.notes[AddSection.Trackers])
        assertTrue(repository.dayRefreshes.isEmpty())
        answer = Outcome.Err(AppError.NotFound("Gone."))
        send(QuickAddEvent.Add(DayEntry.TrackerDone("Haircut")))
        assertEquals(listOf(TODAY), repository.dayRefreshes)
    }

    @Test
    fun `a write outlives the sheet`() {
        gate = CompletableDeferred()
        val store = androidx.lifecycle.ViewModelStore().apply { put("quick-add", model) }
        send(QuickAddEvent.Add(DayEntry.Water(250)))
        store.clear()
        gate?.complete(Unit)
        settle()
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a link closes the sheet first`() {
        send(QuickAddEvent.Open(AppDestination.Section("care")))
        assertEquals(listOf("close", "open"), navigator.steps)
        assertEquals(listOf<Route>(Sheet.QuickAdd), navigator.closed)
        assertEquals(listOf<Any>(AppDestination.Section("care")), navigator.opened)
    }

    @Test
    fun `what is typed and chosen comes back after process death, and what was logged does not`() {
        val form = QuickAddForm("400", "90", "Mate", "creatine", 3, 150, "Dentist", LocalDate.of(2026, 5, 2))
        send(QuickAddEvent.Change(form), QuickAddEvent.Capture(CaptureEvent.Text("slept 7 hours")))
        val restored = open().state.value
        assertEquals(form, restored.form)
        assertEquals("slept 7 hours", restored.capture.text)
        assertTrue(restored.notes.isEmpty())
    }

    @Test
    fun `a sentence is read, logged, and the sheet stays`() {
        capture.reading = FakeReading(listOf(CaptureItem("water", "500 ml")))
        send(
            QuickAddEvent.Capture(CaptureEvent.Text("500 ml")),
            QuickAddEvent.Capture(CaptureEvent.Review),
            QuickAddEvent.Capture(CaptureEvent.Log),
        )
        assertEquals(1, state.capture.result?.written)
        assertEquals("", state.capture.text)
        assertEquals("", open().state.value.capture.text)
        assertTrue(navigator.closed.isEmpty())
    }
}
