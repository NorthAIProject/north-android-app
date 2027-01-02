package com.fernandocorreia.khepri.feature.share.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeReading
import com.fernandocorreia.khepri.core.ui.capture.CaptureUiState
import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ShareScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val page =
        ShareUiState(
            SharedItem("https://example.com/squat", "How to squat", "Keep the whole foot on the floor."),
            SessionOutlook.SignedIn,
            title = "How to squat",
            why = "My knee",
        )
    private val sentence =
        page.copy(item = SharedItem(null, "", "drank 500 ml, slept 7 hours"), title = "Shared note", why = "")
    private var state by mutableStateOf(page)
    private val events = mutableListOf<ShareEvent>()
    private var opened = 0

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background) {
            ShareContent(state, onEvent = { events += it }, onClose = {}, onReviewSharing = { opened++ }, onRetry = {})
        }
    }

    private fun tap(tag: String) =
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)

    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Test
    fun `a page`() {
        show()
        everyVariant("page")
        tap("share-knowledge")
        tap("share-inbox")
        val why = "Why it matters: My knee"
        assertEquals(
            listOf<ShareEvent>(ShareEvent.Save(ShareTo.Knowledge, why), ShareEvent.Save(ShareTo.Inbox, why)),
            events,
        )
    }

    @Test
    fun `a short text, being saved, and not saved`() {
        state = sentence
        show()
        shots.capture("text")
        tap("share-log")
        assertEquals(listOf<ShareEvent>(ShareEvent.LogInstead), events)
        state = sentence.copy(saving = ShareTo.Knowledge)
        shots.capture("text_saving")
        state = sentence.copy(error = AppError.Network(interrupted = false))
        shots.capture("text_failed")
    }

    @Test
    fun `logging it instead`() {
        val reading = FakeReading(listOf(CaptureItem("water", "drank 500 ml")))
        state = sentence.copy(capture = CaptureUiState("drank 500 ml", reading, chosen = setOf(0)))
        show()
        everyVariant("log")
        state =
            sentence.copy(
                capture =
                    CaptureUiState(
                        "drank 500 ml",
                        error = AppError.Refused("ai_consent_required", "Allow AI data sharing first."),
                    )
            )
        shots.capture("log_consent")
        tap("share-consent")
        assertEquals(1, opened)
    }

    @Test
    fun `nothing to fill in`() {
        state = ShareUiState()
        show()
        shots.capture("reading")
        state = page.copy(outlook = SessionOutlook.Reading, isSlow = true)
        shots.capture("reading_slow")
        state = page.copy(outlook = SessionOutlook.SignedOut)
        shots.capture("signed_out")
        state = page.copy(outlook = SessionOutlook.Unavailable)
        shots.capture("unavailable")
        state = page.copy(item = SharedItem(null, "", ""))
        shots.capture("nothing")
    }

    @Test
    fun `how it ended`() {
        state = page.copy(end = ShareEnd.Saved(ShareTo.Knowledge))
        show()
        everyVariant("saved")
        state = page.copy(end = ShareEnd.Logged(count = 2, failed = 1))
        shots.capture("logged_in_part")
    }
}
