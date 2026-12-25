package com.fernandocorreia.khepri.feature.progress.ui.timeline

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadTimeline
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeInsightsRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.KINDS
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.timeline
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

class TimelineViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeInsightsRepository()
    private val navigator = FakeNavigator()
    private val watching = CoroutineScope(SupervisorJob())
    private val route = Route.InsightsTimeline("month")
    private val saved = SavedStateHandle()
    private val model by lazy { model(saved) }

    private fun model(saved: SavedStateHandle) =
        TimelineViewModel(route, LoadTimeline(repository), navigator, FakeDataChangeBus(), CLOCK, saved)

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch(watched: TimelineViewModel = model) {
        watching.launch(main.dispatcher) { watched.state.collect {} }
        settle()
    }

    private fun send(event: TimelineEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the page opens on everything in its window, in the clock's zone`() {
        watch()
        assertEquals(timeline(), state.timeline.value)
        assertEquals(KINDS, state.filters)
        assertNull(state.kind)
        assertEquals(CLOCK.zone, state.zone)
        assertEquals(listOf<Pair<String, String?>>("month" to null), repository.timelinesAsked)
    }

    @Test
    fun `another kind keeps what is shown until it answers`() {
        watch()
        val gate = CompletableDeferred<Unit>().also { repository.timelineGates["meal"] = it }
        val meals = timeline().copy(entries = timeline().entries.filter { it.label == "Meal" })
        repository.timelineResult = { Outcome.Ok(if (it == "meal") meals else timeline()) }
        send(TimelineEvent.PickKind("meal"))
        assertEquals("meal", state.kind)
        assertEquals(timeline(), state.timeline.value)
        gate.complete(Unit)
        settle()
        assertEquals(meals, state.timeline.value)
    }

    @Test
    fun `a kind that failed can be left for another`() {
        watch()
        val offline = AppError.Network(interrupted = false)
        repository.timelineResult = { Outcome.Err(offline) }
        send(TimelineEvent.PickKind("meal"))
        assertEquals(failed(offline), state.timeline)
        assertEquals(KINDS, state.filters)
        repository.timelineResult = { Outcome.Ok(timeline()) }
        send(TimelineEvent.PickKind(null))
        assertEquals(timeline(), state.timeline.value)
    }

    @Test
    fun `the same kind again asks for nothing`() {
        watch()
        send(TimelineEvent.PickKind(null))
        assertEquals(1, repository.timelinesAsked.size)
    }

    @Test
    fun `the kind survives process death`() {
        watch()
        send(TimelineEvent.PickKind("meal"))
        watch(model(saved))
        assertEquals("month" to "meal", repository.timelinesAsked.last())
    }

    @Test
    fun `Back closes the page`() {
        send(TimelineEvent.Back)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a kind the window holds no more falls back to everything`() {
        saved["timeline-kind"] = "journal"
        watch()
        assertNull(state.kind)
        assertNull(saved["timeline-kind"])
        assertEquals(timeline(), state.timeline.value)
        assertEquals(listOf("month" to "journal", "month" to null), repository.timelinesAsked)
    }

    @Test
    fun `picking a kind closes the menu`() {
        watch()
        send(TimelineEvent.Choose(open = true))
        assertTrue(state.isChoosing)
        send(TimelineEvent.PickKind("meal"))
        assertFalse(state.isChoosing)
    }
}
