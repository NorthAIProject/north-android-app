package com.fernandocorreia.khepri.feature.today.ui.body

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogBody
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import com.fernandocorreia.khepri.feature.today.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayRepository
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.ZONE
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import java.time.Duration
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

class BodyViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeTodayRepository().apply { day(TODAY).value = Cached(fullDay(), NOW) }
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val saved = SavedStateHandle()
    private val clock = MovableClock(NOW, ZONE)
    private val watching = CoroutineScope(SupervisorJob())

    private val logged = mutableListOf<BodyEntry>()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private var gate: CompletableDeferred<Unit>? = null

    private fun open(): BodyViewModel {
        val log =
            LogBody(
                { entry ->
                    logged += entry
                    gate?.await()
                    answer
                },
                bus,
                AccountWrites(CoroutineScope(watching.coroutineContext + main.dispatcher)),
            )
        val model = BodyViewModel(log, ObserveDay(repository), RefreshDay(repository), bus, navigator, clock, saved)
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        return model
    }

    private val model by lazy(::open)
    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun send(vararg events: BodyEvent) {
        events.forEach {
            model.onEvent(it)
            settle()
        }
    }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `the sheet is about today, not the day on screen`() {
        assertEquals(TODAY, state.today)
        assertEquals(fullDay().body, state.body)
        assertEquals(listOf(TODAY), repository.dayRefreshes)
        send(BodyEvent.Sore(severity = 2))
        assertEquals(listOf<BodyEntry>(BodyEntry.Sore("neck", 2)), logged)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        assertEquals(listOf(TODAY, TODAY), repository.dayRefreshes)
        assertEquals(BodyNote.Saved, state.notes[BodySection.Soreness])
    }

    @Test
    fun `past midnight it turns to the new day`() {
        send(BodyEvent.Sore(severity = 2))
        clock.now = NOW.plus(Duration.ofDays(1))
        main.dispatcher.scheduler.advanceTimeBy(60_000)
        settle()
        assertEquals(TODAY.plusDays(1), state.today)
        assertNull(state.body)
        assertEquals(emptyMap<BodySection, BodyNote>(), state.notes)
        assertEquals(TODAY.plusDays(1), repository.dayRefreshes.last())
    }

    @Test
    fun `an empty target clears it`() {
        send(BodyEvent.Target(""), BodyEvent.SaveTarget)
        assertEquals(listOf<BodyEntry>(BodyEntry.TargetWeight(null)), logged)
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), bus.emitted)
    }

    @Test
    fun `a target nobody touched is not saved, so one not read yet is not cleared`() {
        send(BodyEvent.SaveTarget)
        assertFalse(state.canSaveTarget)
        assertEquals(emptyList<BodyEntry>(), logged)
    }

    @Test
    fun `a target of 19_9 or 400_1 cannot be saved`() {
        listOf("19.9", "400.1", "7,", ",", "1.2.3", "seventy").forEach {
            send(BodyEvent.Target(it), BodyEvent.SaveTarget)
            assertFalse(state.canSaveTarget, it)
        }
        assertEquals(emptyList<BodyEntry>(), logged)
        send(BodyEvent.Target("20"), BodyEvent.SaveTarget, BodyEvent.Target("400"), BodyEvent.SaveTarget)
        assertEquals(listOf<BodyEntry>(BodyEntry.TargetWeight(20.0), BodyEntry.TargetWeight(400.0)), logged)
    }

    @Test
    fun `a comma is a decimal point, and a target has one decimal`() {
        send(BodyEvent.Target("71,5"), BodyEvent.SaveTarget, BodyEvent.Target("71.46"), BodyEvent.SaveTarget)
        assertEquals(List<BodyEntry>(2) { BodyEntry.TargetWeight(71.5) }, logged)
    }

    @Test
    fun `diastolic equal to systolic cannot be saved`() {
        send(BodyEvent.Systolic(90), BodyEvent.Diastolic(90), BodyEvent.SavePressure)
        assertFalse(state.canSavePressure)
        assertEquals(emptyList<BodyEntry>(), logged)
        send(BodyEvent.Diastolic(89), BodyEvent.SavePressure)
        assertEquals(listOf<BodyEntry>(BodyEntry.Pressure(90, 89)), logged)
    }

    @Test
    fun `one write at a time in a section`() {
        gate = CompletableDeferred()
        send(BodyEvent.Sore(2), BodyEvent.Sore(3), BodyEvent.Clear("quads"), BodyEvent.SavePressure)
        assertEquals(listOf(BodyEntry.Sore("neck", 2), BodyEntry.Pressure(120, 80)), logged)
        assertTrue(state.isSaving)
        gate?.complete(Unit)
        settle()
        assertFalse(state.isSaving)
        send(BodyEvent.Clear("quads"))
        assertEquals(BodyEntry.ClearSore("quads"), logged.last())
    }

    @Test
    fun `a refused save keeps what was typed and says why`() {
        answer = OFFLINE
        send(BodyEvent.Target("68"), BodyEvent.SaveTarget)
        assertEquals("68", state.target)
        assertEquals(BodyNote.Refused(OFFLINE.error), state.notes[BodySection.Target])
        send(BodyEvent.Target("69"))
        assertNull(state.notes[BodySection.Target])
    }

    @Test
    fun `a read does not overwrite a target being typed, and a saved one gives way to the server's`() {
        send(BodyEvent.Target("68"))
        repository.day(TODAY).value = Cached(fullDay().copy(body = fullDay().body.copy(targetWeightKg = 71.0)), NOW)
        settle()
        assertEquals("68", state.target)
        send(BodyEvent.SaveTarget)
        repository.day(TODAY).value = Cached(fullDay().copy(body = fullDay().body.copy(targetWeightKg = 68.0)), NOW)
        settle()
        assertNull(state.target)
        assertEquals(BodyNote.Saved, state.notes[BodySection.Target])
    }

    @Test
    fun `the region and the target survive process death, a blood pressure is never written down`() {
        send(BodyEvent.Region("quads"), BodyEvent.Target("68"), BodyEvent.Systolic(131), BodyEvent.Diastolic(85))
        assertEquals(131 to 85, state.systolic to state.diastolic)
        assertEquals(setOf("region", "target"), saved.keys())
        val again = open().state.value
        assertEquals("quads", again.region)
        assertEquals("68", again.target)
        assertEquals(120 to 80, again.systolic to again.diastolic)
    }

    @Test
    fun `weight and height opens over the sheet`() {
        send(BodyEvent.OpenMeasurements)
        assertEquals(listOf<Any>(Route.BodyAndGoal), navigator.opened)
        assertEquals(emptyList<Route>(), navigator.closed)
        send(BodyEvent.Done)
        assertEquals(listOf<Route>(Sheet.Body), navigator.closed)
    }

    @Test
    fun `signed out shows nothing`() {
        answer = Outcome.Err(AppError.SignedOut)
        send(BodyEvent.SavePressure)
        assertEquals(emptyMap<BodySection, BodyNote>(), state.notes)
    }

    @Test
    fun `soreness follows the day as it is read again`() {
        assertEquals(emptyList<SoreArea>(), day().body.soreness)
        repository.day(TODAY).value =
            Cached(day().run { copy(body = body.copy(soreness = listOf(SoreArea("jaw", 1)))) }, NOW)
        settle()
        assertEquals(listOf(SoreArea("jaw", 1)), state.body?.soreness)
    }
}
