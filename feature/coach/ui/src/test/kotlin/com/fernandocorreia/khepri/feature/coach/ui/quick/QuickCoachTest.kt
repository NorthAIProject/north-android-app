package com.fernandocorreia.khepri.feature.coach.ui.quick

import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.TakeCoachPhoto
import com.fernandocorreia.khepri.feature.coach.ui.FakeAiSharing
import com.fernandocorreia.khepri.feature.coach.ui.FakeCaptures
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import com.fernandocorreia.khepri.feature.coach.ui.conversationStores
import com.fernandocorreia.khepri.feature.coach.ui.list.NoPickers
import com.fernandocorreia.khepri.feature.coach.ui.navigation.CoachEntries
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadViewModel
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The orb over Today and the quick coach it opens, around the real `TabHost` as the app nests them. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class QuickCoachTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    private val coach =
        FakeCoachRepository(clock).apply {
            reply =
                listOf(CoachEvent.Token("Like this."), CoachEvent.Exercises(listOf("push-up")), CoachEvent.Done("s1"))
        }
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("u1")
        }
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun waiting(): List<AppDestination> = emptyList()

                override suspend fun remove(destination: AppDestination) = Unit
            },
            CoroutineScope(Dispatchers.Unconfined),
        )
    private val host = NavigationState(SavedStateHandle(), navigator, signedIn, NavigationRegistry())
    private val writes = immediateAccountWrites()
    private val stores = conversationStores(coach, clock, FakeDataChangeBus(), writes)
    private val tour = GuidedTour(FinishedTour, CoroutineScope(Dispatchers.Unconfined))
    private val account = CoroutineScope(SupervisorJob())
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Main.immediate
            override val io = Dispatchers.Main
            override val default = Dispatchers.Main
        }
    private val quick by lazy {
        QuickCoachViewModel(
            StartConversation(coach, writes),
            stores,
            FakeOrbHint(),
            FakeAiSharing(),
            tour,
            signedIn,
            account,
            dispatchers,
        )
    }
    private val threads = mutableMapOf<String, ThreadViewModel>()
    private var sheetView: View? = null

    /** Today, a screen pushed over it and the exercise sheet, as other features draw them. */
    private val others =
        object : EntryInstaller {
            override val roots: Map<AppTab, @Composable () -> Unit> =
                mapOf(AppTab.Today to { Text("root Today") }, AppTab.Training to { Text("root Training") })

            override fun EntryProviderScope<Route>.install() {
                screen<Route.Goal> { Text("goal") }
                screen<Sheet.Exercise> {
                    sheetView = LocalView.current
                    Text("sheet " + it.slug, Modifier.testTag("exercise-sheet"))
                }
            }
        }

    private val reviews = ReviewPrompter(FakeReviewStore(), clock, CoroutineScope(Dispatchers.Unconfined))

    private fun show() {
        val entries =
            CoachEntries(
                navigator,
                list = { error("the list is CoachTabTest's") },
                model = { id ->
                    threads.getOrPut(id) {
                        ThreadViewModel(
                            id,
                            stores,
                            TakeCoachPhoto(FakeCaptures()),
                            SavedStateHandle(),
                            reviews,
                            account,
                            dispatchers,
                        )
                    }
                },
                quick = { quick },
            )
        compose.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides NoPickers,
                LocalReduceMotion provides true,
            ) {
                entries.shell(host.place) {
                    TabHost(host, setOf(WithoutRoots(entries), others), unported = { Text("unported") })
                }
            }
        }
        compose.waitForIdle()
    }

    private val stack: List<Route>
        get() = compose.runOnIdle { host.stack(host.selected).toList() }

    private fun hold() = compose.onNodeWithTag("coach-orb").performTouchInput { longClick() }

    private fun ask(text: String) {
        compose.onNodeWithTag("composer").performTextInput(text)
        compose.onNodeWithTag("send").performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `a tap on the orb opens Coach`() {
        show()
        compose.onNodeWithTag("coach-orb").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.Coach, compose.runOnIdle { host.selected })
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
        compose.onNodeWithTag("coach-orb").assertDoesNotExist()
    }

    @Test
    fun `a hold opens the quick coach ready to type, and the hint is gone for good`() {
        show()
        compose.onNodeWithTag("coach-orb").assertIsDisplayed()
        hold()
        compose.onNodeWithTag("quick-coach").assertIsDisplayed()
        compose.onNodeWithTag("composer").assertIsFocused()
        // Covered: TalkBack finds nothing under the card.
        compose.onNodeWithText("root Today").assertDoesNotExist()
        compose.onNodeWithTag("quick-coach-open-chat").assertDoesNotExist()
        compose.onNodeWithTag("quick-coach-close").performClick()
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
        compose.onNodeWithText("root Today").assertIsDisplayed()
        assertEquals(Orb.Shown, quick.state.value.orb)
    }

    @Test
    fun `TalkBack can ask without holding`() {
        show()
        val orb = compose.onNodeWithTag("coach-orb").fetchSemanticsNode().config
        val hold = orb.getOrNull(SemanticsActions.OnLongClick)
        assertEquals("Ask your coach", hold?.label)
        compose.runOnUiThread { hold?.action?.invoke() }
        compose.onNodeWithTag("quick-coach").assertIsDisplayed()
    }

    @Test
    fun `a question is answered in the overlay, and Open in chat goes on in the same conversation`() {
        show()
        hold()
        ask("How do I do a push-up?")
        compose.onNodeWithText("Like this.").assertIsDisplayed()
        compose.onNodeWithTag("quick-coach-open-chat").performClick()
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Coach), Route.CoachThread("new1")), stack)
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
    }

    @Test
    fun `an exercise opens over the overlay, and Back on it returns to the answer`() {
        show()
        hold()
        ask("How do I do a push-up?")
        compose.onNodeWithTag("exercise-push-up").performClick()
        compose.onNodeWithTag("exercise-sheet").assertIsDisplayed()
        compose.onNodeWithTag("quick-coach").assertExists()
        // The sheet's own window takes Back, as the system gives it there.
        compose.runOnUiThread {
            checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("exercise-sheet").assertDoesNotExist()
        compose.onNodeWithText("Like this.").assertIsDisplayed()
    }

    @Test
    fun `Back closes the overlay and nothing else`() {
        show()
        hold()
        back()
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
        compose.onNodeWithText("root Today").assertIsDisplayed()
    }

    @Test
    fun `a tap beside the card closes it, a tap on it does not`() {
        show()
        hold()
        compose.onNodeWithTag("quick-coach-status").performTouchInput { click() }
        compose.onNodeWithTag("quick-coach").assertIsDisplayed()
        compose.onNodeWithTag("quick-coach-scrim").performTouchInput { click(Offset(width / 2f, 20f)) }
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
    }

    @Test
    fun `a link that leads elsewhere closes it`() {
        show()
        hold()
        compose.runOnIdle { navigator.open(AppDestination.Tab(AppTab.Training)) }
        compose.onNodeWithTag("quick-coach").assertDoesNotExist()
        compose.onNodeWithText("root Training").assertIsDisplayed()
    }

    @Test
    fun `no orb over a pushed screen or another tab, and it stays under a sheet`() {
        show()
        compose.runOnIdle { navigator.open(AppDestination.Exercise("squat")) }
        compose.waitForIdle()
        assertEquals(Sheet.Exercise("squat"), stack.last())
        compose.onNodeWithTag("coach-orb").assertExists()
        compose.runOnIdle { navigator.close(Sheet.Exercise("squat")) }
        compose.runOnIdle { navigator.push(Route.Goal("g1")) }
        compose.onNodeWithText("goal").assertIsDisplayed()
        compose.onNodeWithTag("coach-orb").assertDoesNotExist()
        back()
        compose.onNodeWithTag("coach-orb").assertIsDisplayed()
        compose.runOnIdle { host.select(AppTab.Training) }
        compose.onNodeWithTag("coach-orb").assertDoesNotExist()
    }

    @Test
    fun `no orb while the guided tour runs`() {
        show()
        compose.runOnIdle { tour.restart() }
        compose.onNodeWithTag("coach-orb").assertDoesNotExist()
        assertNull(quick.state.value.thread)
    }
}

/** The coach's hooks with a stand-in for its list, which another test covers. */
private class WithoutRoots(private val entries: CoachEntries) : EntryInstaller {
    override val floats
        get() = entries.floats

    override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Coach to { Text("root Coach") })

    override fun EntryProviderScope<Route>.install() = with(entries) { install() }
}
