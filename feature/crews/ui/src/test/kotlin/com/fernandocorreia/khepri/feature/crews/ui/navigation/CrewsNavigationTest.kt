package com.fernandocorreia.khepri.feature.crews.ui.navigation

import android.view.View
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.crews.domain.CrewOutbox
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CreateCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CrewWrites
import com.fernandocorreia.khepri.feature.crews.domain.usecase.FollowCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.JoinCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrews
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LookBehindLink
import com.fernandocorreia.khepri.feature.crews.domain.usecase.RemoveMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetChallenge
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetCrewNotify
import com.fernandocorreia.khepri.feature.crews.ui.FakeChat
import com.fernandocorreia.khepri.feature.crews.ui.FakeCrews
import com.fernandocorreia.khepri.feature.crews.ui.FakeLinks
import com.fernandocorreia.khepri.feature.crews.ui.FakeSession
import com.fernandocorreia.khepri.feature.crews.ui.FakeSpace
import com.fernandocorreia.khepri.feature.crews.ui.FakeUnread
import com.fernandocorreia.khepri.feature.crews.ui.board.BoardWrites
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardViewModel
import com.fernandocorreia.khepri.feature.crews.ui.channelStores
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewViewModel
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsViewModel
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceViewModel
import com.fernandocorreia.khepri.feature.crews.ui.space.SpaceAccess
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Crews in the real `TabHost`: the section, a crew's space, and the question a link asks over them. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class CrewsNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val server = FakeCrews().apply { crews = Outcome.Ok(emptyList()) }
    private val bus = FakeDataChangeBus()
    private val writes = CrewWrites(immediateAccountWrites(), bus)
    private val clock = Clock.fixed(Instant.parse("2026-10-20T20:30:00Z"), ZoneOffset.UTC)
    private val links = FakeLinks()
    private val navigator = QueuedNavigator(links, CoroutineScope(Dispatchers.Unconfined))
    private val host = NavigationState(SavedStateHandle(), navigator, FakeSession("u1"), NavigationRegistry())
    private val models = mutableMapOf<Route, Any>()
    private val boards = mutableMapOf<Route, CrewBoardViewModel>()
    private val space = FakeSpace()
    private val unread = FakeUnread()
    private val chat = FakeChat()
    private val outbox = CrewOutbox(chat, CoroutineScope(Dispatchers.Unconfined))

    @Suppress("UNCHECKED_CAST") // One kind of ViewModel per route.
    private fun <T : Any> kept(route: Route, create: () -> T): T = models.getOrPut(route, create) as T

    private val pages =
        CrewsPages(
            crews = {
                kept(crews) {
                    CrewsViewModel(
                        LoadCrews(server),
                        unread,
                        CreateCrew(server, writes),
                        navigator,
                        SavedStateHandle(),
                        clock,
                        bus,
                    )
                }
            },
            space = {
                kept(it) {
                    val access =
                        SpaceAccess(
                            LoadCrewSpace(space),
                            FollowCrew(space),
                            SetCrewNotify(space, immediateAccountWrites()),
                            FakeSession("u1"),
                            unread,
                            bus,
                        )
                    val stores = channelStores(chat, BlockMember(server, writes), outbox)
                    CrewSpaceViewModel(it, access, stores, navigator, clock, SavedStateHandle())
                }
            },
            board = {
                boards.getOrPut(it) {
                    val board =
                        BoardWrites(
                            RemoveMember(server, writes),
                            BlockMember(server, writes),
                            SetChallenge(server, writes),
                        )
                    CrewBoardViewModel(it, LoadCrewBoard(server), board, navigator, clock, bus)
                }
            },
            join = {
                sheet = LocalView.current
                kept(it) { JoinCrewViewModel(it, LookBehindLink(server), JoinCrew(server, writes), links, navigator) }
            },
        )
    /** In the sheet's own window, which has its own Back. */
    private var sheet: View? = null
    private val stack
        get() = host.stack(AppTab.More)

    private fun open(destination: AppDestination) {
        ScreenshotHarness(compose).show { TabHost(host, setOf(CrewsEntries(pages))) }
        again(destination)
    }

    private fun again(destination: AppDestination) {
        compose.runOnIdle { navigator.open(destination) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun `a link asks over Crews, and joining puts the crew in its place`() {
        open(link)
        compose.onNodeWithTag("join-crew-name").assertIsDisplayed()
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews, Sheet.JoinCrew("q8w3n5k2ht")), stack)
        assertEquals(listOf<AppDestination>(link), links.kept)
        tap("join-crew-join")
        compose.onNodeWithTag("channel-empty").assertIsDisplayed()
        assertEquals(3, stack.size)
        assertEquals("c1", (stack.last() as Route.CrewSpace).crewId)
        assertTrue(links.kept.isEmpty())
    }

    @Test
    fun `Back answers no`() {
        open(link)
        compose.runOnUiThread {
            checkNotNull(sheet?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("join-crew").assertDoesNotExist()
        assertTrue(links.kept.isEmpty())
        assertEquals(emptyList<String>(), server.asked)
    }

    @Test
    fun `the same crew opened twice is one space, which reads itself again`() {
        open(AppDestination.CrewChannel("c1", null))
        val opened = stack
        tap("crew-challenge")
        compose.onNodeWithTag("member-u2").assertIsDisplayed()
        space.asked.clear()
        again(AppDestination.CrewChannel("C1", null))
        assertEquals(opened, stack)
        assertEquals(listOf("space"), space.asked)
        compose.onNodeWithTag("channel-empty").assertIsDisplayed()
        assertTrue(host.requests.value.isEmpty())
    }

    @Test
    fun `a link for the crew already open changes its channel, each time`() {
        chat.seed("squats", channel = "legs")
        open(AppDestination.CrewChannel("c1", null))
        val opened = stack
        again(AppDestination.CrewChannel("c1", "legs"))
        compose.onNodeWithTag("message-1").assertIsDisplayed()
        again(AppDestination.CrewChannel("c1", "general"))
        compose.onNodeWithTag("channel-empty").assertIsDisplayed()
        again(AppDestination.CrewChannel("c1", "legs"))
        compose.onNodeWithTag("message-1").assertIsDisplayed()
        assertEquals(opened, stack)
    }

    @Test
    fun `the stream telling of your leaving before the answer says nothing, on either half`() {
        open(AppDestination.CrewChannel("c1", null))
        server.gate = CompletableDeferred()
        tap("crew-challenge")
        tap("leave-crew")
        tap("crew-yes")
        compose.runOnIdle { space.say(CrewLiveEvent.Removed("u1")) }
        compose.waitForIdle()
        compose.onNodeWithTag("crew-gone").assertDoesNotExist()
        tap("crew-chat")
        compose.onNodeWithTag("crew-gone").assertDoesNotExist()
        server.gate?.complete(Unit)
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews), stack)
    }

    @Test
    fun `taken out while the chat is open, you are told and go back to the list`() {
        open(AppDestination.CrewChannel("c1", null))
        compose.runOnIdle { space.say(CrewLiveEvent.Removed("u1")) }
        compose.waitForIdle()
        tap("crew-gone")
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews), stack)
    }

    @Test
    fun `leaving goes back to the list without a word`() {
        open(AppDestination.CrewChannel("c1", null))
        tap("crew-challenge")
        tap("leave-crew")
        server.board = Outcome.Err(AppError.NotFound(null))
        tap("crew-yes")
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews), stack)
        compose.onNodeWithTag("crew-gone").assertDoesNotExist()
        compose.onNodeWithTag("crews-empty").assertIsDisplayed()
    }

    @Test
    fun `left from another tab by the time the server answers, the crew is gone from More`() {
        open(AppDestination.CrewChannel("c1", null))
        server.gate = CompletableDeferred()
        tap("crew-challenge")
        tap("leave-crew")
        tap("crew-yes")
        compose.runOnIdle { host.select(AppTab.Today) }
        server.gate?.complete(Unit)
        compose.waitForIdle()
        assertEquals(AppTab.Today, host.selected)
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews), stack)
    }

    @Test
    fun `taken out of a crew under a link's question, you are told once and the question stays`() {
        open(AppDestination.CrewChannel("c1", null))
        tap("crew-challenge")
        again(link)
        server.board = Outcome.Err(AppError.NotFound(null))
        compose.runOnIdle { bus.changed(DataScope.Crews) }
        compose.waitForIdle()
        tap("crew-gone")
        compose.onNodeWithTag("crew-gone").assertDoesNotExist()
        assertEquals(listOf(Route.TabRoot(AppTab.More), crews, Sheet.JoinCrew("q8w3n5k2ht")), stack)
    }

    private companion object {
        val crews = Route.Section("crews")
        val link = AppDestination.CrewJoin("q8w3n5k2ht")
    }
}
