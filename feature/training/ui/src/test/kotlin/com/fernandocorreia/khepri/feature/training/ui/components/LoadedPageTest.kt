package com.fernandocorreia.khepri.feature.training.ui.components

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.training.ui.FakeHeld
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class LoadedPageTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val source = FakeHeld<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val offline = AppError.Network(interrupted = false)

    private fun open() =
        LoadedPage(source.held, source::refresh, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), scope).also {
            scope.launch { it.state.collect {} }
        }

    @AfterEach fun stop() = scope.cancel()

    @Test
    fun `a first read that fails is the page, and trying again is loading until it answers`() {
        val page = open()
        assertEquals(Loadable.Failed(offline), page.state.value.content)
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        source.answer = Outcome.Ok("new")
        page.refresh()
        assertEquals(Loadable.Loading, page.state.value.content)
        gate.complete(Unit)
        assertEquals(Loadable.Content("new"), page.state.value.content)
    }

    @Test
    fun `a read that fails keeps what is held and says so, unless only the disk failed`() {
        source.held.value = Cached("old", Instant.EPOCH)
        val page = open()
        assertEquals(Loadable.Content("old"), page.state.value.content)
        assertNotNull(page.state.value.stale)
        source.answer = Outcome.Err(AppError.Storage)
        page.refresh()
        assertEquals(Loadable.Content("old"), page.state.value.content)
        assertNull(page.state.value.stale)
    }

    @Test
    fun `a change during a read is read after it`() {
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        val page = open()
        page.reload()
        page.reload()
        assertEquals(1, source.refreshes)
        gate.complete(Unit)
        assertEquals(2, source.refreshes)
    }
}
