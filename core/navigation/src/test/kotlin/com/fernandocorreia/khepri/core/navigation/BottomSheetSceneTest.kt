package com.fernandocorreia.khepri.core.navigation

import android.view.View
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.navigation.ui.screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `BottomSheetSceneStrategy` in the real `TabHost`: a sheet popped by state always leaves, whatever takes it on the
 * way; a dismiss while it leaves pops nothing more; the same sheet opened again as it slides comes back up.
 */
@RunWith(AndroidJUnit4::class)
class BottomSheetSceneTest {
    @get:Rule val compose = createComposeRule()

    private var rootTaps = 0

    /** The sheet's own window, for a Back pressed on it as the system would. */
    private var sheetView: View? = null

    /** What the sheet asks of its scene through `HoldSheet`. */
    private var held by mutableStateOf(false)
    private var heldBacks = 0

    private val installer =
        object : EntryInstaller {
            override fun EntryProviderScope<Route>.install() {
                screen<Sheet.Exercise>(sheetTitle = android.R.string.ok) { exercise ->
                    sheetView = LocalView.current
                    HoldSheet(held, onBack = { heldBacks++ })
                    Column(Modifier.fillMaxWidth().height(SHEET_HEIGHT.dp).testTag("sheet")) {
                        Text("exercise ${exercise.slug}")
                    }
                }
            }

            override val roots: Map<AppTab, @Composable () -> Unit> =
                AppTab.entries.associateWith { tab ->
                    { Text("root $tab", Modifier.testTag("root").clickable { rootTaps++ }) }
                }

            override val sections: Map<String, @Composable () -> Unit> = mapOf("goals" to { Text("section goals") })
        }

    private val state =
        NavigationState(
            SavedStateHandle(),
            QueuedNavigator(FakePendingLinks(), CoroutineScope(Dispatchers.Unconfined)),
            FakeSignedIn(),
            NavigationRegistry(),
        ) {
            "o"
        }

    private val sheet = Sheet.Exercise("push-up")

    private fun show(vararg destinations: AppDestination) {
        compose.setContent { TabHost(state, setOf(installer)) }
        destinations.forEach { compose.runOnIdle { state.apply(NavCommand.Open(it)) } }
        compose.waitForIdle()
    }

    private fun sheetTop(): Float? =
        compose.onAllNodes(hasTestTag("sheet")).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y

    private fun frames(count: Int) = repeat(count) { compose.mainClock.advanceTimeByFrame() }

    /** One window left, the app's, and a tap on the screen that was under the sheet lands. */
    private fun assertSheetGone() {
        compose.onAllNodes(hasTestTag("sheet")).assertCountEquals(0)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onAllNodes(isRoot()).assertCountEquals(1)
        compose.onNodeWithTag("root").performClick()
        compose.runOnIdle { assertEquals(1, rootTaps) }
    }

