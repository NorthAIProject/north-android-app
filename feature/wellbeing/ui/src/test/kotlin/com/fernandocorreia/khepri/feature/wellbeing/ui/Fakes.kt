package com.fernandocorreia.khepri.feature.wellbeing.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.previewCare
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

/** The last thing sent is in [changes]. Drinks add up as on the server, so the order of the answers shows. */
class FakeCare : CareRepository {
    var care: Care = previewCare
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each change before it is made. */
    var gate: CompletableDeferred<Unit>? = null
    /** Holds a read once the server has answered it. */
    var readGate: CompletableDeferred<Unit>? = null
    val changes = mutableListOf<CareChange>()
    var reads = 0

    override suspend fun care(): Outcome<Care> {
        reads++
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(care)
        readGate?.await()
        return answer
    }

    override suspend fun change(change: CareChange): Outcome<Care> {
        changes += change
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        if (change is CareChange.AddDrink) {
            care = care.copy(water = care.water.copy(totalMl = care.water.totalMl + change.ml))
        }
        return Outcome.Ok(care)
    }
}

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

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
abstract class ModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-14T12:00:00Z"), ZoneOffset.UTC)
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>) {
        watching.launch(main.dispatcher) { state.collect {} }
        advance()
    }

    protected fun advance(ms: Long = 0) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    @AfterEach fun stopWatching() = watching.cancel()
}
