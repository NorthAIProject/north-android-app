package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.TodayGoal
import com.fernandocorreia.khepri.feature.today.ui.OFFLINE
import com.fernandocorreia.khepri.feature.today.ui.activeGoals
import com.fernandocorreia.khepri.feature.today.ui.components.GoalsCard
import com.fernandocorreia.khepri.feature.today.ui.firstWeek
import com.fernandocorreia.khepri.feature.today.ui.lighterOffer
import com.fernandocorreia.khepri.feature.today.ui.lowRecovery
import com.fernandocorreia.khepri.feature.today.ui.missedSession
import com.fernandocorreia.khepri.feature.today.ui.someNews
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TodayCardsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var cards by mutableStateOf(CardsState())
    private var goals by mutableStateOf<List<TodayGoal>?>(null)
    private val events = mutableListOf<TodayEvent>()

    private fun show() = shots.show {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FirstWeekPart(cards) { events += it }
            CoachParts(cards) { events += it }
        }
    }

    private fun showReads() = shots.show {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            RecoveryPart(cards)
            goals?.let { GoalsCard(it) }
            NewsPart(cards)
        }
    }

    /** Light, dark, large text and Portuguese. */
    private fun captureAll(name: String) {
        shots.capture("${name}_light")
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.fontScale = 1f
        shots.language = "en"
    }

    @Test
    fun `the first week, from its third day to its review`() {
        cards = CardsState(firstWeek = firstWeek(day = 3, done = setOf(1, 2)))
        show()
        compose.onNode(hasContentDescription("2 of 7 days done")).assertExists()
        captureAll("first_week_day_three")
        cards = CardsState(firstWeek = firstWeek(day = 3, done = setOf(1, 2, 3)))
        shots.capture("first_week_three_for_three")
        cards = CardsState(firstWeek = firstWeek(day = 7, done = setOf(1, 2, 4)))
        shots.capture("first_week_last_day")
        cards = CardsState(firstWeek = firstWeek(day = 9, done = setOf(1, 2, 4)))
        shots.capture("first_week_over")
        compose.onNodeWithTag("first-week-done").assertDoesNotExist()
        cards =
            CardsState(
                firstWeek = firstWeek(),
                sending = setOf(TodayCard.FirstWeek),
                errors = mapOf(TodayCard.FirstWeek to OFFLINE.error),
            )
        compose.onNodeWithTag("first-week-done").assertIsNotEnabled()
        shots.capture("first_week_failed")
        cards = CardsState(firstWeek = firstWeek(day = 7))
        compose.onNodeWithTag("first-week-open-review").performClick()
        compose.onNodeWithTag("first-week-done").performClick()
        assertEquals(listOf(TodayEvent.OpenFirstWeekReview, TodayEvent.MarkFirstWeekDone), events)
        cards = CardsState(firstWeek = firstWeek(status = "none"))
        compose.onNodeWithTag("first-week-card").assertDoesNotExist()
    }

    @Test
    fun `the coach's message, asked and answered`() {
        cards = CardsState(outreach = missedSession)
        show()
        captureAll("outreach_two_answers")
        cards = CardsState(outreach = missedSession.copy(actions = listOf("today", "tomorrow", "let_go")))
        captureAll("outreach_three_answers")
        cards =
            CardsState(
                outreach = missedSession.copy(actions = emptyList(), outcome = "Moved: it's on today."),
                errors = mapOf(TodayCard.Outreach to AppError.Conflict("Already answered.", null)),
            )
        shots.capture("outreach_answered")
        cards = CardsState(outreach = missedSession.copy(actions = listOf("sing")))
        compose.onNodeWithText("sing").assertExists()
        cards = CardsState(outreach = missedSession)
        compose.onNodeWithTag("outreach-let_go").performClick()
        assertEquals(listOf<TodayEvent>(TodayEvent.AnswerOutreach("let_go")), events)
    }

    @Test
    fun `the lighter day, offered and taken`() {
        cards = CardsState(lighterDay = lighterOffer)
        show()
        captureAll("lighter_offer")
        val taken = LighterDay(offered = false, session = null, reason = null, lighter = true, byCoach = true)
        cards = CardsState(lighterDay = taken)
        captureAll("lighter_by_coach")
        cards =
            CardsState(
                lighterDay = taken.copy(byCoach = false),
                errors = mapOf(TodayCard.LighterDay to OFFLINE.error),
            )
        shots.capture("lighter_by_person_failed_undo")
        compose.onNodeWithTag("lighter-undo").performClick()
        cards = CardsState(lighterDay = lighterOffer)
        compose.onNodeWithTag("lighter-take").performClick()
        compose.onNodeWithTag("lighter-keep").performClick()
        assertEquals(listOf(false, true, false).map(TodayEvent::ChooseLighter), events)
        // The plan was kept.
        cards = CardsState(lighterDay = taken.copy(lighter = false))
        compose.onNodeWithTag("lighter-day-card").assertDoesNotExist()
    }

    @Test
    fun `recovery, strained and steady`() {
        cards = CardsState(recovery = lowRecovery)
        showReads()
        captureAll("recovery_strained")
        cards = CardsState(recovery = lowRecovery.copy(points = 82, label = "Recovered", isStrained = false))
        shots.capture("recovery_steady")
        cards = CardsState()
        compose.onNodeWithTag("recovery-card").assertDoesNotExist()
    }

    @Test
    fun `goals, some and none`() {
        goals = activeGoals.map { if (it.id == "g1") it.copy(progress = 40) else it }
        showReads()
        captureAll("goals")
        goals = emptyList()
        shots.capture("goals_none")
    }

    @Test
    fun `the news`() {
        goals = null
        cards = CardsState(news = someNews)
        showReads()
        captureAll("news")
        cards = CardsState()
        compose.onNodeWithTag("news-card").assertDoesNotExist()
    }
}
