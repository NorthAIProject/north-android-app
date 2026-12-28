package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ThreadScreenScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<ThreadEvent>()
    private var screen by mutableStateOf(ThreadUiState())
    private var chrome by mutableStateOf(ThreadChrome())
    private var attachTaps = 0

    private val question = DisplayMessage("u1", Role.User, "How do I do a push-up?")
    private val answer =
        DisplayMessage(
            "c1",
            Role.Coach,
            "Hands under your **shoulders**, body in one *straight* line. " +
                "Lower until your chest is a fist from the floor.",
            exercises = listOf("push-up"),
            helpful = true,
        )
    private val talked =
        ThreadUiState(
            phase = ThreadPhase.Ready,
            messages = listOf(question, answer),
            exercises =
                mapOf(
                    "push-up" to
                        ExerciseCard.Found(
                            ExerciseDetail("push-up", "Push-Up", listOf("chest"), listOf("triceps", "shoulders"))
                        )
                ),
        )
    private val approval = ToolApproval("c2", listOf(ApprovalCall("update_plan", "Move Thursday's run to Friday")))

    private fun show() {
        shots.show {
            ThreadContent(
                screen,
                chrome,
                onChrome = { chrome = it },
                onEvent = { events += it },
                onBack = {},
                onExercise = {},
                onAttach = { attachTaps++ },
            )
        }
    }

    @Test
    fun `a conversation in both appearances, large text and Portuguese`() {
        screen = talked
        show()
        shots.capture("thread_content")
        shots.appearance = Appearance.Dark
        shots.capture("thread_content_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("thread_content_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("thread_content_pt_pt")
    }

    @Test
    fun `loading, empty, failed and ended`() {
        compose.mainClock.autoAdvance = false
        screen = ThreadUiState(phase = ThreadPhase.Loading)
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("thread_loading")
        compose.mainClock.autoAdvance = true
        screen = ThreadUiState(phase = ThreadPhase.Ready)
        shots.capture("thread_empty")
        screen = ThreadUiState(phase = ThreadPhase.Failed(AppError.Network(interrupted = false)))
        shots.capture("thread_failed")
        screen = talked.copy(ended = true)
        shots.capture("thread_ended")
    }

    @Test
    fun `a streaming reply, an approval, a lost reply's note and a file that cannot go`() {
        compose.mainClock.autoAdvance = false
        screen =
            talked.copy(
                phase = ThreadPhase.Replying,
                messages =
                    talked.messages +
                        DisplayMessage("c9", Role.Coach, "Start in a high", streaming = true, stored = false),
            )
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("thread_streaming")
        compose.mainClock.autoAdvance = true
        screen = talked.copy(pendingApproval = approval)
        shots.capture("thread_approval")
        screen = talked.copy(replyNote = true)
        shots.capture("thread_note")
        screen = talked.copy(composer = "What about this?", attachmentError = AttachmentProblem.TooLarge)
        shots.capture("thread_attachment_error")
    }

    @Test
    fun `a plate waits for its answer and leaves the composer free`() {
        screen =
            talked.copy(
                pendingApproval =
                    ToolApproval("c3", listOf(ApprovalCall("log_meal_estimate", "Add Salmon bowl", previewMeal))),
                composer = "The rice was 200 g",
            )
        show()
        compose.onNodeWithTag("send").assertIsEnabled()
        shots.capture("thread_meal")
        shots.appearance = Appearance.Dark
        shots.capture("thread_meal_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("thread_meal_2x_pt_pt")
    }

    @Test
    fun `send while ready, stop while replying`() {
        screen = talked.copy(composer = "And for the legs?")
        show()
        compose.onNodeWithTag("send").assertIsEnabled().performClick()
        screen = talked.copy(phase = ThreadPhase.Replying)
        compose.onNodeWithTag("stop").performClick()
        compose.onNodeWithTag("composer").performTextInput("x")
        assertEquals(
            listOf(ThreadEvent.Send, ThreadEvent.Stop, ThreadEvent.ComposerChanged("x")),
            events,
        )
    }

    @Test
    fun `nothing sends without words or a file, or while a file is on its way`() {
        screen = talked
        show()
        compose.onNodeWithTag("send").assertIsNotEnabled()
        screen = talked.copy(composer = "Look", uploadingName = "photo.jpg")
        compose.onNodeWithTag("send").assertIsNotEnabled()
        screen = talked.copy(attachment = Attachment("m1", true, "image/jpeg", "photo.jpg"))
        compose.onNodeWithTag("send").assertIsEnabled()
    }

    @Test
    fun `Allow and Not Now answer, and wait while deciding`() {
        screen = talked.copy(pendingApproval = approval)
        show()
        compose.onNodeWithTag("approval-allow").performClick()
        compose.onNodeWithTag("approval-not-now").performClick()
        screen = talked.copy(pendingApproval = approval, deciding = true)
        compose.onNodeWithTag("approval-allow").assertIsNotEnabled()
        compose.onNodeWithTag("approval-not-now").assertIsNotEnabled()
        assertEquals(listOf(ThreadEvent.Decide(true), ThreadEvent.Decide(false)), events)
    }

    @Test
    fun `the thumbs rate the reply, the paperclip asks where from, and a pending file can go`() {
        screen = talked.copy(attachment = Attachment("m1", false, "application/pdf", "dieta.pdf"))
        show()
        compose.onNodeWithTag("rate-helpful").performClick()
        compose.onNodeWithTag("rate-not-helpful").performClick()
        compose.onNodeWithTag("attach").performClick()
        compose.onNodeWithTag("attachment-remove").performClick()
        assertEquals(
            listOf(ThreadEvent.Rate("c1", true), ThreadEvent.Rate("c1", false), ThreadEvent.RemoveAttachment),
            events,
        )
        assertEquals(1, attachTaps)
    }

    @Test
    fun `the attach sheet offers the camera, photos and files`() {
        val picked = mutableListOf<AttachSource>()
        shots.show { AttachChoices(onPick = { picked += it }, hasCamera = true) }
        shots.capture("thread_attach_choices")
        compose.onNodeWithTag("attach-camera").performClick()
        compose.onNodeWithTag("attach-photos").performClick()
        compose.onNodeWithTag("attach-files").performClick()
        assertEquals(listOf(AttachSource.Camera, AttachSource.Photos, AttachSource.Files), picked)
    }

    @Test
    fun `a stored page whose load failed says how old it is`() {
        val fetchedAt = java.time.Instant.parse("2026-12-13T09:05:00Z")
        screen =
            talked.copy(
                stale =
                    Staleness(
                        offline = true,
                        fetchedAt,
                        java.time.LocalDate.of(2026, 12, 13),
                        java.time.ZoneOffset.UTC,
                    )
            )
        show()
        shots.capture("thread_stale")
        compose.onNodeWithText("Offline, showing 9:05", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a pull to refresh spins while it waits`() {
        compose.mainClock.autoAdvance = false
        screen = talked.copy(refreshing = true)
        show()
        compose.mainClock.advanceTimeBy(500)
        shots.capture("thread_refreshing")
    }

    @Test
    fun `the header listens while the composer has focus`() {
        screen = talked
        show()
        compose.onNodeWithTag("composer").performClick()
        compose.onNodeWithTag("coach-header").assertContentDescriptionContains("is listening", substring = true)
        assertTrue(chrome.composing)
    }

    @Test
    fun `a cached approval cannot be answered while the thread loads`() {
        screen = talked.copy(phase = ThreadPhase.Loading, pendingApproval = approval)
        show()
        compose.onNodeWithTag("approval-allow").assertIsNotEnabled()
        compose.onNodeWithTag("approval-not-now").assertIsNotEnabled()
    }

    @Test
    fun `an error under a long thread comes into view`() {
        val long =
            (1..12).map {
                DisplayMessage(
                    "m$it",
                    if (it % 2 == 0) Role.Coach else Role.User,
                    "Message $it, long enough to take a line or two of the screen.",
                )
            }
        screen = talked.copy(messages = long)
        show()
        screen = screen.copy(replyError = ReplyProblem.Said("The coach could not answer."))
        compose.waitForIdle()
        compose.onNodeWithTag("reply-error").assertIsDisplayed()
        screen = screen.copy(replyError = null, replyNote = true)
        compose.waitForIdle()
        compose.onNodeWithText("pull to refresh", substring = true).assertIsDisplayed()
    }
}
