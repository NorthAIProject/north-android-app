package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.ui.everyVariant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1100dp-xhdpi")
class LeaderboardScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var state by mutableStateOf(previewLeaderboard)
    private val events = mutableListOf<LeaderboardEvent>()

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            LeaderboardContent(state, { events += it })
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `the week's XP`() {
        show()
        shots.everyVariant("leaderboard")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun `alone and unseen on a board, with sharing refused`() {
        show()
        state = previewAlone.copy(joinError = offline)
        shots.everyVariant("leaderboard_alone")
        compose.onNodeWithTag("board-join").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("board-workouts").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(LeaderboardEvent.Join, LeaderboardEvent.Pick(Board.Workouts)), events)
    }

    @Test
    fun `waiting and failed, for the page and for a board`() {
        show()
        state = LeaderboardUiState()
        shots.capture("leaderboard_loading")
        state = LeaderboardUiState(PageState(Loadable.Failed(offline)))
        shots.capture("leaderboard_failed")
        state = previewLeaderboard.copy(boards = emptyMap())
        shots.capture("leaderboard_board_loading")
        state = previewLeaderboard.copy(boards = emptyMap(), errors = mapOf(Board.XpWeek to offline))
        shots.capture("leaderboard_board_failed")
    }

    @Test
    fun `the top level has no bar`() {
        show()
        val top = previewXp.copy(total = 20_000, level = Level(8, "Unshakeable", floor = 18_000, next = null))
        state = previewLeaderboard.copy(page = PageState(Loadable.Content(top)))
        shots.capture("leaderboard_top_level")
    }
}
