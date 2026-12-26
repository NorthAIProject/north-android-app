package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadHorizon
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadLiftForecast
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftViewModel
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HorizonViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeHorizon()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val saved = SavedStateHandle()
    private val pictures = SharedPictures { "content://shares/${it.size}" }
    private val model by lazy { HorizonViewModel(LoadHorizon(repository), navigator, pictures, bus, saved) }
    private val twoWeeks = WhatIf(weeksOff = 2)

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun <T> watch(state: StateFlow<T>) {
        watching.launch(main.dispatcher) { state.collect {} }
        settle()
    }

    private fun send(event: HorizonEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `it is shared with its picture, or in words when there is none`() = runBlocking {
        model.onEvent(HorizonEvent.Share(ByteArray(3)))
        settle()
        assertEquals(ShareHorizon("content://shares/3"), model.effects.first())
        model.onEvent(HorizonEvent.Share(null))
        settle()
        assertEquals(ShareHorizon(null), model.effects.first())
    }

    @Test
    fun `only lifts with a range are shared, never the body, and never a what-if`() {
        val shared = previewHorizon.sharedLifts()
        assertEquals(listOf("Barbell Squat" to 12, "Bench Press" to 5), shared.map { it.name to it.weeks })
        assertEquals(emptyList<SharedLift>(), previewHorizon.copy(whatIf = WhatIf(weeksOff = 1)).sharedLifts())
        assertEquals(emptyList<SharedLift>(), previewTooLittle.sharedLifts())
        val many = List(5) { previewSquat.copy(of = ForecastOf.Lift("$it", "Lift $it")) }
        val today = previewSquat.copy(points = previewSquat.points.take(1))
        assertEquals(
            listOf("Lift 0", "Lift 1", "Lift 2"),
            previewHorizon.copy(forecasts = listOf(today) + many).sharedLifts().map { it.name },
        )
    }

    @Test
    fun `it opens on the plain forecast, today`() {
        watch(model.state)
        assertEquals(listOf(WhatIf()), repository.asked)
        assertEquals(0, state.day?.offsetDays)
        assertFalse(state.loading)
    }

    @Test
    fun `the day looked at stays through a what-if, and the forecast stays while the new one loads`() {
        watch(model.state)
        send(HorizonEvent.LookAt(5))
        repository.gates[twoWeeks] = CompletableDeferred()
        send(HorizonEvent.TakeWeeksOff(2))
        assertEquals(twoWeeks, state.whatIf)
        assertTrue(state.loading)
        assertEquals(WhatIf(), state.horizon.value?.whatIf)
        repository.gates.getValue(twoWeeks).complete(Unit)
        settle()
        assertEquals(twoWeeks, state.horizon.value?.whatIf)
        assertFalse(state.loading)
        assertEquals(5, state.day?.offsetDays)
    }

    @Test
    fun `the last what-if tapped is the one shown, whatever answers first`() {
        watch(model.state)
        repository.gates[twoWeeks] = CompletableDeferred()
        val three = WhatIf(weeksOff = 3)
        repository.gates[three] = CompletableDeferred()
        send(HorizonEvent.TakeWeeksOff(2))
        send(HorizonEvent.TakeWeeksOff(3))
        repository.gates.getValue(twoWeeks).complete(Unit)
        settle()
        assertTrue(state.loading)
        assertEquals(WhatIf(), state.horizon.value?.whatIf)
        repository.gates.getValue(three).complete(Unit)
        settle()
        assertEquals(three, state.horizon.value?.whatIf)
        assertFalse(state.loading)
    }

    @Test
    fun `a what-if that fails says so and goes back to the one the forecast answers`() {
        watch(model.state)
        repository.refusal = Outcome.Err(offline)
        send(HorizonEvent.ToggleLighterWeek)
        assertEquals(WhatIf(), state.whatIf)
        assertEquals(offline, state.horizon.refreshError)
        assertFalse(state.loading)
        assertEquals(WhatIf(), state.horizon.value?.whatIf)
        repository.refusal = null
        send(HorizonEvent.ToggleLighterWeek)
        assertEquals(WhatIf(lighterWeek = true), state.horizon.value?.whatIf)
        assertNull(state.horizon.refreshError)
    }

    @Test
    fun `what-ifs add up, the same weeks again take them back, and Plain Forecast clears them`() {
        watch(model.state)
        send(HorizonEvent.TakeWeeksOff(2))
        send(HorizonEvent.ToggleExtraSession)
        assertEquals(WhatIf(weeksOff = 2, extraSession = true), state.whatIf)
        send(HorizonEvent.TakeWeeksOff(2))
        assertEquals(WhatIf(extraSession = true), state.whatIf)
        send(HorizonEvent.PlainForecast)
        assertTrue(state.whatIf.isPlain)
        val asked = repository.asked.size
        send(HorizonEvent.PlainForecast)
        assertEquals(asked, repository.asked.size)
    }

    @Test
    fun `the what-if and the day survive process death, and Try Again asks for that what-if`() {
        watch(model.state)
        send(HorizonEvent.TakeWeeksOff(2))
        send(HorizonEvent.LookAt(7))
        repository.refusal = Outcome.Err(offline)
        val handle = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        val again = HorizonViewModel(LoadHorizon(repository), navigator, pictures, bus, handle)
        watch(again.state)
        assertEquals(Loadable.Failed(offline), again.state.value.horizon.shown)
        repository.refusal = null
        again.onEvent(HorizonEvent.Retry)
        settle()
        assertEquals(twoWeeks, again.state.value.horizon.value?.whatIf)
        assertEquals(7, again.state.value.day?.offsetDays)
    }

    @Test
    fun `a workout logged elsewhere asks again for the what-if shown`() {
        watch(model.state)
        send(HorizonEvent.TakeWeeksOff(2))
        bus.changed(DataScope.Training)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(WhatIf(), twoWeeks, twoWeeks), repository.asked)
    }

    @Test
    fun `a write while a what-if loads asks for that what-if again`() {
        watch(model.state)
        repository.gates[twoWeeks] = CompletableDeferred()
        send(HorizonEvent.TakeWeeksOff(2))
        bus.changed(DataScope.Training)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(WhatIf(), twoWeeks, twoWeeks), repository.asked)
        assertTrue(state.loading)
        repository.gates.getValue(twoWeeks).complete(Unit)
        settle()
        assertEquals(twoWeeks, state.horizon.value?.whatIf)
        assertFalse(state.loading)
    }

    @Test
    fun `when the second of two taps fails, the what-if is the forecast's, not the first tap's`() {
        watch(model.state)
        repository.gates[twoWeeks] = CompletableDeferred()
        send(HorizonEvent.TakeWeeksOff(2))
        repository.refusal = Outcome.Err(offline)
        send(HorizonEvent.ToggleExtraSession)
        assertEquals(WhatIf(), state.whatIf)
        assertEquals(WhatIf(), state.horizon.value?.whatIf)
        assertFalse(state.loading)
    }

    @Test
    fun `a forecast with fewer days shows its last`() {
        watch(model.state)
        send(HorizonEvent.LookAt(10))
        repository.days = previewHorizon.days.take(3)
        send(HorizonEvent.TakeWeeksOff(2))
        assertEquals(2, state.day?.offsetDays)
    }

    @Test
    fun `a lift opens its page and Done closes the sheet`() {
        watch(model.state)
        send(HorizonEvent.OpenLift(ForecastOf.Lift("barbell-squat", "Barbell Squat")))
        send(HorizonEvent.Done)
        assertEquals(listOf<Route>(Route.HorizonLift("barbell-squat", "Barbell Squat")), navigator.pushed)
        assertEquals(listOf<Route>(Sheet.Horizon), navigator.closed)
    }

    @Test
    fun `a lift is asked for by its key and counts from today`() {
        val lift = HorizonLiftViewModel(previewLiftRoute, LoadLiftForecast(repository), navigator, bus, CLOCK)
        watch(lift.state)
        assertEquals(listOf("barbell-squat"), repository.lifts)
        assertEquals(LocalDate.now(CLOCK), lift.state.value.answer.value?.today)
        lift.onEvent(PageEvent.Back)
        assertEquals(listOf<Route>(previewLiftRoute), navigator.closed)
    }
}
