package com.fernandocorreia.khepri.feature.friends.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SocialWrites
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

class FakeNavigator : Navigator {
    val opened = mutableListOf<AppDestination>()
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) {
        opened += destination
    }

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

/** Plain tests on a hand-advanced Main. */
abstract class FriendsModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-20T20:30:00Z"), ZoneId.of("America/Lima"))
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    protected val writes = immediateAccountWrites()
    protected val social = SocialWrites(writes, bus)
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>): Job =
        watching.launch(main.dispatcher) { state.collect {} }.also { settle() }

    /** Another screen covers this one for longer than its state and the page under it are kept warm. */
    @OptIn(ExperimentalCoroutinesApi::class)
    protected fun cover(watcher: Job) {
        watcher.cancel()
        main.dispatcher.scheduler.advanceTimeBy(COVERED_MS)
    }

    protected fun settle() = main.dispatcher.scheduler.runCurrent()

    /** What an account's own scope is, on the hand-advanced Main. */
    protected fun accountScope() = CoroutineScope(watching.coroutineContext + main.dispatcher)

    @AfterEach fun stopWatching() = watching.cancel()

    private companion object {
        const val COVERED_MS = 11_000L
    }
}
