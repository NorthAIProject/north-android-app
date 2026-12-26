package com.fernandocorreia.khepri.feature.checkins.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AskForReply
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DeleteCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.FakeCheckInRepository
import com.fernandocorreia.khepri.feature.checkins.ui.TODAY
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInViewModel
import java.time.Clock
import java.time.ZoneOffset
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The check-in as `Sheet.CheckInFlow` over Today, drawn by the real `TabHost` and `CheckInsEntries`, with the app's
 * navigator and the check-in ViewModel on a fake repository. The sheet is a second window; nodes are found by tag.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInFlowTest {
    @get:Rule val compose = createComposeRule()

    private val repository = FakeCheckInRepository()
    private val bus = FakeDataChangeBus()
    private val clock = Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("u1")
        }
    private val links =
        object : PendingLinks {
            override suspend fun put(destination: AppDestination) = Unit

            override suspend fun waiting(): List<AppDestination> = emptyList()

            override suspend fun remove(destination: AppDestination) = Unit
        }
    private val navigator = QueuedNavigator(links, CoroutineScope(Dispatchers.Unconfined))

    /** Each host's saved state, as the activity keeps it for process death. */
    private val handles = mutableListOf<SavedStateHandle>()
    private val hosts = mutableListOf<NavigationState>()

    private val entries = CheckInsEntries {
        viewModel {
            CheckInViewModel(
                LoadCheckIns(repository),
                LoadCheckInGoals(repository),
                SaveTodayCheckIn(repository, bus, immediateAccountWrites()),
                AskForReply(repository),
                DeleteCheckIn(repository, bus, immediateAccountWrites()),
                navigator,
                bus,
                clock,
                createSavedStateHandle(),
            )
        }
    }

    private val today =
        object : EntryInstaller {
            override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Today to { TodayRoot() })
        }

    @Composable
    private fun TodayRoot() {
        Column {
            Text("today root")
            Button(
                onClick = { navigator.open(AppDestination.CheckInFlow) },
                modifier = Modifier.testTag("today-check-in"),
            ) {
                Text("Check in")
            }
        }
    }

    /** Each host's store; the last process's host is cleared as the next launches, so it takes no more commands. */
    private val stores = mutableListOf<ViewModelStore>()

    /** A host as a launch makes one: from what the last one saved, or fresh. */
    private fun newHost(): NavigationState {
        val saved = handles.lastOrNull()?.get<String>("navigation")
        val handle = SavedStateHandle(listOfNotNull(saved?.let { "navigation" to it }).toMap())
        handles += handle
        stores.lastOrNull()?.clear()
        val factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
                    NavigationState(handle, navigator, signedIn, NavigationRegistry()) as T
            }
        val store = ViewModelStore().also { stores += it }
        return ViewModelProvider.create(store, factory)[NavigationState::class].also { hosts += it }
    }

    private val host
        get() = hosts.last()

    @Composable
    private fun App() {
        val state = remember { newHost() }
        KhepriTheme { TabHost(state, setOf(entries, today)) }
    }

    private fun show() {
        compose.setContent { App() }
        compose.waitForIdle()
    }

    private fun openFromToday() {
        compose.onNodeWithTag("today-check-in").performClick()
        compose.waitForIdle()
    }

    private val sheet
        get() = compose.onNodeWithTag("check-in-sheet")

    @Test
    fun `opening the check-in from Today shows the sheet over the Today tab, named for TalkBack`() {
        show()
        openFromToday()
        sheet
            .assertIsDisplayed()
            .assert(hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)))
        val titled = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)
        compose.onAllNodes(titled, useUnmergedTree = true).assertCountEquals(1)
        compose
            .onAllNodes(titled, useUnmergedTree = true)[0]
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Check-ins"))
        compose.onNodeWithText("today root").assertExists()
        assertEquals(AppTab.Today, host.selected)
        assertEquals(listOf(Route.TabRoot(AppTab.Today), Sheet.CheckInFlow), host.stack(AppTab.Today))
        compose.onNodeWithTag("check-in-done").assertIsDisplayed()
        assertEquals(1, repository.loads)
    }

    @Test
    fun `saving celebrates inside the sheet, which stays up as on iOS until Done closes it`() {
        repository.streakAfterSave = CheckInStreak(days = 7, best = 7)
        show()
        openFromToday()
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        compose.onNodeWithTag("check-in-save").performClick()
        compose.waitForIdle()
        assertEquals(1, repository.saves.size)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        compose.onNodeWithTag("check-in-celebration").assertExists()
        compose.onNodeWithTag("check-in-reply").assertExists()
        sheet.assertIsDisplayed()
        compose.onNodeWithTag("check-in-done").performClick()
        compose.waitForIdle()
        sheet.assertDoesNotExist()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        assertEquals(1, repository.saves.size)
    }

    @Test
    fun `Back closes the sheet without saving, and focus is back on the opener`() {
        show()
        compose.onNodeWithTag("today-check-in").requestFocus()
        openFromToday()
        compose.onNodeWithTag("check-in-mood-5").performClick()
        Espresso.pressBack()
        compose.waitForIdle()
        sheet.assertDoesNotExist()
        assertTrue(repository.saves.isEmpty())
        assertTrue(bus.emitted.isEmpty())
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        compose.onNodeWithTag("today-check-in").assertIsFocused()
    }

    @Test
    fun `a pull on the form refreshes it, and a swipe down on the header closes the sheet without saving`() {
        show()
        openFromToday()
        compose.onNodeWithTag("check-ins-scroll").performTouchInput { swipeDown(endY = bottom) }
        compose.waitForIdle()
        sheet.assertIsDisplayed()
        assertEquals(2, repository.loads)
        compose.onNodeWithText("Check-ins").performTouchInput { swipeDown(endY = centerY + SWIPE_PX) }
        compose.waitForIdle()
        sheet.assertDoesNotExist()
        assertTrue(repository.saves.isEmpty())
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
    }

    @Test
    fun `Done slides the sheet away before it leaves the screen, its screen kept as it was`() {
        show()
        openFromToday()
        val loads = repository.loads
        val shownTop = sheet.fetchSemanticsNode().positionInRoot.y
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("check-in-done").performClick()
        compose.mainClock.advanceTimeByFrame()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        val tops = sheetTopsUntilGone()
        assertTrue("the sheet slides down frame by frame: $tops", tops.zipWithNext().all { (a, b) -> b >= a })
        assertTrue("the sheet slides down frame by frame: $tops", tops.filter { it > shownTop }.distinct().size >= 3)
        compose.mainClock.autoAdvance = true
        sheet.assertDoesNotExist()
        assertEquals(loads, repository.loads)
    }

    /** The sheet's top, a frame at a time, while it is still there; empty if it left at once. */
    private fun sheetTopsUntilGone(): List<Float> = buildList {
        repeat(MAX_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val node = compose.onAllNodes(hasTestTag("check-in-sheet")).fetchSemanticsNodes().firstOrNull()
            add(node?.positionInRoot?.y ?: return@buildList)
        }
    }

    @Test
    fun `a half-filled sheet comes back with its form after process death`() {
        val restorer = StateRestorationTester(compose)
        restorer.setContent { App() }
        openFromToday()
        compose.onNodeWithTag("check-in-mood-5").performClick()
        compose.waitForIdle()
        restorer.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(2, hosts.size)
        assertEquals(listOf(Route.TabRoot(AppTab.Today), Sheet.CheckInFlow), host.stack(AppTab.Today))
        compose.onNodeWithTag("check-in-mood-5").assertIsSelected()
    }

    @Test
    fun `khepri check-ins with a mood opens More's check-ins with that mood chosen`() {
        show()
        assertTrue(navigator.open("khepri://check-ins?mood=2"))
        compose.waitForIdle()
        assertEquals(AppTab.More, host.selected)
        assertEquals(listOf(Route.TabRoot(AppTab.More), Route.Section("check-ins")), host.stack(AppTab.More))
        compose.onNodeWithTag("check-ins-screen").assertIsDisplayed()
        compose.onNodeWithTag("check-in-mood-2").assertIsSelected()
        sheet.assertDoesNotExist()
    }

    @Test
    fun `a link to More's check-ins leaves the half-filled sheet waiting on Today, form and all`() {
        show()
        openFromToday()
        compose.onNodeWithTag("check-in-mood-5").performClick()
        assertTrue(navigator.open("khepri://check-ins?mood=2"))
        compose.waitForIdle()
        assertEquals(AppTab.More, host.selected)
        compose.onNodeWithTag("check-in-mood-2").assertIsSelected()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.runOnIdle { host.select(AppTab.Today) }
        compose.waitForIdle()
        sheet.assertIsDisplayed()
        compose.onNodeWithTag("check-in-mood-5").assertIsSelected()
    }

    @Test
    fun `the coach's note closes the sheet first, then opens Coach`() {
        show()
        openFromToday()
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        compose.onNodeWithTag("check-in-save").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("check-in-reply").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.Coach, host.selected)
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        compose.runOnIdle { host.select(AppTab.Today) }
        sheet.assertDoesNotExist()
        openFromToday()
        sheet.assertIsDisplayed()
        assertEquals(listOf(Route.TabRoot(AppTab.Today), Sheet.CheckInFlow), host.stack(AppTab.Today))
    }

    @Test
    fun `Done tapped twice closes the sheet once and keeps the section under it`() {
        show()
        assertTrue(navigator.open("khepri://check-ins"))
        compose.waitForIdle()
        navigator.open(AppDestination.CheckInFlow)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("check-in-done").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("check-in-done").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.More), Route.Section("check-ins")), host.stack(AppTab.More))
        sheet.assertDoesNotExist()
        compose.onNodeWithTag("check-ins-screen").assertIsDisplayed()
    }

    @Test
    fun `a sheet saved, or never touched, before process death does not come back`() {
        val restorer = StateRestorationTester(compose)
        restorer.setContent { App() }
        openFromToday()
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))
        compose.onNodeWithTag("check-in-save").performClick()
        compose.waitForIdle()
        restorer.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        sheet.assertDoesNotExist()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        openFromToday()
        sheet.assertIsDisplayed()
        assertEquals(listOf(Route.TabRoot(AppTab.Today), Sheet.CheckInFlow), host.stack(AppTab.Today))
        restorer.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), host.stack(AppTab.Today))
        sheet.assertDoesNotExist()
    }

    private companion object {
        const val MAX_FRAMES = 120
        const val SWIPE_PX = 1200f
    }
}
