package com.fernandocorreia.khepri.feature.progress.ui.check.result

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.CheckModelTest
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CheckResultViewModelTest : CheckModelTest() {
    private val route = Route.ProgressCheckResult("october")
    private val model by lazy {
        CheckResultViewModel(
            route,
            LoadProgressChecks(repository),
            DeleteProgressCheck(repository, bus, writes),
            kept,
            units,
            navigator,
            clock,
            bus,
        )
    }

    private val state
        get() = model.state.value

    private fun send(event: CheckResultEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `the check is measured against the one before it`() {
        watch(model.state)
        val checks = previewChecks.checks
        assertEquals(Loadable.Content(ShownCheck(checks[1], checks[2])), state.page.content)
    }

    @Test
    fun `its photos wait for the lock, and go when it closes`() {
        watch(model.state)
        assertEquals(emptyList<String>(), frames.asked)
        send(CheckResultEvent.Unlocked(done = true))
        assertEquals(setOf("front-1", "side-1", "back-1"), state.photos.keys)
        lock.close()
        settle()
        assertEquals(emptySet<String>(), state.photos.keys)
        assertEquals(PhotoGate(isOn = true, isOpen = false), state.gate)
        assertEquals(3, frames.asked.size)
    }

    @Test
    fun `deleting asks first, and then closes`() {
        watch(model.state)
        send(CheckResultEvent.AskToDelete(open = true))
        assertTrue(state.isAsking)
        assertEquals(emptyList<Any?>(), repository.sent)
        send(CheckResultEvent.Delete)
        assertEquals(listOf<Any?>("delete october"), repository.sent)
        assertEquals(listOf<Route>(route), navigator.closed)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a check that could not be deleted stays, and says why`() {
        repository.refusal = offline
        watch(model.state)
        send(CheckResultEvent.Delete)
        assertEquals(offline, state.error)
        assertFalse(state.isDeleting)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `a check that is gone is said to be`() {
        repository.checks = previewChecks.copy(checks = emptyList())
        watch(model.state)
        assertEquals(Loadable.Failed(AppError.NotFound(null)), state.page.content)
    }
}
