package com.fernandocorreia.khepri.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.RootContent
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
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
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.session.AppPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What a feature draws over the tabs, in the app's own `MainTabs`. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MainTabsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    class Shared : ViewModel()

    private val flags = FakeTourFlags().apply { flag = true }
    private val tour by lazy { GuidedTour(flags, CoroutineScope(Dispatchers.Main)) }
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun waiting(): List<AppDestination> = emptyList()

                override suspend fun remove(destination: AppDestination) = Unit
            },
            CoroutineScope(Dispatchers.Unconfined),
        )
    private val state =
        NavigationState(
            SavedStateHandle(),
            navigator,
            object : SignedInState {
                override val account = MutableStateFlow<String?>("u1")
            },
            NavigationRegistry(),
        )

    private var shellModel: Shared? = null
    private var floatModel: Shared? = null
    private var shellBounds = Rect.Zero
    private val places = mutableListOf<Route>()
    private var isFree: Boolean? = null
    private var covered by mutableStateOf(false)

    private val installer =
        object : EntryInstaller {
            override val roots: Map<AppTab, @Composable () -> Unit> =
                mapOf(AppTab.Today to { Text("root Today") }, AppTab.Coach to { Text("root Coach") })

            override fun EntryProviderScope<Route>.install() {
                screen<Sheet.Exercise> {
                    var taps by rememberSaveable { mutableIntStateOf(0) }
                    Text("sheet ${it.slug} $taps", Modifier.clickable { taps++ })
                }
                screen<Route.Workout> { Text("workout") }
            }

            override val floats: Map<AppTab, @Composable () -> Unit> =
                mapOf(
                    AppTab.Today to
                        {
                            floatModel = viewModel<Shared> { Shared() }
                            Text("orb", Modifier.testTag("float"))
                        }
                )

            override val cover: @Composable (Boolean) -> Unit = { isFree = it }

            override val shell: @Composable (Route, @Composable () -> Unit) -> Unit = { place, content ->
                shellModel = viewModel<Shared> { Shared() }
                if (places.lastOrNull() != place) places += place
                Box(Modifier.onGloballyPositioned { shellBounds = it.boundsInRoot() }) {
                    content()
                    Column { Text("over the tabs") }
                }
            }
        }

    private fun show() {
        compose.setContent { KhepriTheme { MainTabs(state, setOf(installer), tour, covered) } }
        compose.waitForIdle()
    }

    @Test
    fun `the float and the shell share their ViewModels`() {
        show()
        compose.onNodeWithTag("float").assertIsDisplayed()
        assertTrue(floatModel != null)
        assertSame(shellModel, floatModel)
    }

    @Test
    fun `the shell covers the tab bar, and follows where the person is`() {
        show()
        val bar = compose.onNodeWithTag("tab-today").fetchSemanticsNode().boundsInRoot
        assertTrue(shellBounds.contains(bar.center))
        compose.runOnIdle { state.select(AppTab.Coach) }
        compose.waitForIdle()
        compose.onNodeWithTag("float").assertDoesNotExist()
        compose.runOnIdle { navigator.open(AppDestination.Exercise("squat")) }
        compose.waitForIdle()
        // A sheet is not a move.
        assertEquals(listOf<Route>(Route.TabRoot(AppTab.Today), Route.TabRoot(AppTab.Coach)), places)
    }

    private fun free(): Boolean? {
        compose.waitForIdle()
        return isFree
    }

    @Test
    fun `a cover is told when a sheet, a full-screen route or the consent question holds the person`() {
        show()
        assertEquals(true, free())
        compose.runOnIdle { navigator.open(AppDestination.Exercise("squat")) }
        assertEquals(false, free())
        compose.runOnIdle { navigator.pop() }
        assertEquals(true, free())
        compose.runOnIdle { navigator.open(AppDestination.Workout) }
        assertEquals(false, free())
        compose.runOnIdle { navigator.pop() }
        assertEquals(true, free())
        covered = true
        assertEquals(false, free())
    }

    @Test
    fun `a sheet waits under the consent question, which its own window would cover, and keeps what it held`() {
        var asks by mutableStateOf(false)
        compose.setContent {
            KhepriTheme {
                RootContent(
                    phase = AppPhase.SignedIn,
                    onRetry = {},
                    onSignOut = {},
                    signedOut = {},
                    signedIn = { MainTabs(state, setOf(installer), tour, covered = asks) },
                    onboarding = {},
                    asksConsent = asks,
                    consent = { Text("consent") },
                )
            }
        }
        compose.runOnIdle { navigator.open(AppDestination.Exercise("squat")) }
        compose.onNodeWithText("sheet squat 0").performClick()
        compose.onNodeWithText("sheet squat 1").assertIsDisplayed()

        asks = true
        compose.waitForIdle()
        compose.onNodeWithText("consent").assertIsDisplayed()
        compose.onNodeWithText("sheet squat", substring = true).assertDoesNotExist()

        asks = false
        compose.waitForIdle()
        compose.onNodeWithText("sheet squat 1").assertIsDisplayed()
    }

    @Test
    fun `a cover waits for the guided tour, from before it starts until it is over`() {
        flags.flag = false
        show()
        assertEquals(false, free())
        compose.onNodeWithTag("tour-overlay").assertExists()
        compose.runOnIdle { tour.skip() }
        assertEquals(true, free())
    }

    @Test
    fun `two covers fail fast`() {
        val twin =
            object : EntryInstaller {
                override val cover: @Composable (Boolean) -> Unit = {}
            }
        val failure =
            assertThrows(IllegalStateException::class.java) {
                compose.setContent { KhepriTheme { MainTabs(state, setOf(installer, twin), tour, covered) } }
                compose.waitForIdle()
            }
        assertEquals("Two features cover the whole app", failure.message)
    }

    @Test
    fun `the guided tour covers the shell`() {
        show()
        compose.onNodeWithText("over the tabs").assertIsDisplayed()
        compose.runOnIdle { tour.restart() }
        compose.waitForIdle()
        compose.onNodeWithTag("tour-overlay").assertExists()
        compose.onNodeWithText("over the tabs").assertDoesNotExist()
    }
}
