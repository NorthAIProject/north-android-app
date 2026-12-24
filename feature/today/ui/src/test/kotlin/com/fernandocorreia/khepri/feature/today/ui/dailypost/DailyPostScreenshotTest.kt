package com.fernandocorreia.khepri.feature.today.ui.dailypost

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DailyPostScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<DailyPostEvent>()
    private val offline = AppError.Network(interrupted = false)
    private var state by mutableStateOf(with(previewPosts))

    private fun with(posts: DailyPosts) = DailyPostUiState(PageState(Loadable.Content(posts)))

    private fun show() = shots.show { DailyPostContent(state, onEvent = { events += it }) }

    private fun tap(tag: String) =
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun `today's post and the ones before, dark, and large in Portuguese`() {
        show()
        shots.capture("daily_post")
        shots.appearance = Appearance.Dark
        shots.capture("daily_post_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.language = "pt-PT"
        shots.capture("daily_post_2x_pt_pt")
    }

    @Test
    fun `none yet, only earlier ones, waiting, failed, and refused kudos`() {
        state = with(DailyPosts(today = null, earlier = emptyList()))
        show()
        shots.capture("daily_post_none")
        state = with(previewPosts.copy(today = null))
        shots.capture("daily_post_only_earlier")
        state = DailyPostUiState()
        shots.capture("daily_post_loading")
        state = DailyPostUiState(PageState(Loadable.Failed(offline)))
        shots.capture("daily_post_failed")
        state = with(previewPosts).copy(refused = "p1" to offline)
        shots.capture("daily_post_refused")
    }

    @Test
    fun `the buttons say what was asked, of the post they are on`() {
        show()
        tap("kudos-p1")
        tap("daily-post-ask-coach")
        tap("kudos-p2")
        val today = checkNotNull(previewPosts.today)
        assertEquals(
            listOf(
                DailyPostEvent.Kudos(today),
                DailyPostEvent.AskCoach(today),
                DailyPostEvent.Kudos(previewPosts.earlier.single()),
            ),
            events,
        )
    }
}
