package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The real sheet is a second window: these find it by tag and drive its buttons. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MyDaySectionTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<TodayEvent>()
    private var shown by mutableStateOf<Day>(day())
    private var open by mutableStateOf<DayCardKind?>(null)

    private fun show() = shots.show {
        MyDaySection(Loadable.Content(shown), open, ActionState.Idle, onEvent = { events += it })
    }

    @Test
    fun `a card opens its sheet, and the fast sheet starts a preset`() {
        show()
        compose.onNodeWithTag("day-card-fast").performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.OpenCard(DayCardKind.Fast)), events)
        open = DayCardKind.Fast
        compose.onNodeWithTag("day-sheet-fast").assertExists()
        compose.onNodeWithTag("fast-start-16").performScrollTo().performClick()
        compose.onNodeWithTag("day-sheet-done").performClick()
        assertEquals(TodayEvent.StartFast(16), events[1])
        assertEquals(TodayEvent.CloseCard, events[2])
    }

    @Test
    fun `a running fast offers its end, and a past day offers neither`() {
        shown = fullDay()
        open = DayCardKind.Fast
        show()
        compose.onNodeWithTag("fast-stop").performClick()
        compose.onNodeWithTag("fast-start-16").assertDoesNotExist()
        assertEquals(listOf<TodayEvent>(TodayEvent.StopFast), events)
        shown = fullDay(TODAY.minusDays(1))
        compose.onNodeWithTag("fast-stop").assertDoesNotExist()
        compose.onNodeWithTag("fast-start-16").assertDoesNotExist()
    }

    @Test
    fun `the streak sheet's check in opens the check-in`() {
        open = DayCardKind.Streak
        show()
        compose.onNodeWithTag("day-sheet-check-in").performScrollTo().performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.OpenCheckIn), events)
    }

    @Test
    fun `the vitals strip hides when no vital came, and shows with one`() {
        show()
        compose.onNodeWithTag("vitals-strip").assertDoesNotExist()
        shown = fullDay()
        compose.onNodeWithTag("vitals-strip").assertExists()
    }
}
