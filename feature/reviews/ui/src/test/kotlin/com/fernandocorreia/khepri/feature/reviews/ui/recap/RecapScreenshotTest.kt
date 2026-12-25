package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.ui.everyVariant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h960dp-xhdpi")
class RecapScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var state by mutableStateOf(previewRecapState)
    private var shared = 0

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            RecapContent(state, onEvent = {}, onShare = { shared++ })
        }
    }

    @Test
    fun `a week and a month`() {
        show()
        shots.everyVariant("recap_week")
        state =
            RecapUiState(
                RecapRange.Month,
                PageState(Loadable.Content(previewMonth)),
                mapOf(RecapRange.Month to RecapPost.Posted),
            )
        shots.everyVariant("recap_month")
    }

    @Test
    fun `waiting, failed, and a post that was refused or that nobody sees`() {
        show()
        state = RecapUiState()
        shots.capture("recap_loading")
        state = RecapUiState(page = PageState(Loadable.Failed(offline)))
        shots.capture("recap_failed")
        state = previewRecapState.copy(posts = mapOf(RecapRange.Week to RecapPost.Failed(offline)))
        shots.capture("recap_refused")
        state =
            previewRecapState.copy(posts = mapOf(RecapRange.Week to RecapPost.Hidden), asking = setOf(RecapRange.Week))
        shots.captureScreen("recap_asking")
    }

    @Test
    fun `the ways to share`() {
        show()
        // A touch would leave its ripple in the picture.
        compose.onNodeWithTag("recap-share").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("recap_share_menu")
        compose.onNodeWithTag("recap-share-out").performClick()
        compose.waitForIdle()
        assertEquals(1, shared)
        compose.onNodeWithTag("recap-share-out").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h450dp-xhdpi")
    fun `the picture, for a week and a month and in Portuguese`() {
        var range by mutableStateOf(RecapRange.Week)
        shots.show { RecapShareCard(if (range == RecapRange.Week) previewRecap else previewMonth, range) }
        shots.capture("recap_card_week")
        range = RecapRange.Month
        shots.language = "pt-PT"
        shots.capture("recap_card_month_pt_pt")
    }
}
