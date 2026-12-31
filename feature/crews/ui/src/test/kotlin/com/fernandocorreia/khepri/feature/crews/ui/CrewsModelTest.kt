package com.fernandocorreia.khepri.feature.crews.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CrewWrites
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main. */
abstract class CrewsModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-20T20:30:00Z"), ZoneOffset.UTC)
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    protected val server = FakeCrews()
    protected val writes = CrewWrites(immediateAccountWrites(), bus)
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>) {
        watching.launch(main.dispatcher) { state.collect {} }
        settle()
    }

    protected fun watch(run: suspend () -> Unit) {
        watching.launch(main.dispatcher) { run() }
        settle()
    }

    protected fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stopWatching() = watching.cancel()
}
