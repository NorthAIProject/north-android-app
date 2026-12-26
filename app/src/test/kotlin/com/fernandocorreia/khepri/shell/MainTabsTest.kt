package com.fernandocorreia.khepri.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
    private val tour = GuidedTour(flags, CoroutineScope(Dispatchers.Main))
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

    private val installer =
        object : EntryInstaller {
            override val roots: Map<AppTab, @Composable () -> Unit> =
                mapOf(AppTab.Today to { Text("root Today") }, AppTab.Coach to { Text("root Coach") })

            override fun EntryProviderScope<Route>.install() {
                screen<Sheet.Exercise> { Text("sheet " + it.slug) }
            }

            override val floats: Map<AppTab, @Composable () -> Unit> =
                mapOf(
                    AppTab.Today to
                        {
                            floatModel = viewModel<Shared> { Shared() }
                            Text("orb", Modifier.testTag("float"))
                        }
                )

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
        compose.setContent { KhepriTheme { MainTabs(state, setOf(installer), tour, covered = false) } }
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
