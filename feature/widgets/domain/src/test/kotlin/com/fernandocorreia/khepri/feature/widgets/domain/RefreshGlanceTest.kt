package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RefreshGlanceTest {
    private val numbers = DayNumbers(7, true, 1500, 2500)
    private val done = GlanceSession.Done("Upper A", null)
    private val day = FakeDay(Outcome.Ok(numbers))
    private val training = FakeTraining(Outcome.Ok(done))
    private val widgets = FakeWidgets()
    private val taps = WidgetTaps { FakeSession() }
    // Already the 24th in UTC.
    private val clock = TestClock(Instant.parse("2026-09-24T02:00:00Z"), ZoneId.of("America/New_York"))
    private val refresh = RefreshGlance(day, training, widgets, taps, clock)

    @Test
    fun `the day and the session are kept as the account's today`() = runTest {
        assertEquals(Outcome.Ok(Unit), refresh())
        assertEquals(Glance(TODAY, numbers, done), widgets.glance.value)
    }

    @Test
    fun `without the day nothing is changed`() = runTest {
        widgets.glance.value = glance()
        day.numbers = OFFLINE
        assertEquals(OFFLINE, refresh())
        assertEquals(glance(), widgets.glance.value)
    }

    @Test
    fun `a session that did not come is today's last one, never none`() = runTest {
        widgets.glance.value = glance().copy(session = done)
        training.session = OFFLINE
        assertEquals(Outcome.Ok(Unit), refresh())
        assertEquals(Glance(TODAY, numbers, done), widgets.glance.value)
    }

    @Test
    fun `without the training the day is shown all the same, and a later answer fills it in`() = runTest {
        widgets.glance.value = glance(TODAY.minusDays(1)).copy(session = done)
        training.session = OFFLINE
        assertEquals(Outcome.Ok(Unit), refresh())
        assertEquals(Glance(TODAY, numbers, null, isSessionKnown = false), widgets.glance.value)
        refresh()
        assertEquals(false, widgets.glance.value?.isSessionKnown)
        training.session = Outcome.Ok(null)
        refresh()
        assertEquals(Glance(TODAY, numbers, null), widgets.glance.value)
    }

    @Test
    fun `a widget just placed reads once, and one that has today does not`() = runTest {
        widgets.glance.value = glance(TODAY.minusDays(1))
        refresh.ifNothingOfToday()
        assertEquals(numbers, widgets.glance.value?.day)
        widgets.glance.value = glance()
        refresh.ifNothingOfToday()
        assertEquals(glance(), widgets.glance.value)
    }

    @Test
    fun `numbers read again take away that the last tap did not save`() = runTest {
        taps.save(TapState.GlassNotSaved) { OFFLINE }
        day.numbers = OFFLINE
        refresh()
        assertEquals(TapState.GlassNotSaved, taps.state.value)
        day.numbers = Outcome.Ok(numbers)
        widgets.full = true
        assertEquals(Outcome.Err(AppError.Storage), refresh())
        assertEquals(TapState.GlassNotSaved, taps.state.value)
        widgets.full = false
        refresh()
        assertEquals(TapState.Idle, taps.state.value)
    }
}
