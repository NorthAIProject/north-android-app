package com.fernandocorreia.khepri.feature.progress.ui.fitness

import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.repository.FitnessBodyRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadFitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class FitnessViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private class Phone : FitnessSource {
        override var isAvailable = true
        var answer: Outcome<FitnessSnapshot> = Outcome.Ok(previewReading.snapshot)
        var gate: CompletableDeferred<Unit>? = null
        val asked = mutableListOf<LocalDate>()

        override suspend fun read(today: LocalDate): Outcome<FitnessSnapshot> {
            asked += today
            gate?.await()
            return answer
        }
    }

    private class Server : FitnessBodyRepository {
        var answer: Outcome<FitnessBody> = Outcome.Ok(previewBody)
        var reads = 0

        override suspend fun body(): Outcome<FitnessBody> {
            reads++
            return answer
        }
    }

    private val today = LocalDate.of(2026, 11, 26)
    private val failed = AppError.Storage
    private val clock = Evening()
    private val phone = Phone()
    private val server = Server()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val model by lazy {
        FitnessViewModel(FitnessReader(phone, clock), LoadFitnessBody(server), navigator, bus)
    }

    /** Eight in the evening of [day]. */
    private inner class Evening : Clock() {
        var day: LocalDate = today

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = day.atTime(20, 0).toInstant(ZoneOffset.UTC)
    }

    private val shown
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun send(event: FitnessEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the phone and the server are read for today`() {
        watch()
        assertEquals(previewReading, shown.movement.value)
        assertEquals(previewBody, shown.body.value)
        assertEquals(listOf(today), phone.asked)
    }

    @Test
    fun `movement does not wait for the server, and the weight not for the phone`() {
        phone.gate = CompletableDeferred()
        watch()
        assertEquals(previewBody, shown.body.value)
        assertEquals(Loadable.Loading, shown.movement.shown)
        server.answer = Outcome.Err(failed)
        phone.gate?.complete(Unit)
        send(FitnessEvent.RetryBody)
        assertEquals(previewReading, shown.movement.value)
        assertEquals(Loadable.Failed(failed), shown.body.shown)
    }

    @Test
    fun `a first read that fails can be tried again, a later one keeps what is there`() {
        phone.answer = Outcome.Err(failed)
        watch()
        assertEquals(Loadable.Failed(failed), shown.movement.shown)
        phone.answer = Outcome.Ok(previewReading.snapshot)
        send(FitnessEvent.RetryMovement)
        assertEquals(previewReading, shown.movement.value)
        phone.answer = Outcome.Err(failed)
        send(FitnessEvent.Refresh)
        assertEquals(previewReading, shown.movement.value)
        assertEquals(failed, shown.movement.refreshError)
        assertFalse(shown.pulling)
    }

    @Test
    fun `pulled down it spins until both answered`() {
        watch()
        phone.gate = CompletableDeferred()
        send(FitnessEvent.Refresh)
        assertTrue(shown.pulling)
        phone.gate?.complete(Unit)
        settle()
        assertFalse(shown.pulling)
    }

    @Test
    fun `a weight saved elsewhere shows when it is saved`() {
        watch()
        server.answer = Outcome.Ok(previewBody.copy(weightKg = 70.0))
        bus.changed(DataScope.Nutrition)
        settle()
        assertEquals(70.0, shown.body.value?.weightKg)
    }

    @Test
    fun `coming back reads both again, and joins a read still running`() {
        watch()
        send(FitnessEvent.Reload)
        assertEquals(2, phone.asked.size)
        assertEquals(2, server.reads)
        phone.gate = CompletableDeferred()
        send(FitnessEvent.Reload)
        send(FitnessEvent.Reload)
        assertEquals(3, phone.asked.size)
    }

    @Test
    fun `past midnight the week moves on, even when the read fails`() {
        watch()
        phone.answer = Outcome.Err(failed)
        send(FitnessEvent.Reload)
        assertEquals(today, shown.today)
        clock.day = today.plusDays(1)
        send(FitnessEvent.Reload)
        assertEquals(today.plusDays(1), phone.asked.last())
        assertEquals(today.plusDays(1), shown.today)
        assertEquals(previewReading, shown.movement.value)
    }

    @Test
    fun `a failed weight read keeps the last one and says so`() {
        watch()
        server.answer = Outcome.Err(failed)
        send(FitnessEvent.Reload)
        assertEquals(previewBody, shown.body.value)
        assertEquals(failed, shown.body.refreshError)
    }

    @Test
    fun `a sign-out says nothing`() {
        server.answer = Outcome.Err(AppError.SignedOut)
        watch()
        assertEquals(StatsBlock<FitnessBody>(), shown.body)
    }

    @Test
    fun `without a source the phone is never asked`() {
        phone.isAvailable = false
        watch()
        send(FitnessEvent.Refresh)
        assertFalse(shown.isAvailable)
        assertNull(shown.movement.value)
        assertEquals(previewBody, shown.body.value)
        assertTrue(phone.asked.isEmpty())
        assertFalse(shown.pulling)
    }

    @Test
    fun `the rows open the app's own pages, and Back closes`() {
        send(FitnessEvent.OpenHistory)
        send(FitnessEvent.OpenBodyAndGoal)
        send(FitnessEvent.Back)
        assertEquals(listOf(Route.ActivityHistory, Route.BodyAndGoal), navigator.pushed)
        assertEquals(listOf<Route>(Route.Fitness), navigator.closed)
    }
}
