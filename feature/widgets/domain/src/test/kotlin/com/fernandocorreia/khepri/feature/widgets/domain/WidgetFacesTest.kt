package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetFaces
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WidgetFacesTest {
    private val session = FakeSession()
    private val widgets = FakeWidgets(glance())
    private val taps = WidgetTaps { session }
    private val clock = TestClock(Instant.parse("2026-09-23T14:00:00Z"), ZoneId.of("Asia/Tokyo"))
    private val faces = WidgetFaces(session, widgets, taps, clock)

    private suspend fun face() = faces.observe().first()

    @Test
    fun `only nobody signed in is asked to sign in`() = runTest {
        session.outlook.value = SessionOutlook.Reading
        assertNull(face())
        session.outlook.value = SessionOutlook.Unavailable
        assertEquals(WidgetFace.Day(glance()), face())
        widgets.glance.value = null
        assertEquals(WidgetFace.Unreachable, face())
        session.outlook.value = SessionOutlook.SignedOut
        assertEquals(WidgetFace.SignIn, face())
        session.outlook.value = SessionOutlook.Onboarding
        assertEquals(WidgetFace.SignIn, face())
    }

    @Test
    fun `yesterday's numbers are not shown, by the account's midnight`() = runTest {
        assertEquals(WidgetFace.Day(glance()), face())
        clock.now = Instant.parse("2026-09-23T15:00:00Z")
        assertEquals(WidgetFace.Unreachable, face())
    }

    @Test
    fun `a mood is shown while it is held`() = runTest {
        widgets.mood.value = HeldMood(4, clock.now)
        assertEquals(WidgetFace.Day(glance(), mood = 4), face())
        clock.now += Duration.ofMinutes(10)
        assertEquals(WidgetFace.Day(glance()), face())
    }

    @Test
    fun `a tap that did not save is said`() = runTest {
        taps.save(TapState.GlassNotSaved) { OFFLINE }
        assertEquals(WidgetFace.Day(glance(), tap = TapState.GlassNotSaved), face())
    }
}
