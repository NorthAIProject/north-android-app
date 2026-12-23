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
import java.time.Duration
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
    private val clock = MovableClock(NOW, ZONE)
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
                bus,
                capture,
                navigator,
                clock,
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

    private fun has(date: LocalDate = TODAY, screenMinutes: Int? = null) {
        repository.day(date).value =
            Cached(day(date).copy(vitals = day(date).vitals.copy(screenMinutes = screenMinutes)), NOW)
    }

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
        send(QuickAddEvent.WaterText("400"))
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
        send(QuickAddEvent.WaterText("5001"))
        send(QuickAddEvent.AddTyped(AddSection.Water), QuickAddEvent.Add(DayEntry.Water(330)))
        assertEquals(listOf<DayEntry>(DayEntry.Water(330)), logged)
        assertEquals("5001", state.form.water)
    }

    @Test
    fun `another drink takes its amount and a name only if there is one`() {
        send(QuickAddEvent.CaffeineText("180"), QuickAddEvent.DrinkName("  Cold brew "))
        send(QuickAddEvent.AddTyped(AddSection.Caffeine))
        assertEquals("" to "", state.form.caffeine to state.form.drink)
        send(QuickAddEvent.CaffeineText("90"), QuickAddEvent.DrinkName(" "))
        send(QuickAddEvent.AddTyped(AddSection.Caffeine))
        assertEquals(listOf(DayEntry.CaffeineAmount(180, "Cold brew"), DayEntry.CaffeineAmount(90, null)), logged)
    }

    @Test
    fun `screen time starts from what the day has, and keeps what was saved until the day has it`() {
        val save = QuickAddEvent.AddTyped(AddSection.ScreenTime)
        send(save)
        assertTrue(logged.isEmpty(), "0 would replace what a day not read yet may have")
        has(screenMinutes = 137)
        settle()
        assertEquals(137, state.screenTime)
        send(save, QuickAddEvent.ScreenTimeSet(150), save)
        assertEquals(listOf(137, 150).map(DayEntry::ScreenTime), logged)
        assertEquals(150, state.screenTime)
    }

    @Test
    fun `the sheet reads today for itself, when it opens and after each write`() {
        state
        assertEquals(listOf(TODAY), repository.dayRefreshes)
        send(QuickAddEvent.Add(DayEntry.Water(250)))
        assertEquals(listOf(TODAY, TODAY), repository.dayRefreshes)
    }

    @Test
    fun `past midnight it is the new day's sheet`() {
        has(screenMinutes = 137)
        send(QuickAddEvent.WaterText("400"), QuickAddEvent.ScreenTimeSet(150))
        val tomorrow = TODAY.plusDays(1)
        clock.now = NOW.plus(Duration.ofDays(1))
        send(QuickAddEvent.AddTyped(AddSection.ScreenTime))
        assertTrue(logged.isEmpty())
        assertEquals(Triple(tomorrow, 0, "400"), Triple(state.today, state.screenTime, state.form.water))
        assertFalse(state.canSaveScreenTime)
        assertEquals(tomorrow, repository.dayRefreshes.last())
        send(QuickAddEvent.TrackerName("Dentist"), QuickAddEvent.AddTyped(AddSection.Trackers))
        assertEquals(listOf<DayEntry>(DayEntry.NewTracker("Dentist", tomorrow)), logged)
    }

    @Test
    fun `a sheet left open turns to the new day by itself`() {
        state
        clock.now = NOW.plus(Duration.ofDays(1))
        main.dispatcher.scheduler.advanceTimeBy(MINUTE_MS + 1)
        settle()
        assertEquals(TODAY.plusDays(1), state.today)
    }

    @Test
    fun `what is typed while a write runs stays`() {
        gate = CompletableDeferred()
        send(QuickAddEvent.WaterText("400"), QuickAddEvent.AddTyped(AddSection.Water))
        send(QuickAddEvent.WaterText("4001"), QuickAddEvent.Show(AddPicker.LastDone))
        gate?.complete(Unit)
        settle()
        assertEquals("4001", state.form.water)
        assertEquals(AddPicker.LastDone, state.picker)
        send(QuickAddEvent.LastDonePicked(TODAY))
        assertNull(state.picker)
    }

    @Test
    fun `a new tracker needs a name, and was last done today unless told`() {
        send(QuickAddEvent.TrackerName("  "))
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        assertTrue(logged.isEmpty())
        send(QuickAddEvent.TrackerName(" Dentist "))
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        val may = LocalDate.of(2026, 5, 2)
        send(QuickAddEvent.TrackerName("Haircut"), QuickAddEvent.LastDonePicked(may))
        send(QuickAddEvent.AddTyped(AddSection.Trackers))
        assertEquals(listOf(DayEntry.NewTracker("Dentist", TODAY), DayEntry.NewTracker("Haircut", may)), logged)
        assertNull(state.form.lastDone)
    }

    @Test
    fun `a tracker done is named, and one gone elsewhere has the list read again`() {
        hasTrackers("Dentist", "Haircut")
        send(QuickAddEvent.Add(DayEntry.TrackerDone("Dentist")))
        assertEquals(AddNote.Logged(DayEntry.TrackerDone("Dentist"), "Dentist"), state.notes[AddSection.Trackers])
        val before = repository.dayRefreshes.size
        answer = Outcome.Err(AppError.NotFound("Gone."))
        send(QuickAddEvent.Add(DayEntry.TrackerDone("Haircut")))
        assertEquals(before + 1, repository.dayRefreshes.size)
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
        send(
            QuickAddEvent.WaterText("400"),
            QuickAddEvent.CaffeineText("90"),
            QuickAddEvent.DrinkName("Mate"),
            QuickAddEvent.SupplementPicked("creatine"),
            QuickAddEvent.SupplementCount(3),
            QuickAddEvent.ScreenTimeSet(150),
            QuickAddEvent.TrackerName("Dentist"),
            QuickAddEvent.LastDonePicked(LocalDate.of(2026, 5, 2)),
            QuickAddEvent.Capture(CaptureEvent.Text("slept 7 hours")),
        )
        val restored = open().state.value
        assertEquals(form, restored.form)
        assertEquals("slept 7 hours", restored.capture.text)
        assertTrue(restored.notes.isEmpty())
        clock.now = NOW.plus(Duration.ofDays(1))
        assertEquals(form.copy(screenTime = null), open().state.value.form)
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

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}
