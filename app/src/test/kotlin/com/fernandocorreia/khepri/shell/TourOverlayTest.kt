package com.fernandocorreia.khepri.shell

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.navigation.tour.tourAnchor
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A device's tour flag, with gates that hold a read or a write. */
internal class FakeTourFlags : TourFlagStore {
    var flag = false
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun finished(): Boolean = flag

    override suspend fun setFinished(value: Boolean) {
        writeGate?.await()
        flag = value
    }
}

/**
 * Tabs standing in for `MainTabs`: a Today card marked as the tour's anchor (at the top, or [anchorLow] near the
 * bottom), a bar of tab buttons, and TabHost's Back, which on another tab's root selects Today.
 */
@Composable
internal fun FakeTabs(
    selected: AppTab,
    onTap: (AppTab) -> Unit,
    onBack: () -> Unit = {},
    anchorLow: Boolean = false,
) {
    BackHandler(enabled = selected != AppTab.Today, onBack = onBack)
    Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
        FakeTabBody(selected, onTap, anchorLow)
    }
}

@Composable
private fun FakeTabBody(selected: AppTab, onTap: (AppTab) -> Unit, anchorLow: Boolean) {
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(16.dp),
            contentAlignment = if (anchorLow) Alignment.BottomCenter else Alignment.TopCenter,
        ) {
            if (selected == AppTab.Today) {
                Text(
                    "Check in",
                    Modifier.fillMaxWidth()
                        .height(120.dp)
                        .background(KhepriTheme.colors.card, RoundedCornerShape(KhepriTheme.radii.large))
                        .padding(16.dp)
                        .tourAnchor(TourStep.Today)
                        .testTag("today-card"),
                )
            } else {
                Text(selected.name)
            }
        }
        Row(Modifier.fillMaxWidth().height(80.dp)) {
            AppTab.entries.forEach { tab ->
                Text(
                    tab.name,
                    Modifier.weight(1f).clickable { onTap(tab) }.testTag("tab-${tab.name.lowercase()}"),
                )
            }
        }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TourOverlayTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val flags = FakeTourFlags()
    private val tour = GuidedTour(flags, scope)
    private var selected by mutableStateOf(AppTab.Today)
    private var atRoot by mutableStateOf(true)
    private var covered by mutableStateOf(false)
    private var anchorLow by mutableStateOf(false)
    private val selects = mutableListOf<AppTab>()
    private var taps = 0
    private var tabBacks = 0

    @After fun tearDown() = scope.cancel()

    private fun show(reduceMotion: Boolean = true) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                KhepriTheme {
                    GuidedTourHost(
                        tour = tour,
                        selected = selected,
                        atRoot = atRoot,
                        covered = covered,
                        onSelect = {
                            selects += it
                            selected = it
                        },
                    ) {
                        FakeTabs(
                            selected,
                            onTap = {
                                taps++
                                selected = it
                            },
                            onBack = {
                                tabBacks++
                                selected = AppTab.Today
                            },
                            anchorLow = anchorLow,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun next() {
        compose.onNodeWithTag("tour-next").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `the callout reads n OF 3 (an eyebrow), the step and its two buttons`() {
        show()
        compose.onNodeWithTag("tour-callout").assertIsDisplayed()
        compose.onNodeWithText("1 OF 3").assertExists()
        compose.onNodeWithText("Your day, at a glance").assertExists()
        compose.onNodeWithText("One next step", substring = true).assertExists()
        compose.onNodeWithText("Skip tour").assertExists()
        compose.onNodeWithText("Next").assertExists()
        next()
        next()
        compose.onNodeWithText("3 OF 3").assertExists()
        compose.onNodeWithText("Done").assertExists()
        next()
        compose.onNodeWithTag("tour-callout").assertDoesNotExist()
        assertTrue(flags.flag)
    }

    @Test
    fun `the tabs under the dim layer take no tap and no TalkBack focus`() {
        show()
        compose.onNodeWithTag("tab-coach").assertDoesNotExist()
        // The Coach tab sits second of five in the bar along the bottom.
        compose.onRoot().performTouchInput { click(Offset(width * 3f / 10f, height - 40.dp.toPx())) }
        compose.waitForIdle()
        assertEquals(0, taps)
        assertEquals(AppTab.Today, selected)

        compose.onNodeWithTag("tour-skip").performClick()
        compose.onNodeWithTag("tab-coach").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun `each step selects its tab, and Today already selected is not tapped again`() {
        show()
        assertEquals(emptyList<AppTab>(), selects)
        next()
        assertEquals(listOf(AppTab.Coach), selects)
        next()
        assertEquals(listOf(AppTab.Coach, AppTab.Training), selects)
    }

    @Test
    fun `system Back skips the tour`() {
        show()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertDoesNotExist()
        assertTrue(flags.flag)
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun `Back on Coach skips the tour rather than going to Today under it`() {
        show()
        next()
        assertEquals(AppTab.Coach, selected)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertDoesNotExist()
        assertTrue(flags.flag)
        assertEquals(0, tabBacks)
        assertEquals(AppTab.Coach, selected)
    }

    @Test
    fun `Back while the tour fades away reaches the screen, and the tour is not finished`() {
        show(reduceMotion = false)
        next()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { atRoot = false }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(80)
        compose.onNodeWithTag("tour-overlay").assertExists()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, tabBacks)
        assertFalse(flags.flag)
    }

    @Test
    fun `it starts over Today only, so nobody already in another tab is pulled back`() {
        selected = AppTab.Coach
        show()
        compose.onNodeWithTag("tour-overlay").assertDoesNotExist()
        assertEquals(AppTab.Coach, selected)
        selected = AppTab.Today
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertIsDisplayed()
    }

    @Test
    fun `a tab selected under a running step goes back to the step's tab`() {
        show()
        selected = AppTab.More
        compose.waitForIdle()
        assertEquals(AppTab.Today, selected)
        assertEquals(listOf(AppTab.Today), selects)
        compose.onNodeWithText("1 OF 3").assertExists()
    }

    @Test
    fun `the callout moves to the top when the light is below the middle`() {
        show()
        compose.onNodeWithTag("tour-callout-top", useUnmergedTree = true).assertDoesNotExist()
        anchorLow = true
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout-top", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the callout stays until the flag is written`() {
        show()
        flags.writeGate = CompletableDeferred()
        compose.onNodeWithTag("tour-skip").performClick()
        compose.onNodeWithTag("tour-callout").assertExists()
        flags.writeGate?.complete(Unit)
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertDoesNotExist()
    }

    @Test
    fun `nothing draws under the consent question or off the tab's root, and it starts once both clear`() {
        covered = true
        atRoot = false
        show()
        compose.onNodeWithTag("tour-overlay").assertDoesNotExist()
        compose.onNodeWithTag("tab-coach").assertExists()
        covered = false
        compose.waitForIdle()
        compose.onNodeWithTag("tour-overlay").assertDoesNotExist()
        atRoot = true
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertIsDisplayed()

        // A sheet opened mid-tour hides it until the tab is back at its root.
        atRoot = false
        compose.waitForIdle()
        compose.onNodeWithTag("tour-overlay").assertDoesNotExist()
        atRoot = true
        compose.waitForIdle()
        compose.onNodeWithText("1 OF 3").assertExists()
    }

    @Test
    fun `a finished tour never draws`() {
        flags.flag = true
        val finished = GuidedTour(flags, scope)
        compose.setContent {
            KhepriTheme {
                GuidedTourHost(finished, AppTab.Today, atRoot = true, covered = false, onSelect = {}) {
                    FakeTabs(AppTab.Today, onTap = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tour-overlay").assertDoesNotExist()
    }

    @Test
    fun `TalkBack hears a pane titled by the step, with a Skip action`() {
        show()
        val callout = compose.onNodeWithTag("tour-callout").fetchSemanticsNode()
        assertEquals("Your day, at a glance", callout.config[SemanticsProperties.PaneTitle])
        val skip = callout.config[SemanticsActions.CustomActions].single()
        assertEquals("Skip tour", skip.label)
        compose.runOnIdle { skip.action() }
        compose.waitForIdle()
        compose.onNodeWithTag("tour-callout").assertDoesNotExist()
        assertTrue(flags.flag)
    }
}
