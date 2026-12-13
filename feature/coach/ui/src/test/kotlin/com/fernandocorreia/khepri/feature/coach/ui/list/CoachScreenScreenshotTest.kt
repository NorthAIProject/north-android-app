package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.ui.components.Staleness
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CoachScreenScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<CoachEvent>()
    private var reviews = 0
    private val now = Instant.parse("2026-12-13T10:00:00Z")

    private fun row(id: String, title: String, ago: Duration, kind: ConversationKind = ConversationKind.Chat) =
        ConversationSummary(id, title, kind, ended = false, updatedAt = now - ago)

    private val listed =
        CoachUiState(
            conversations =
                Loadable.Content(
                    listOf(
                        row("a", "Push-up form", Duration.ofMinutes(5)),
                        row("b", "How the week went", Duration.ofHours(26), ConversationKind.Reflection),
                        row(
                            "c",
                            "Can I swap Thursday's long run for a bike ride when my knee hurts?",
                            Duration.ofDays(9),
                        ),
                    )
                ),
            now = now,
        )
    private var screen by mutableStateOf(listed)

    private fun show() {
        shots.show {
            CoachContent(
                screen,
                newMenu = false,
                onNewMenu = {},
                onEvent = { events += it },
                onReviewSharing = { reviews++ },
                onTop = {},
            )
        }
    }

    private fun captureAll(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("${name}_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
        shots.language = "en"
    }

    @Test
    fun `conversations in both appearances, large text and Portuguese`() {
        show()
        captureAll("coach_list")
        screen =
            listed.copy(
                stale =
                    Staleness(true, Instant.parse("2026-12-13T09:05:00Z"), LocalDate.of(2026, 12, 13), ZoneOffset.UTC)
            )
        shots.capture("coach_stale")
    }

    @Test
    fun `a deleted conversation can be brought back for a while`() {
        show()
        compose.mainClock.autoAdvance = false
        fun snackbar(name: String) {
            // Said in the language of the moment it comes up.
            for (undoable in listOf(null, "b")) {
                compose.runOnIdle { screen = listed.copy(undoable = undoable) }
                compose.waitForIdle()
                compose.mainClock.advanceTimeBy(SNACKBAR_MS)
            }
            compose.onNodeWithTag("coach-undo").assertIsDisplayed()
            shots.capture(name)
        }
        snackbar("coach_undo")
        shots.appearance = Appearance.Dark
        snackbar("coach_undo_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        snackbar("coach_undo_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        snackbar("coach_undo_pt_pt")
        shots.language = "en"
        snackbar("coach_undo")
        compose.onNodeWithText("Undo").performClick()
        compose.mainClock.advanceTimeBy(SNACKBAR_MS)
        assertEquals(listOf<CoachEvent>(CoachEvent.UndoDelete("b")), events)
    }

    @Test
    fun `nothing yet, and a conversation to start`() {
        screen = CoachUiState(conversations = Loadable.Content(emptyList()), now = now)
        show()
        captureAll("coach_empty")
        compose.onNodeWithTag("start-conversation").performClick()
        assertEquals(listOf<CoachEvent>(CoachEvent.New(reflection = false)), events)
    }

    @Test
    fun `a conversation on its way says so, and cannot be asked for twice`() {
        compose.mainClock.autoAdvance = false
        screen = CoachUiState(conversations = Loadable.Content(emptyList()), now = now, starting = true)
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("coach_starting")
        compose.onNodeWithTag("start-conversation").assertIsNotEnabled()
    }

    @Test
    fun `loading, then failed with a way to try again`() {
        compose.mainClock.autoAdvance = false
        screen = CoachUiState(now = now)
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("coach_loading")
        compose.mainClock.autoAdvance = true
        screen = CoachUiState(conversations = Loadable.Failed(AppError.Network(interrupted = false)), now = now)
        captureAll("coach_failed")
        compose.onNodeWithText("Try Again").performClick()
        assertEquals(listOf<CoachEvent>(CoachEvent.Refresh), events)
    }

    @Test
    fun `AI turned off offers the way back and no new chat`() {
        screen = listed.copy(aiOff = true)
        show()
        captureAll("coach_ai_off")
        compose.onNodeWithTag("ai-off-review").performClick()
        assertEquals(1, reviews)
        compose.onAllNodesWithTag("new-conversation").assertCountEquals(0)
        compose.onAllNodesWithTag("conversation-row").assertCountEquals(0)
    }

    @Test
    fun `a row opens on a tap, and goes by a swipe to the start or TalkBack's Delete`() {
        show()
        val first = compose.onAllNodesWithTag("conversation-row").onFirst()
        first.performClick()
        assertEquals(listOf<CoachEvent>(CoachEvent.Open("a")), events)
        events.clear()
        first.performTouchInput { swipeRight() }
        compose.waitForIdle()
        // A slow drag short of half the row springs back.
        first.performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.5f, durationMillis = 3_000) }
        compose.waitForIdle()
        assertEquals(emptyList<CoachEvent>(), events)
        val actions = first.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.single().action() }
        first.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf<CoachEvent>(CoachEvent.Delete("a"), CoachEvent.Delete("a")), events)
    }

    @Test
    fun `a conversation that could not be started says why in a dialog`() {
        screen = listed.copy(problem = AppError.Network(interrupted = false))
        show()
        shots.captureScreen("coach_unavailable")
        compose.onNodeWithText("OK").performClick()
        assertEquals(listOf<CoachEvent>(CoachEvent.DismissProblem), events)
    }

    private companion object {
        /** A snackbar's way in or out. */
        const val SNACKBAR_MS = 500L
    }
}
