package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    private var sheet by mutableStateOf(DaySheet(zone = ZoneOffset.UTC))

    private fun show() = shots.show { MyDaySection(Loadable.Content(shown), sheet, onEvent = { events += it }) }

    @Test
    fun `a card opens its sheet, and the fast sheet starts a preset`() {
        show()
        compose.onNodeWithTag("day-card-fast").performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.OpenCard(DayCardKind.Fast)), events)
        sheet = sheet.copy(openCard = DayCardKind.Fast)
        compose.onNodeWithTag("day-sheet-fast").assertExists()
        compose.onNodeWithTag("fast-start-16").performScrollTo().performClick()
        compose.onNodeWithTag("day-sheet-done").performClick()
        assertEquals(TodayEvent.StartFast(16), events[1])
        assertEquals(TodayEvent.CloseCard, events[2])
    }

    @Test
    fun `a running fast offers its end, and a past day offers the presets`() {
        shown = fullDay()
        sheet = sheet.copy(openCard = DayCardKind.Fast)
        show()
        compose.onNodeWithTag("fast-stop").performClick()
        compose.onNodeWithTag("fast-start-16").assertDoesNotExist()
        assertEquals(listOf<TodayEvent>(TodayEvent.StopFast), events)
        shown = fullDay(TODAY.minusDays(1))
        compose.onNodeWithTag("fast-stop").assertDoesNotExist()
        compose.onNodeWithTag("fast-start-16").assertExists()
    }

    @Test
    fun `while a write runs every fast button is off`() {
        sheet = sheet.copy(openCard = DayCardKind.Fast, fastAction = ActionState.Running, startingHours = 16)
        show()
        FAST_PRESETS.forEach { compose.onNodeWithTag("fast-start-$it").performScrollTo().assertIsNotEnabled() }
        shown = fullDay()
        sheet = sheet.copy(startingHours = null)
        compose.onNodeWithTag("fast-stop").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("fast-error").assertDoesNotExist()
    }

    @Test
    fun `a failed write says why inside the fast sheet, with the buttons back on`() {
        val offline = AppError.Network(interrupted = false)
        sheet = sheet.copy(openCard = DayCardKind.Fast, fastAction = ActionState.Failed(offline))
        show()
        compose.onNodeWithTag("fast-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("fast-start-16").assertIsEnabled()
    }

    @Test
    fun `the streak sheet's check in opens the check-in`() {
        sheet = sheet.copy(openCard = DayCardKind.Streak)
        show()
        compose.onNodeWithTag("day-sheet-check-in").performScrollTo().performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.OpenCheckIn), events)
    }

    @Test
    fun `a sheet closed by state slides away before it leaves, and one reopened as it slides comes back up`() {
        sheet = sheet.copy(openCard = DayCardKind.Streak)
        show()
        val shownTop = checkNotNull(streakSheetTop())
        compose.mainClock.autoAdvance = false
        sheet = sheet.copy(openCard = null)
        val tops = generateSequence { compose.mainClock.advanceTimeByFrame() }.take(MAX_FRAMES).map { streakSheetTop() }
        val sliding = tops.takeWhile { it != null }.filterNotNull().toList()
        assertTrue("the sheet slides down frame by frame: $sliding", sliding.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(
            "the sheet slides down frame by frame: $sliding",
            sliding.filter { it > shownTop }.distinct().size >= 3,
        )
        assertEquals(null, streakSheetTop())
        sheet = sheet.copy(openCard = DayCardKind.Streak)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        sheet = sheet.copy(openCard = null)
        val slid = generateSequence {
            compose.mainClock.advanceTimeByFrame()
        }
            .take(MAX_FRAMES)
            .map { streakSheetTop() }
            .first { it == null || it > shownTop }
        assertTrue("still on screen, part way down: $slid", slid != null)
        sheet = sheet.copy(openCard = DayCardKind.Streak)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(shownTop, streakSheetTop())
        assertTrue(events.isEmpty())
    }

    private fun streakSheetTop(): Float? =
        compose.onAllNodes(hasTestTag("day-sheet-streak")).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y

    @Test
    fun `the vitals strip always shows, with the streak until a milestone takes its place`() {
        show()
        compose.onNodeWithTag("vitals-strip").assertExists()
        strip("Streak").assertExists()
        shown = fullDay()
        strip("Dentist").assertExists()
        strip("Streak").assertDoesNotExist()
    }

    private fun strip(label: String) =
        compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("vitals-strip")), useUnmergedTree = true)

    @Test
    fun `a tracked night draws its hypnogram and stages, and a manual log neither`() {
        shown = fullDay()
        sheet = sheet.copy(openCard = DayCardKind.Sleep)
        show()
        compose.onNodeWithTag("sleep-hypnogram").assertExists()
        compose.onNodeWithText("REM", useUnmergedTree = true).assertExists()
        shown = fullDay().let { it.copy(sleep = it.sleep?.copy(stages = emptyMap(), blocks = emptyList())) }
        compose.onNodeWithTag("sleep-hypnogram").assertDoesNotExist()
        compose.onNodeWithText("REM", useUnmergedTree = true).assertDoesNotExist()
    }
}

private const val MAX_FRAMES = 120
