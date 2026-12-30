package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.repository.FitnessBodyRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadFitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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

        override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> {
            check(span == FitnessSpan.All) { "the screen shows more than a week" }
            asked += today
            gate?.await()
            return answer
        }
    }

    private class Health : HealthConnection {
        override var availability = HealthAvailability.Available
        override val link = MutableStateFlow(HealthLink())
        var allows = true
        var isNew = false
        var end: Outcome<HealthSyncEnd> = Outcome.Ok(HealthSyncEnd.Off)
        var gate: CompletableDeferred<Unit>? = null
        var onSync = {}
        val answers = mutableListOf<Boolean>()
        var syncs = 0

        override suspend fun access() = Outcome.Ok(HealthAccess(allows, isNew))

        override fun wanted() = setOf("steps")

        override suspend fun answered(switchOn: Boolean): Outcome<Boolean> {
            answers += switchOn
            return Outcome.Ok(allows)
        }

        override suspend fun askInOnboarding() = error("the wizard's to call")

        override suspend fun answeredInOnboarding(userId: String) = error("the wizard's to call")

        override suspend fun sync(): Outcome<HealthSyncEnd> {
            syncs++
            gate?.await()
            onSync()
            return end
        }

        override fun refresh() = error("not the screen's to call")

        override suspend fun stop() = error("not the screen's to call")

        override suspend fun stopAndDelete() = error("not the screen's to call")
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
    private val health = Health()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()
    private val model by lazy { model() }

    private fun model() =
        FitnessViewModel(FitnessReader(phone, clock), health, LoadFitnessBody(server), navigator, clock, saved, bus)

    /** Eight in the evening of [day]. */
    private inner class Evening : Clock() {
        var day: LocalDate = today
        var later: Duration = Duration.ZERO

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = day.atTime(20, 0).toInstant(ZoneOffset.UTC) + later
    }

    private val shown
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun asks(): List<Set<String>> {
        val asks = mutableListOf<Set<String>>()
        watching.launch(main.dispatcher) { model.effects.collect { asks += it } }
        settle()
        return asks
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
    fun `Connect asks once, reads what was allowed, and does not switch the sync on`() {
        phone.answer = Outcome.Ok(FitnessSnapshot())
        watch()
        val asks = asks()
        send(FitnessEvent.Connect)
        send(FitnessEvent.Connect)
        assertEquals(listOf(setOf("steps")), asks)
        assertTrue(shown.sync.connecting)
        phone.answer = Outcome.Ok(previewReading.snapshot)
        send(FitnessEvent.Answered)
        assertEquals(listOf(false), health.answers)
        assertEquals(previewReading, shown.movement.value)
        assertFalse(shown.sync.connecting || shown.sync.refused)
        assertEquals(0, health.syncs)
    }

    @Test
    fun `nothing allowed leads elsewhere, until asked again`() {
        health.allows = false
        watch()
        send(FitnessEvent.Connect)
        send(FitnessEvent.Answered)
        assertTrue(shown.sync.refused)
        send(FitnessEvent.Connect)
        assertFalse(shown.sync.refused)
    }

    @Test
    fun `allowed in Health Connect itself, the card stops saying that nothing is`() {
        health.allows = false
        watch()
        send(FitnessEvent.Connect)
        send(FitnessEvent.Answered)
        send(FitnessEvent.Reload)
        assertTrue(shown.sync.refused)
        health.allows = true
        send(FitnessEvent.Reload)
        assertFalse(shown.sync.refused)
    }

    @Test
    fun `a failed sync is not said again on coming back`() {
        watch()
        health.end = Outcome.Err(failed)
        send(FitnessEvent.Sync)
        assertEquals(failed, shown.sync.error)
        send(FitnessEvent.Reload)
        assertNull(shown.sync.error)
    }

    @Test
    fun `someone who syncs is asked once for kinds of data added since, and nobody else`() {
        health.isNew = true
        health.link.value = HealthLink(enabled = true)
        watch()
        val asks = asks()
        send(FitnessEvent.Reload)
        assertEquals(1, asks.size)
    }

    @Test
    fun `made again behind the system's screen, it does not ask a second time`() {
        health.isNew = true
        health.link.value = HealthLink(enabled = true)
        watch()
        assertEquals(1, asks().size)
        val again = model()
        val asks = mutableListOf<Set<String>>()
        watching.launch(main.dispatcher) { again.effects.collect { asks += it } }
        watching.launch(main.dispatcher) { again.state.collect {} }
        settle()
        assertTrue(asks.isEmpty())
    }

    @Test
    fun `new kinds allowed while the sync is on are sent at once`() {
        health.link.value = HealthLink(enabled = true)
        watch()
        send(FitnessEvent.Answered)
        assertEquals(1, health.syncs)
        health.allows = false
        send(FitnessEvent.Answered)
        assertEquals(1, health.syncs)
    }

    @Test
    fun `pulled down while Sync runs, it spins until that ends`() {
        watch()
        health.gate = CompletableDeferred()
        send(FitnessEvent.Sync)
        assertFalse(shown.pulling)
        send(FitnessEvent.Refresh)
        assertTrue(shown.pulling)
        health.gate?.complete(Unit)
        settle()
        assertFalse(shown.pulling || shown.sync.syncing)
        assertEquals(1, health.syncs)
    }

    @Test
    fun `how long ago the last sync was moves on while the page is open`() {
        val at = clock.instant()
        health.link.value = HealthLink(true, HealthSyncReport(at, readings = 3, workouts = 0))
        watch()
        clock.later = Duration.ofMinutes(1)
        main.dispatcher.scheduler.advanceTimeBy(60_001)
        assertEquals(LastSync(at, at + Duration.ofMinutes(1)), shown.sync.last)
    }

    @Test
    fun `with the sync off nobody is asked on opening`() {
        health.isNew = true
        watch()
        assertTrue(asks().isEmpty())
    }

    @Test
    fun `Sync that is off only reads again`() {
        watch()
        send(FitnessEvent.Sync)
        assertEquals(1, health.syncs)
        assertEquals(2, phone.asked.size)
        assertFalse(shown.sync.syncing || shown.pulling)
    }

    @Test
    fun `Sync that sent something reads once, as the change is heard, and says when it was`() {
        watch()
        val at = clock.instant()
        health.end = Outcome.Ok(HealthSyncEnd.Done)
        health.onSync = {
            health.link.value = HealthLink(true, HealthSyncReport(at, readings = 3, workouts = 0))
            bus.changed(DataScope.Day)
            bus.changed(DataScope.Training)
        }
        health.gate = CompletableDeferred()
        send(FitnessEvent.Sync)
        send(FitnessEvent.Sync)
        assertTrue(shown.sync.syncing)
        health.gate?.complete(Unit)
        settle()
        assertEquals(1, health.syncs)
        assertEquals(2, phone.asked.size)
        assertEquals(LastSync(at, at), shown.sync.last)
        assertFalse(shown.sync.syncing)
    }

    @Test
    fun `a failed sync says so, reads again, and the next one clears it`() {
        watch()
        health.end = Outcome.Err(failed)
        send(FitnessEvent.Sync)
        assertEquals(failed, shown.sync.error)
        assertEquals(2, phone.asked.size)
        health.end = Outcome.Err(AppError.SignedOut)
        send(FitnessEvent.Sync)
        assertNull(shown.sync.error)
    }

    @Test
    fun `Health Connect installed meanwhile is there on coming back`() {
        phone.isAvailable = false
        health.availability = HealthAvailability.NeedsInstall
        watch()
        assertTrue(shown.sync.canInstall && !shown.isAvailable)
        phone.isAvailable = true
        health.availability = HealthAvailability.Available
        send(FitnessEvent.Reload)
        assertTrue(shown.isAvailable && !shown.sync.canInstall)
        assertEquals(previewReading, shown.movement.value)
    }

    @Test
    fun `the rows open the app's own pages, and Back closes`() {
        send(FitnessEvent.OpenHistory)
        send(FitnessEvent.OpenBodyAndGoal)
        send(FitnessEvent.OpenHealthConnect)
        send(FitnessEvent.Back)
        assertEquals(
            listOf(Route.ActivityHistory, Route.BodyAndGoal, Route.SettingsPage(SettingsPageId.HealthConnect)),
            navigator.pushed,
        )
        assertEquals(listOf<Route>(Route.Fitness), navigator.closed)
    }
}
