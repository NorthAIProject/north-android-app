package com.fernandocorreia.khepri.feature.reviews.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) = Unit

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
abstract class ReviewsModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-15T02:00:00Z"), ZoneId.of("America/Lima"))
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    protected val writes = immediateAccountWrites()
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>) {
        watching.launch(main.dispatcher) { state.collect {} }
        settle()
    }

    protected fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stopWatching() = watching.cancel()
}
