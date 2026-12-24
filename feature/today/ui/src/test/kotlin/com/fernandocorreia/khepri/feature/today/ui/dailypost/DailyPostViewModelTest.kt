package com.fernandocorreia.khepri.feature.today.ui.dailypost

import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDailyPosts
import com.fernandocorreia.khepri.feature.today.domain.usecase.SetPostKudos
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.ZONE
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

class DailyPostViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val server = FakeDailyPosts()
    private val navigator = FakeNavigator()
    private val scope = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val model by lazy {
        val writes = AccountWrites(CoroutineScope(scope.coroutineContext + main.dispatcher))
        DailyPostViewModel(
                LoadDailyPosts(server),
                SetPostKudos(server, writes),
                navigator,
                MovableClock(NOW, ZONE),
            )
            .also {
                scope.launch(main.dispatcher) { it.state.collect {} }
                settle()
            }
    }
    private val state
        get() = model.state.value

    private val shown: DailyPosts
        get() = (state.page.content as Loadable.Content<DailyPosts>).value

    private val earlier: DailyPost
        get() = shown.earlier.single()

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun tapKudos() {
        model.onEvent(DailyPostEvent.Kudos(earlier))
        settle()
    }

    @AfterEach fun stop() = scope.cancel()

    @Test
    fun `kudos flip at once and go back if refused`() {
        server.gate = CompletableDeferred()
        server.refusal = offline
        assertEquals(0, model.let { earlier.kudos })
        tapKudos()
        assertEquals(1, earlier.kudos)
        assertTrue(earlier.kudoed)
        server.gate?.complete(Unit)
        settle()
        assertEquals(previewPosts.earlier.single(), earlier)
        assertEquals("p2" to offline, state.refused)
    }

    @Test
    fun `the next tap clears the refusal`() {
        server.refusal = offline
        model
        tapKudos()
        server.refusal = null
        tapKudos()
        assertNull(state.refused)
        assertEquals(1, earlier.kudos)
    }

    @Test
    fun `two quick taps end on the last wish`() {
        server.gate = CompletableDeferred()
        model
        tapKudos()
        tapKudos()
        assertEquals(0, earlier.kudos)
        assertEquals(listOf("p2" to true), server.asked)
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("p2" to true, "p2" to false), server.asked)
        assertEquals(previewPosts, shown)
        assertEquals(previewPosts, server.list)
    }

    @Test
    fun `leaving after two quick taps still ends on the last wish`() {
        server.gate = CompletableDeferred()
        model
        tapKudos()
        tapKudos()
        model.viewModelScope.cancel()
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf("p2" to true, "p2" to false), server.asked)
        assertEquals(previewPosts, server.list)
    }

    @Test
    fun `a second kudos refused leaves the first`() {
        server.gate = CompletableDeferred()
        model
        tapKudos()
        tapKudos()
        server.refuseAfter = 1
        server.gate?.complete(Unit)
        settle()
        assertTrue(earlier.kudoed)
        assertEquals("p2" to offline, state.refused)
        assertEquals(server.list, shown)
    }

    @Test
    fun `a refused kudos keeps the newer count`() {
        server.gate = CompletableDeferred()
        server.refusal = offline
        model
        tapKudos()
        server.list = previewPosts.copy(earlier = previewPosts.earlier.map { it.copy(kudos = 10) })
        model.onEvent(DailyPostEvent.Refresh)
        settle()
        assertEquals(11, earlier.kudos)
        server.gate?.complete(Unit)
        settle()
        assertEquals(10, earlier.kudos)
    }

    @Test
    fun `a refresh that began before the kudos does not take them back`() {
        model
        val readsBefore = server.reads
        server.readGate = CompletableDeferred()
        model.onEvent(DailyPostEvent.Refresh)
        settle()
        tapKudos()
        server.readGate?.complete(Unit)
        settle()
        assertTrue(earlier.kudoed)
        assertEquals(1, earlier.kudos)
        assertEquals(readsBefore + 2, server.reads)
    }

    @Test
    fun `a failed refresh keeps the posts`() {
        model
        server.refusedList = offline
        model.onEvent(DailyPostEvent.Refresh)
        settle()
        assertEquals(previewPosts, shown)
    }

    @Test
    fun `a first read that fails says so, and trying again reads the posts`() {
        server.refusedList = offline
        model
        assertEquals(Loadable.Failed(offline), state.page.content)
        server.refusedList = null
        model.onEvent(DailyPostEvent.Refresh)
        settle()
        assertEquals(previewPosts, shown)
    }

    @Test
    fun `asking the coach carries the draft`() {
        model.onEvent(DailyPostEvent.AskCoach(checkNotNull(shown.today)))
        assertEquals(
            listOf<Any>(AppDestination.AskCoach("About today's post, \"Water before meals\": ")),
            navigator.opened,
        )
    }
}
