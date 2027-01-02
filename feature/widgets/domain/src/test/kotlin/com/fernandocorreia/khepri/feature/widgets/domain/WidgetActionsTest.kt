package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.QuickCheckInEnd
import com.fernandocorreia.khepri.core.common.QuickCheckInSource
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.model.QuickChoice
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.domain.model.nextMidnight
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.FileCheckIn
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LapseShown
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LetGoOfMood
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LogGlass
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.PickMood
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetFaces
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetActionsTest {
    private val now = Instant.parse("2026-09-23T09:00:00Z")
    private val clock = TestClock(now, ZoneOffset.UTC)
    private val session = FakeSession()
    private val taps = WidgetTaps { session }
    private val widgets = FakeWidgets(glance())
    private val day = FakeDay()
    private val checkIns = FakeCheckIns(Outcome.Ok(QuickCheckInEnd(isNew = true, streak = 7)))
    private val logGlass = LogGlass(day, widgets, taps)
    private val pick = PickMood(widgets, taps, clock)
    private val file = FileCheckIn(checkIns, widgets, taps, clock)
    private val letGo = LetGoOfMood(widgets, taps)

    private val water
        get() = widgets.glance.value?.day?.waterMl

    @Test
    fun `a glass is logged once and shown at once`() = runTest {
        logGlass()
        assertEquals(listOf(250), day.logged)
        assertEquals(1500, water)
        assertEquals(TapState.Idle, taps.state.value)
    }

    @Test
    fun `a tap while one is being saved does nothing`() = runTest {
        val gate = CompletableDeferred<Unit>().also { day.gate = it }
        val first = launch { logGlass() }
        runCurrent()
        assertEquals(TapState.Saving, taps.state.value)
        logGlass()
        pick(QuickChoice.High)
        gate.complete(Unit)
        first.join()
        assertEquals(listOf(250), day.logged)
        assertNull(widgets.mood.value)
        logGlass()
        assertEquals(1750, water)
    }

    @Test
    fun `a glass that did not save says so, and is not tried again`() = runTest {
        day.answer = OFFLINE
        logGlass()
        assertEquals(listOf(250), day.logged)
        assertEquals(1250, water)
        assertEquals(TapState.GlassNotSaved, taps.state.value)
    }

    @Test
    fun `a save nobody answers gives the buttons back`() = runTest {
        day.gate = CompletableDeferred()
        logGlass()
        assertEquals(20_000, currentTime)
        assertEquals(TapState.GlassNotSaved, taps.state.value)
        day.gate = null
        logGlass()
        assertEquals(TapState.Idle, taps.state.value)
    }

    @Test
    fun `a tap that started the process waits for the session`() = runTest {
        session.outlook.value = SessionOutlook.Reading
        val tap = launch { logGlass() }
        runCurrent()
        assertEquals(emptyList<Int>(), day.logged)
        session.outlook.value = SessionOutlook.SignedIn
        tap.join()
        assertEquals(listOf(250), day.logged)
    }

    @Test
    fun `a session that cannot be read saves nothing and says so, and no session is not a failure`() = runTest {
        session.outlook.value = SessionOutlook.Reading
        logGlass()
        assertEquals(TapState.GlassNotSaved, taps.state.value)
        session.outlook.value = SessionOutlook.Unavailable
        logGlass()
        assertEquals(TapState.GlassNotSaved, taps.state.value)
        session.outlook.value = SessionOutlook.SignedOut
        logGlass()
        assertEquals(TapState.Idle, taps.state.value)
        session.outlook.value = SessionOutlook.SignedIn
        day.answer = Outcome.Err(AppError.SignedOut)
        logGlass()
        assertEquals(TapState.Idle, taps.state.value)
        assertEquals(1, day.logged.size)
    }

    @Test
    fun `signing out forgets what became of the last tap`() = runTest {
        taps.save(TapState.GlassNotSaved) { OFFLINE }
        taps.afterLogout(SignOutReason.Explicit)
        assertEquals(TapState.Idle, taps.state.value)
    }

    @Test
    fun `two taps file a mood and an energy from the widget`() = runTest {
        assertEquals(now + Duration.ofMinutes(10), pick(QuickChoice.High))
        file(QuickChoice.Low)
        assertEquals(listOf(Triple(4, 2, QuickCheckInSource.Widget)), checkIns.filed)
        assertNull(widgets.mood.value)
        assertEquals(true, widgets.glance.value?.day?.isCheckedIn)
        assertEquals(7, widgets.glance.value?.day?.streak)
    }

    @Test
    fun `a mood that lapsed files nothing and is asked for again`() = runTest {
        pick(QuickChoice.High)
        clock.now = now + Duration.ofMinutes(10)
        file(QuickChoice.Low)
        assertEquals(0, checkIns.filed.size)
        assertNull(widgets.mood.value)
        assertEquals(TapState.Idle, taps.state.value)
    }

    @Test
    fun `a check-in that did not save keeps its mood`() = runTest {
        checkIns.answer = OFFLINE
        pick(QuickChoice.Middle)
        file(QuickChoice.Middle)
        assertEquals(HeldMood(3, now), widgets.mood.value)
        assertEquals(TapState.CheckInNotSaved, taps.state.value)
        assertEquals(false, widgets.glance.value?.day?.isCheckedIn)
    }

    @Test
    fun `a mood can be taken back`() = runTest {
        pick(QuickChoice.Middle)
        letGo()
        assertNull(widgets.mood.value)
    }

    @Test
    fun `a mood goes when it lapses and no sooner, and the day when it is over`() = runTest {
        val lapse = LapseShown(widgets, RefreshGlance(day, FakeTraining(), widgets, taps, clock), clock)
        pick(QuickChoice.Middle)
        assertEquals(false, lapse())
        assertEquals(HeldMood(3, now), widgets.mood.value)
        clock.now = now + Duration.ofMinutes(10)
        assertEquals(false, lapse())
        assertNull(widgets.mood.value)
        assertEquals(glance(), widgets.glance.value)
        clock.now = now.nextMidnight(ZoneOffset.UTC)
        assertEquals(true, lapse())
        assertNull(widgets.glance.value)
    }

    @Test
    fun `a widget still being drawn lets go of the day at midnight, and of what became of the last tap`() = runTest {
        val shown = mutableListOf<WidgetFace?>()
        day.answer = OFFLINE
        logGlass()
        backgroundScope.launch { WidgetFaces(session, widgets, taps, clock).observe().collect { shown += it } }
        runCurrent()
        clock.now = now.nextMidnight(ZoneOffset.UTC)
        LapseShown(widgets, RefreshGlance(day, FakeTraining(), widgets, taps, clock), clock)()
        runCurrent()
        assertEquals(listOf(WidgetFace.Day(glance(), tap = TapState.GlassNotSaved), WidgetFace.Unreachable), shown)
    }

    @Test
    fun `a mood that was not held has nothing to lapse`() = runTest {
        session.outlook.value = SessionOutlook.SignedOut
        assertNull(pick(QuickChoice.Middle))
    }
}
