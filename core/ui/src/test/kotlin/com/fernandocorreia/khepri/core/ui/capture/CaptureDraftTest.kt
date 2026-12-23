package com.fernandocorreia.khepri.core.ui.capture

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeCapture
import com.fernandocorreia.khepri.core.testing.FakeReading
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `CaptureDraftTests`, and what differs here. */
class CaptureDraftTest {
    private val water = CaptureItem("water", "500 ml")
    private val sleep = CaptureItem("sleep", "slept 7 hours", uncertain = true)
    private val food = CaptureItem("food", "a sandwich", problem = "No ingredient matched.")
    private val offline = AppError.Network(interrupted = false)

    private val gateway = FakeCapture()
    private val scope = TestScope()
    private val logged = mutableListOf<CaptureOutcome>()
    private val draft = CaptureDraft(gateway, scope) { logged += it }

    private val state
        get() = draft.state.value

    private fun send(vararg events: CaptureEvent) {
        events.forEach(draft::onEvent)
        scope.runCurrent()
    }

    private fun review(vararg items: CaptureItem) {
        gateway.reading = FakeReading(items.toList(), listOf("went for a walk"))
        send(CaptureEvent.Text(" drank 500 ml, slept 7 hours, ate a sandwich\n"), CaptureEvent.Review)
    }

    @Test
    fun `writable items start chosen and problems do not`() {
        review(water, sleep, food)
        assertEquals(listOf("drank 500 ml, slept 7 hours, ate a sandwich"), gateway.texts)
        assertEquals(setOf(0, 1), state.chosen)
        assertFalse(state.canChoose(2))
    }

    @Test
    fun `commit sends only chosen writable items`() {
        review(water, sleep, food)
        send(CaptureEvent.Choose(1, on = false), CaptureEvent.Log)
        assertEquals(listOf(listOf(water)), gateway.commits)
        assertEquals(CaptureUiState(result = CaptureOutcome(written = 1, failed = 0)), state)
        assertEquals(1, logged.size)
    }

    @Test
    fun `an item with a problem is never sent`() {
        review(water, food)
        send(CaptureEvent.Choose(1, on = true), CaptureEvent.Choose(7, on = true), CaptureEvent.Log)
        assertEquals(listOf(listOf(water)), gateway.commits)
    }

    @Test
    fun `nothing chosen logs nothing`() {
        review(water, food)
        send(CaptureEvent.Choose(0, on = false), CaptureEvent.Log)
        assertFalse(state.canLog)
        assertEquals(0, gateway.commits.size)
    }

    @Test
    fun `review needs text`() {
        send(CaptureEvent.Text("   \n"), CaptureEvent.Review)
        assertFalse(state.canReview)
        assertEquals(0, gateway.texts.size)
    }

    @Test
    fun `two identical items are chosen apart`() {
        review(water, water)
        send(CaptureEvent.Choose(0, on = false))
        assertEquals(setOf(1), state.chosen)
        send(CaptureEvent.Log)
        assertEquals(listOf(listOf(water)), gateway.commits)
    }

    @Test
    fun `log is sent once, and nothing changes while it runs`() {
        review(water, sleep)
        gateway.gate = CompletableDeferred()
        send(CaptureEvent.Log, CaptureEvent.Log, CaptureEvent.Choose(0, on = false), CaptureEvent.Text("x"))
        assertEquals(CaptureStep.Logging, state.step)
        assertEquals(setOf(0, 1), state.chosen)
        gateway.gate?.complete(Unit)
        scope.runCurrent()
        // A tap that comes after the answer has nothing left to log.
        send(CaptureEvent.Log)
        assertEquals(1, gateway.commits.size)
    }

    @Test
    fun `with nothing saved the reading stays to try again`() {
        review(water)
        gateway.committed = Outcome.Err(offline)
        send(CaptureEvent.Log)
        assertEquals(offline, state.error)
        assertEquals(setOf(0), state.chosen)
        gateway.committed = Outcome.Ok(CaptureOutcome(written = 0, failed = 1))
        send(CaptureEvent.Log)
        assertEquals(CaptureOutcome(written = 0, failed = 1), state.result)
        assertEquals(listOf(water), state.items)
        assertNull(state.error)
        assertEquals(0, logged.size)
    }

    @Test
    fun `a reading that fails leaves the one before it`() {
        review(water)
        gateway.parsed = Outcome.Err(offline)
        send(CaptureEvent.Review)
        assertEquals(offline, state.error)
        assertEquals(listOf(water), state.items)
        assertNull(state.step)
    }
}
