package com.fernandocorreia.khepri.core.navigation

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHeader
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.navigation.ui.screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Per-tab state kept across tab switches, and dropped for an entry replaced while its tab was not shown. */
@RunWith(AndroidJUnit4::class)
class TabHostTest {
    @get:Rule val compose = createComposeRule()

    private val installer =
        object : EntryInstaller {
            override fun EntryProviderScope<Route>.install() {
                screen<Route.Decision> { Text("decision ${it.id}") }
                screen<Route.Goal> { goal ->
                    var taps by rememberSaveable { mutableIntStateOf(0) }
                    Text("goal ${goal.id} taps $taps", Modifier.clickable { taps++ })
                }
            }

            override val roots: Map<AppTab, @Composable () -> Unit> =
                AppTab.entries.filter { it != AppTab.More }.associateWith { tab -> { Root(tab) } }

            override val sections: Map<String, @Composable () -> Unit> = mapOf("goals" to { Text("section goals") })

            override val settingsPages: Map<SettingsPageId, @Composable () -> Unit> =
                mapOf(SettingsPageId.Units to { Text("page units") })
        }

    private fun state(): NavigationState {
        val queue = QueuedNavigator(FakePendingLinks(), CoroutineScope(Dispatchers.Unconfined))
        return NavigationState(SavedStateHandle(), queue, FakeSignedIn(), NavigationRegistry()) { "o" }
    }

    @Test
    fun `a tab keeps its screens' state while another tab shows`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer)) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Goal("g1"))) }
        compose.onNodeWithText("goal g1 taps 0").performClick()
        compose.runOnIdle { state.select(AppTab.Today) }
        compose.onNodeWithText("root Today").assertExists()
        compose.runOnIdle { state.select(AppTab.More) }
        compose.onNodeWithText("goal g1 taps 1").assertExists()
    }

    @Test
    fun `an entry replaced while its tab was not shown comes back fresh`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer)) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Goal("g1"))) }
        compose.onNodeWithText("goal g1 taps 0").performClick()
        compose.onNodeWithText("goal g1 taps 1").assertExists()
        compose.runOnIdle { state.select(AppTab.Today) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Decision("d1"))) }
        compose.onNodeWithText("decision d1").assertExists()
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Goal("g1"))) }
        compose.onNodeWithText("goal g1 taps 0").assertExists()
    }

    @Test
    fun `a reset drops every screen's state`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer)) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Goal("g1"))) }
        compose.onNodeWithText("goal g1 taps 0").performClick()
        compose.runOnIdle { state.reset() }
        compose.onNodeWithText("root Today").assertExists()
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Goal("g1"))) }
        compose.onNodeWithText("goal g1 taps 0").assertExists()
    }

    private val reloads = mutableListOf<AppTab>()

    @Composable
    private fun Root(tab: AppTab) {
        ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == tab } }) { reloads += it.tab }
        Text("root $tab")
    }

    @Test
    fun `a re-selected tab's root takes its reload once, and a tab with no root drops it`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer), unported = { Text("unported") }) }
        compose.runOnIdle { state.select(AppTab.Today) }
        compose.runOnIdle { state.select(AppTab.Today) }
        compose.runOnIdle {
            assertEquals(listOf(AppTab.Today, AppTab.Today), reloads)
            assertEquals(emptyList<ScreenRequest>(), state.requests.value)
        }
        compose.runOnIdle { state.select(AppTab.More) }
        compose.onNodeWithText("unported").assertIsDisplayed()
        compose.runOnIdle { state.select(AppTab.More) }
        compose.runOnIdle {
            assertEquals(emptyList<ScreenRequest>(), state.requests.value)
            assertEquals(listOf(AppTab.Today, AppTab.Today), reloads)
        }
    }

    @Test
    fun `a section shows what its feature draws, and one nobody draws shows unported`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer), unported = { route -> Text("unported $route") }) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Section("goals"))) }
        compose.onNodeWithText("section goals").assertIsDisplayed()
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Section("care"))) }
        compose.onNodeWithText("unported ${Route.Section("care")}").assertIsDisplayed()
    }

    @Test
    fun `a settings page shows what its feature draws, and one nobody draws shows unported`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer), unported = { route -> Text("unported $route") }) }
        compose.runOnIdle { state.apply(NavCommand.Push(Route.SettingsPage(SettingsPageId.Units))) }
        compose.onNodeWithText("page units").assertIsDisplayed()
        compose.runOnIdle { state.apply(NavCommand.Push(Route.SettingsPage(SettingsPageId.Telegram))) }
        compose.onNodeWithText("unported ${Route.SettingsPage(SettingsPageId.Telegram)}").assertIsDisplayed()
    }

    @Test
    fun `two features drawing the same settings page fail fast`() {
        val twin =
            object : EntryInstaller {
                override val settingsPages: Map<SettingsPageId, @Composable () -> Unit> =
                    mapOf(SettingsPageId.Units to { Text("twin units") })
            }
        val failure =
            assertThrows(IllegalStateException::class.java) {
                compose.setContent { TabHost(state(), setOf(installer, twin)) }
                compose.waitForIdle()
            }
        assertEquals("Two features draw the settings page [Units]", failure.message)
    }

    @Test
    fun `a sheet nobody draws yet still opens as a sheet, in its own window`() {
        val state = state()
        compose.setContent { TabHost(state, setOf(installer), unported = { route -> Text("unported $route") }) }
        compose.runOnIdle { state.apply(NavCommand.Open(AppDestination.Exercise("squat"))) }
        compose.onNodeWithText("unported ${Sheet.Exercise("squat")}").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onNodeWithText("root Today").assertExists()
    }

    @Test
    fun `two features drawing the same section fail fast`() {
        val twin =
            object : EntryInstaller {
                override val sections: Map<String, @Composable () -> Unit> = mapOf("goals" to { Text("twin goals") })
            }
        val failure =
            assertThrows(IllegalStateException::class.java) {
                compose.setContent { TabHost(state(), setOf(installer, twin)) }
                compose.waitForIdle()
            }
        assertEquals("Two features draw the section [goals]", failure.message)
    }

    private class Header(private val text: String) : EntryInstaller {
        override val headers: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Progress to { Text(text) })
    }

    @Test
    fun `a root places what another feature heads it with, and a root nobody heads has nothing there`() {
        val state = state()
        val rooted =
            object : EntryInstaller {
                override val roots: Map<AppTab, @Composable () -> Unit> =
                    AppTab.entries.associateWith { tab ->
                        {
                            TabHeader(tab)
                            Text("rows $tab")
                        }
                    }
            }
        compose.setContent { TabHost(state, setOf(rooted, Header("card"))) }
        compose.onNodeWithText("rows Today").assertIsDisplayed()
        compose.onNodeWithText("card").assertDoesNotExist()
        compose.runOnIdle { state.select(AppTab.Progress) }
        compose.onNodeWithText("card").assertIsDisplayed()
        compose.onNodeWithText("rows Progress").assertIsDisplayed()
    }

    @Test
    fun `two features heading the same root fail fast`() {
        val failure =
            assertThrows(IllegalStateException::class.java) {
                compose.setContent { TabHost(state(), setOf(installer, Header("one"), Header("two"))) }
                compose.waitForIdle()
            }
        assertEquals("Two features head the root of [Progress]", failure.message)
    }
}
