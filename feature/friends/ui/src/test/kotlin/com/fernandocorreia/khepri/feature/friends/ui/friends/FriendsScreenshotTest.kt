package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.ui.awards.previewStreak
import com.fernandocorreia.khepri.feature.friends.ui.components.previewAna
import com.fernandocorreia.khepri.feature.friends.ui.components.previewPushDay
import com.fernandocorreia.khepri.feature.friends.ui.everyVariant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2600dp-xhdpi")
class FriendsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val nobody = AppError.NotFound("Nobody has that handle.")
    private var state by mutableStateOf(previewFriends)
    private val events = mutableListOf<FriendsEvent>()

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            FriendsContent(state, { events += it })
        }
    }

    private fun page(change: (FriendsPage) -> FriendsPage) =
        PageState(Loadable.Content(change((previewFriends.page.content as Loadable.Content).value)))

    @Test
    fun `friends`() {
        show()
        shots.everyVariant("friends")
    }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `a new account, on a server that knows fewer switches`() {
        show()
        state =
            previewFriends.copy(
                page =
                    page {
                        it.copy(
                            overview =
                                SocialOverview("", previewOverview.inviteUrl, 0, emptyList(), emptyList(), emptyList()),
                            feed = emptyList(),
                            sharing = Sharing(training = false, streaks = false, goals = false),
                        )
                    }
            )
        shots.capture("friends_empty")
    }

    @Test
    fun `everything that can be refused, and a new friend`() {
        show()
        state =
            previewFriends.copy(
                connected = true,
                handle = LineForm("taken", error = nobody),
                follow = LineForm("nobody", error = nobody),
                sharingError = offline,
                refused = mapOf("f1" to offline, "a" to offline, "c" to offline),
                changing = setOf("c"),
            )
        shots.capture("friends_refused")
        compose.onNodeWithTag("unblock-c").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `waiting, failed, and a feed that did not load`() {
        show()
        state = FriendsUiState()
        shots.capture("friends_loading")
        state = FriendsUiState(page = PageState(Loadable.Failed(offline)))
        shots.capture("friends_failed")
        state = previewFriends.copy(page = page { it.copy(feed = null, feedError = offline) })
        shots.capture("friends_feed_failed")
    }

    @Test
    fun `the card opens the workout, the row its author, and a name nobody can open is no button`() {
        show()
        compose.onNodeWithTag("workout-s1").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("feed-f1").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("kudos-f3").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf(
                FriendsEvent.Workout(previewAna, previewPushDay),
                FriendsEvent.Profile("ana_runs"),
                FriendsEvent.Kudos(previewFeed[2]),
            ),
            events,
        )
        compose.onNodeWithTag("feed-f3").assert(hasClickAction().not())
    }

    @Test
    fun `a person's menu takes them away or blocks them`() {
        show()
        compose.onNodeWithTag("friends-list").performScrollToNode(hasTestTag("removefollower-a"))
        val actions =
            compose.onNodeWithTag("removefollower-a").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        actions.forEach { it.action() }
        assertEquals(
            listOf(ConnectionChange.RemoveFollower, ConnectionChange.Block).map { FriendsEvent.Change(previewAna, it) },
            events,
        )
    }

    @Test
    fun `three coins of a moment show, each a button named for its award, and the rest are counted`() {
        show()
        compose
            .onNodeWithTag("award-streak_30")
            .assert(hasContentDescription("30-Day Streak"))
            .assertTouchHeightIsEqualTo(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<FriendsEvent>(FriendsEvent.OpenAward(previewStreak)), events)
        compose.onNodeWithTag("feed-f4").assert(hasText("+1 more"))
        compose.onNodeWithTag("award-workouts_100").assertDoesNotExist()
    }
}
