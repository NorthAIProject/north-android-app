package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.LocalTourAnchors
import com.fernandocorreia.khepri.core.navigation.tour.TourAnchors
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LookUpExercise
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveThread
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RateMessage
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReadPickedFile
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReplyToCoach
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.UploadAttachment
import com.fernandocorreia.khepri.feature.coach.ui.FakeAiSharing
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.ui.FakeGrace
import com.fernandocorreia.khepri.feature.coach.ui.FakePickedFiles
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import com.fernandocorreia.khepri.feature.coach.ui.navigation.CoachEntries
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadViewModel
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The thread registers the photo and file pickers; no test here opens one. */
private object NoPickers : ActivityResultRegistryOwner {
    override val activityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) = error("no picker in this test")
        }
}

/** The Coach tab and its threads through the real `TabHost` and planner. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CoachTabTest {
    @get:Rule val compose = createComposeRule()

    private val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    private val coach = FakeCoachRepository(clock)
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun take(): List<AppDestination> = emptyList()
            },
            CoroutineScope(Dispatchers.Unconfined),
        )
    private val host =
        NavigationState(
            SavedStateHandle(),
            navigator,
            object : SignedInState {
                override val account = MutableStateFlow<String?>("u1")
            },
            NavigationRegistry(),
        )
    private val writes = immediateAccountWrites()
    private val list by lazy {
        CoachViewModel(
            ObserveConversations(coach),
            RefreshConversations(coach),
            DeleteConversation(coach, writes),
            StartConversation(coach, writes),
            FakeAiSharing(),
            clock,
        )
    }
    private val anchors = TourAnchors()
    private val threads = mutableMapOf<String, ThreadViewModel>()

    private fun thread(id: String) =
        threads.getOrPut(id) {
            val picked = FakePickedFiles()
            val bus = FakeDataChangeBus()
            ThreadViewModel(
                id,
                ObserveThread(coach),
                LoadConversation(coach),
                ReplyToCoach(coach),
                ResumeReply(coach, bus),
                DecideApproval(coach, bus, writes),
                RateMessage(coach, writes),
                UploadAttachment(coach, picked, writes),
                ReadPickedFile(picked),
                LookUpExercise(FakeExerciseCatalog()),
                StartConversation(coach, writes),
                FakeGrace(),
                clock,
                SavedStateHandle(),
            )
        }

    private fun show(conversations: Int = 30) {
        coach.stored.value = Cached((1..conversations).map { coach.summary("c$it") }, clock.now)
        val entries = CoachEntries(navigator, list = { list }, model = { thread(it) })
        ScreenshotHarness(compose).show {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides NoPickers,
                LocalTourAnchors provides anchors,
            ) {
                TabHost(host, setOf(entries))
            }
        }
        compose.runOnIdle { host.select(AppTab.Coach) }
        compose.waitForIdle()
    }

    private val top: Route
        get() = compose.runOnIdle { host.stack(AppTab.Coach).last() }

    @Test
    fun `a row opens its thread, and Back returns to the list`() {
        show()
        compose.onNodeWithText("Chat c1").performClick()
        compose.waitForIdle()
        assertEquals(Route.CoachThread("c1"), top)
        compose.onNodeWithTag("composer").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("conversation-list").assertIsDisplayed()
        assertEquals(Route.TabRoot(AppTab.Coach), top)
    }

    @Test
    fun `a CoachDraft ask opens a new conversation with the draft in the composer, unsent`() {
        show()
        compose.runOnIdle { navigator.open(AppDestination.AskCoach("About today's post: ")) }
        compose.waitForIdle()
        assertEquals(Route.CoachThread("new1"), top)
        compose.onNodeWithTag("composer").assertTextContains("About today's post: ")
        assertEquals(emptyList<String>(), coach.sent)
    }

    @Test
    fun `New chat in a thread takes its place`() {
        show()
        compose.onNodeWithText("Chat c1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("thread-new-conversation").performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(Route.TabRoot(AppTab.Coach), Route.CoachThread("new1")),
            compose.runOnIdle { host.stack(AppTab.Coach) },
        )
    }

    @Test
    fun `the tab tapped again goes back to the top and reloads`() {
        show()
        compose.onNodeWithTag("conversation-list").performScrollToIndex(25)
        compose.onNodeWithText("Chat c1").assertDoesNotExist()
        val before = coach.refreshes
        compose.runOnIdle { host.select(AppTab.Coach) }
        compose.onNodeWithText("Chat c1").assertIsDisplayed()
        assertTrue(coach.refreshes > before)
    }

    @Test
    fun `the guided tour points at the list's New chat, never a thread's`() {
        show()
        assertNotNull(compose.runOnIdle { anchors[TourStep.Coach] })
        compose.onNodeWithText("Chat c1").performClick()
        compose.waitForIdle()
        assertNull(compose.runOnIdle { anchors[TourStep.Coach] })
    }

    @Test
    fun `coming back from a thread reloads the list`() {
        show()
        compose.onNodeWithText("Chat c1").performClick()
        compose.waitForIdle()
        val before = coach.refreshes
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        assertTrue(coach.refreshes > before)
    }

    private fun assertInFull(title: String) {
        compose.onNodeWithText(title).assertIsDisplayed()
        val row = compose.onAllNodesWithTag("conversation-row").onFirst().getBoundsInRoot()
        assertTrue("$row", row.left >= 0.dp)
    }

    @Test
    fun `a swiped row comes back in full with Undo`() {
        show(conversations = 2)
        compose.onNodeWithText("Chat c1").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Chat c1").assertDoesNotExist()
        compose.onNodeWithText("Undo").performClick()
        assertInFull("Chat c1")
        assertEquals(emptyList<String>(), coach.deletes)
    }

    @Test
    fun `a swiped row the server keeps is back in full, and is not deleted again`() {
        show(conversations = 2)
        coach.deletion = Outcome.Err(AppError.Network(interrupted = false))
        compose.onNodeWithText("Chat c1").performTouchInput { swipeLeft() }
        compose.mainClock.advanceTimeBy(SNACKBAR_LONG_MS)
        compose.onNodeWithText("OK").performClick()
        assertInFull("Chat c1")
        assertEquals(listOf("c1"), coach.deletes)
    }

    @Test
    fun `leaving the tab settles a delete`() {
        show(conversations = 2)
        compose.onNodeWithText("Chat c1").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), coach.deletes)
        compose.runOnIdle { host.select(AppTab.Training) }
        compose.waitForIdle()
        assertEquals(listOf("c1"), coach.deletes)
    }

    @Test
    fun `an ask with a thread open opens a new one with the draft in its place`() {
        show()
        compose.onNodeWithText("Chat c1").performClick()
        compose.waitForIdle()
        compose.runOnIdle { navigator.open(AppDestination.AskCoach("About today's post: ")) }
        compose.waitForIdle()
        assertEquals(
            listOf(Route.TabRoot(AppTab.Coach), Route.CoachThread("new1")),
            compose.runOnIdle { host.stack(AppTab.Coach) },
        )
        compose.onNodeWithTag("composer").assertTextContains("About today's post: ")
    }

    @Test
    fun `a conversation slow to start waits for the Coach tab`() {
        show()
        coach.startGate = CompletableDeferred()
        compose.onNodeWithTag("new-conversation").performClick()
        compose.runOnIdle { host.select(AppTab.Training) }
        compose.waitForIdle()
        coach.startGate?.complete(Unit)
        compose.waitForIdle()
        assertEquals(AppTab.Training, compose.runOnIdle { host.selected })
        compose.runOnIdle { host.select(AppTab.Coach) }
        compose.waitForIdle()
        assertEquals(Route.CoachThread("new1"), top)
    }

    private companion object {
        /** A long snackbar's 10 s, and its way out. */
        const val SNACKBAR_LONG_MS = 11_000L
    }
}
