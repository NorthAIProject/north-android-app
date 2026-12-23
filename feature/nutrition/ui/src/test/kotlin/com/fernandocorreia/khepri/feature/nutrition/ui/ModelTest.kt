package com.fernandocorreia.khepri.feature.nutrition.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.NutritionWrites
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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

class MovableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = fixed(now, zone)

    override fun instant(): Instant = now
}

/**
 * Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. The
 * writes run at once, on an account scope no test cancels.
 */
abstract class ModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock = MovableClock(Instant.parse("2026-10-14T12:00:00Z"))
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    protected val writes = NutritionWrites(immediateAccountWrites(), bus)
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
