package com.fernandocorreia.khepri.feature.progress.ui.check

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLock
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.FakeAccountUnits
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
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

/** Plain tests on a hand-advanced Main. It is late in the evening in Lima, and already the next day in UTC. */
abstract class CheckModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-11-20T02:00:00Z"), ZoneId.of("America/Lima"))
    protected val offline = AppError.Network(interrupted = false)
    protected val busy = AppError.Server(503, "Comparing is not available right now.", null)
    protected val repository = FakeProgressChecks()
    protected val frames = FakeFrames()
    protected val lock = PhotoLock(FakeLockStore())
    protected val kept = KeptPhotos(frames, lock, LoadProgressChecks(repository))
    protected val units = FakeAccountUnits(imperial = false)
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