    @Test
    fun `a drag that takes the sheet as it slides away does not leave its window behind`() {
        show(AppDestination.Exercise("push-up"))
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state.apply(NavCommand.Close(sheet)) }
        frames(SLIDE_FRAMES)
        compose.onNodeWithTag("sheet").performTouchInput {
            down(center)
            moveBy(Offset(0f, -DRAG_PX))
        }
        frames(SLIDE_FRAMES)
        compose.onNodeWithTag("sheet").performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    @Test
    fun `a swipe down or Back as the sheet slides away pops nothing under it`() {
        show(AppDestination.Section("goals"), AppDestination.Exercise("push-up"))
        val under = listOf(Route.TabRoot(AppTab.More), Route.Section("goals"))
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state.apply(NavCommand.Close(sheet)) }
        frames(SLIDE_FRAMES)
        compose.onNodeWithTag("sheet").performTouchInput { swipeDown(startY = top, endY = bottom, durationMillis = 50) }
        frames(SLIDE_FRAMES)
        compose.runOnUiThread {
            checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(under, state.stack(AppTab.More))
        compose.onNodeWithText("section goals").assertExists()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    fun `the same sheet opened again as it slides away comes back up, and Back still closes it`() {
        show(AppDestination.Exercise("push-up"))
        val shownTop = checkNotNull(sheetTop())
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state.apply(NavCommand.Close(sheet)) }
        val slid = generateSequence {
            compose.mainClock.advanceTimeByFrame()
        }
            .take(MAX_FRAMES)
            .map { sheetTop() }
            .first { it == null || it > shownTop }
        assertTrue("still on screen, part way down: $slid", slid != null)
        compose.runOnUiThread { state.apply(NavCommand.Open(AppDestination.Exercise("push-up"))) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(shownTop, sheetTop())
        assertEquals(listOf(Route.TabRoot(AppTab.Today), sheet), state.stack(AppTab.Today))
        compose.runOnUiThread {
            checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    private fun pressBackOnSheet() = compose.runOnUiThread {
        checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
            .onBackPressedDispatcher
            .onBackPressed()
    }

    @Test
    fun `a held sheet stays through a swipe down, a tap outside and Back, and closes by state`() {
        held = true
        show(AppDestination.Exercise("push-up"))
        val shownTop = checkNotNull(sheetTop())
        val open = listOf(Route.TabRoot(AppTab.Today), sheet)
        compose.onNodeWithTag("sheet").performTouchInput { swipeDown(startY = top, endY = bottom, durationMillis = 50) }
        compose.waitForIdle()
        pressBackOnSheet()
        compose.waitForIdle()
        compose.onAllNodes(isDialog()).onFirst().performTouchInput { click(Offset(centerX, 4f)) }
        compose.waitForIdle()
        assertEquals(open, state.stack(AppTab.Today))
        assertEquals(shownTop, sheetTop())
        compose.runOnUiThread { state.apply(NavCommand.Close(sheet)) }
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    @Test
    fun `a page opened over a sheet takes the screen, and Back brings the sheet up again as it was`() {
        show(AppDestination.Exercise("push-up"))
        val shownTop = checkNotNull(sheetTop())
        val page = Route.Section("goals")
        compose.runOnUiThread { state.apply(NavCommand.Push(page)) }
        compose.waitForIdle()
        compose.onNodeWithText("section goals").assertExists()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.runOnUiThread { state.apply(NavCommand.Pop) }
        compose.waitForIdle()
        assertEquals(shownTop, sheetTop())
        assertEquals(listOf(Route.TabRoot(AppTab.Today), sheet), state.stack(AppTab.Today))
        pressBackOnSheet()
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    @Test
    fun `a page closed while the sheet under it still slides away leaves the sheet up and closable`() {
        show(AppDestination.Exercise("push-up"))
        val shownTop = checkNotNull(sheetTop())
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state.apply(NavCommand.Push(Route.Section("goals"))) }
        frames(SLIDE_FRAMES)
        compose.runOnUiThread { state.apply(NavCommand.Pop) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(shownTop, sheetTop())
        pressBackOnSheet()
        compose.waitForIdle()
        assertSheetGone()
    }

    @Test
    fun `a sheet asked for again under a page is the one already open`() {
        show(AppDestination.Exercise("push-up"))
        compose.runOnUiThread { state.apply(NavCommand.Push(Route.Section("goals"))) }
        compose.waitForIdle()
        compose.runOnUiThread { state.apply(NavCommand.Open(AppDestination.Exercise("push-up"))) }
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today), sheet), state.stack(AppTab.Today))
        pressBackOnSheet()
        compose.waitForIdle()
        assertSheetGone()
    }

    @Test
    fun `a sheet let go of closes with a tap outside again`() {
        held = true
        show(AppDestination.Exercise("push-up"))
        held = false
        compose.waitForIdle()
        compose.onAllNodes(isDialog()).onFirst().performTouchInput { click(Offset(centerX, 4f)) }
        compose.waitForIdle()
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    @Test
    fun `a held sheet stays through a swipe and Back, which it hears itself, and closes by its route`() {
        show(AppDestination.Exercise("push-up"))
        compose.runOnIdle { held = true }
        compose.onNodeWithTag("sheet").performTouchInput { swipeDown(startY = top, endY = bottom, durationMillis = 50) }
        tapScrim()
        pressBack()
        assertEquals(listOf(Route.TabRoot(AppTab.Today), sheet), state.stack(AppTab.Today))
        assertEquals(1, heldBacks)
        compose.runOnUiThread { state.apply(NavCommand.Close(sheet)) }
        compose.waitForIdle()
        assertSheetGone()
    }

    @Test
    fun `a sheet let go closes with a tap outside it again`() {
        show(AppDestination.Exercise("push-up"))
        compose.runOnIdle { held = true }
        compose.runOnIdle { held = false }
        tapScrim()
        assertSheetGone()
    }

    private fun tapScrim() {
        compose.onNode(isRoot() and hasAnyDescendant(hasTestTag("sheet"))).performTouchInput { click(topCenter) }
        compose.waitForIdle()
    }

    @Test
    fun `a sheet let go closes with Back again`() {
        show(AppDestination.Exercise("push-up"))
        compose.runOnIdle { held = true }
        compose.runOnIdle { held = false }
        pressBack()
        assertEquals(0, heldBacks)
        assertEquals(listOf(Route.TabRoot(AppTab.Today)), state.stack(AppTab.Today))
        assertSheetGone()
    }

    private fun pressBack() {
        compose.waitForIdle()
        compose.runOnUiThread {
            checkNotNull(sheetView?.rootView?.findViewTreeOnBackPressedDispatcherOwner())
                .onBackPressedDispatcher
                .onBackPressed()
        }
        compose.waitForIdle()
    }

    @Test
    fun `the sheet names itself to TalkBack once, with its own title`() {
        show(AppDestination.Exercise("push-up"))
        val titled = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)
        compose.onAllNodes(titled, useUnmergedTree = true).assertCountEquals(1)
        compose
            .onAllNodes(titled, useUnmergedTree = true)[0]
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "OK"))
    }

    private companion object {
        const val SHEET_HEIGHT = 300
        const val MAX_FRAMES = 120
        const val SLIDE_FRAMES = 4
        const val DRAG_PX = 120f
    }
}
