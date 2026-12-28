package com.fernandocorreia.khepri.feature.friends.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHeader
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.repository.LeaderboardRepository
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.domain.usecase.JoinBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadFeed
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOwnAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadPersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkout
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadProfileWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadSharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadXp
import com.fernandocorreia.khepri.feature.friends.domain.usecase.RedeemInvite
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetFeedKudos
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetHandle
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetSharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SocialWrites
import com.fernandocorreia.khepri.feature.friends.ui.FakeAwards
import com.fernandocorreia.khepri.feature.friends.ui.FakeProfiles
import com.fernandocorreia.khepri.feature.friends.ui.FakeSocial
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardsCardViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.PersonAwardsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.friends.FriendsReads
import com.fernandocorreia.khepri.feature.friends.ui.friends.FriendsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.friends.FriendsWrites
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.LeaderboardReads
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.LeaderboardViewModel
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.previewBoard
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.previewXp
import com.fernandocorreia.khepri.feature.friends.ui.profile.ProfileViewModel
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutViewModel
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Friends in the real `TabHost`: the section, a profile, its workouts, one of them, and the leaderboard. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class FriendsNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val server = FakeSocial()
    private val profiles = FakeProfiles()
    private val awards = FakeAwards()
    private val boards =
        object : LeaderboardRepository {
            override suspend fun summary() = Outcome.Ok(previewXp)

            override suspend fun board(board: Board) = Outcome.Ok(previewBoard)
        }
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()
    private val social = SocialWrites(writes, bus)
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val clock = Clock.fixed(Instant.parse("2026-10-20T20:30:00Z"), ZoneOffset.UTC)
    private val links = FakeLinks()
    private val session = FakeSession("u1")
    private val navigator = QueuedNavigator(links, scope)
    private val host = NavigationState(SavedStateHandle(), navigator, session, NavigationRegistry())
    private val friends by lazy {
        FriendsViewModel(
            FriendsReads(LoadOverview(server), LoadFeed(server), LoadSharing(server)),
            FriendsWrites(
                SetHandle(server, social),
                Follow(server, social),
                ChangeConnection(server, social),
                SetSharing(server, writes, bus),
                SetFeedKudos(server, writes),
            ),
            PendingInvite(links, RedeemInvite(server, social), InviteBeingSent(links), session, scope, scope),
            navigator,
            clock,
            bus,
            SavedStateHandle(),
        )
    }
    private val card by lazy { AwardsCardViewModel(LoadOwnAwards(awards), navigator, clock, bus) }
    private val models = mutableMapOf<Route, Any>()

    @Suppress("UNCHECKED_CAST") // One kind of ViewModel per route.
    private fun <T : Any> kept(route: Route, create: () -> T): T = models.getOrPut(route, create) as T

    private val pages =
        FriendsPages(
            friends = { friends },
            leaderboard = {
                kept(Route.Leaderboard) {
                    LeaderboardViewModel(
                        LeaderboardReads(LoadXp(boards), LoadBoard(boards), LoadOverview(server)),
                        JoinBoard(server, social),
                        navigator,
                        clock,
                        bus,
                        SavedStateHandle(),
                    )
                }
            },
            profile = { route ->
                kept(route) {
                    ProfileViewModel(
                        route,
                        LoadProfile(profiles),
                        Follow(server, social),
                        ChangeConnection(server, social),
                        navigator,
                        clock,
                        bus,
                    )
                }
            },
            workouts = { kept(it) { ProfileWorkoutsViewModel(it, LoadProfileWorkouts(profiles), navigator, clock) } },
            workout = { kept(it) { ProfileWorkoutViewModel(it, LoadProfileWorkout(profiles), navigator, clock) } },
            awards = { kept(Route.Section("awards")) { AwardsViewModel(LoadAwards(awards), navigator, clock, bus) } },
            card = { card },
            celebration = { error("drawn by the app, not by a tab") },
            theirAwards = { kept(it) { PersonAwardsViewModel(it, LoadPersonAwards(awards), navigator, clock) } },
        )

    private fun open(destination: AppDestination) {
        ScreenshotHarness(compose).show { TabHost(host, setOf(FriendsEntries(pages))) }
        compose.runOnIdle { navigator.open(destination) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnIdle { navigator.pop() }
        compose.waitForIdle()
    }

    @Test
    fun `an invite link opens Friends and is redeemed there`() {
        open(AppDestination.Invite("k7m2p9qx4r"))
        compose.onNodeWithTag("friends-connected").assertIsDisplayed()
        assertEquals(1, server.asked.count { it.startsWith("redeem") })
        assertTrue(links.kept.isEmpty())
    }

    @Test
    fun `a link tapped further down the page comes back up to say so`() {
        open(AppDestination.Section("friends"))
        compose.onNodeWithTag("friends-list").performScrollToNode(hasTestTag("unblock-c"))
        compose.runOnIdle { navigator.open(AppDestination.Invite("k7m2p9qx4r")) }
        compose.waitForIdle()
        compose.onNodeWithTag("friends-connected").assertIsDisplayed()
    }

    @Test
    fun `the feed leads to a workout and a person, and a profile to all of theirs`() {
        open(AppDestination.Invite("k7m2p9qx4r"))
        tap("workout-s1")
        compose.onNodeWithTag("workout-exercises").assertIsDisplayed()
        back()
        tap("feed-f1")
        compose.onNodeWithTag("profile-follow").assertIsDisplayed()
        tap("profile-all-workouts")
        compose.onNodeWithTag("profile-workouts-list").assertIsDisplayed()
        tap("workout-s1")
        val depth = host.stack(AppTab.More).size
        assertEquals(
            Route.ProfileWorkout("ana_runs", "s1", "Push day", "Ana Maria Reis"),
            host.stack(AppTab.More).last(),
        )
        repeat(3) { back() }
        assertEquals(depth - 3, host.stack(AppTab.More).size)
        compose.onNodeWithTag("friends-list").performScrollToNode(hasTestTag("open-leaderboard"))
        tap("open-leaderboard")
        compose.onNodeWithTag("board").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `awards is one of More's sections, and an award opens over it`() {
        open(AppDestination.Section("awards"))
        tap("award-workouts_1")
        compose.onNodeWithTag("award-sheet").assertIsDisplayed()
        compose.onNodeWithTag("award-done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("award-sheet").assertDoesNotExist()
        compose.onNodeWithTag("award-workouts_1").assertIsDisplayed()
    }

    @Test
    fun `somebody's awards are a page of their own`() {
        open(AppDestination.Section("friends"))
        compose.runOnIdle { navigator.push(Route.ProfileAwards("ana_runs", "Ana Maria Reis")) }
        compose.waitForIdle()
        compose.onNodeWithTag("person-awards").assertIsDisplayed()
        tap("award-streak_30")
        compose.onNodeWithTag("award-sheet").assertIsDisplayed()
    }

    @Test
    fun `a profile leads to all of their awards, and a coin opens where it is`() {
        open(AppDestination.Invite("k7m2p9qx4r"))
        tap("feed-f1")
        tap("award-streak_30")
        compose.onNodeWithTag("award-sheet").assertIsDisplayed()
        compose.onNodeWithTag("award-done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        tap("profile-all-awards")
        compose.onNodeWithTag("person-awards").assertIsDisplayed()
        assertEquals(Route.ProfileAwards("ana_runs", "Ana Maria Reis"), host.stack(AppTab.More).last())
    }

    @Test
    fun `the card heads Progress, and leads to your own profile over it`() {
        val progress =
            object : EntryInstaller {
                override val roots: Map<AppTab, @Composable () -> Unit> =
                    mapOf(AppTab.Progress to { Column { TabHeader(AppTab.Progress) } })
            }
        ScreenshotHarness(compose).show { TabHost(host, setOf(progress, FriendsEntries(pages))) }
        compose.runOnIdle { navigator.select(AppTab.Progress) }
        compose.waitForIdle()
        compose.onNodeWithTag("awards-card").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(
            listOf(Route.TabRoot(AppTab.Progress), Route.Profile("sam_lifts")),
            host.stack(AppTab.Progress),
        )
    }
}
