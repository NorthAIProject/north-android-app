package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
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
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The check-in sheet as the app draws it: the real `TabHost` and sheet scene, so the golden holds Material's handle,
 * rounded corners, scrim and insets over a stand-in Today, which a capture of the content alone leaves out.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInSheetChromeScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun waiting(): List<AppDestination> = emptyList()

                override suspend fun remove(destination: AppDestination) = Unit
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

    private val installer =
        object : EntryInstaller {
            override fun EntryProviderScope<Route>.install() {
                screen<Sheet.CheckInFlow>(sheetTitle = R.string.check_ins) {
                    CheckInContent(
                        CheckInUiState(page = Loadable.Content(CheckInPage(null, goals))),
                        onEvent = {},
                        presentation = CheckInPresentation.Sheet,
                    )
                }
            }

            override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Today to { TodayStandIn() })
        }

    @Composable
    private fun TodayStandIn() {
        Column(Modifier.fillMaxSize().padding(16.dp)) { Text("Today", style = MaterialTheme.typography.headlineMedium) }
    }

    @Test
    fun `the sheet over Today with Material's chrome, in both appearances`() {
        shots.show { TabHost(host, setOf(installer)) }
        navigator.open(AppDestination.CheckInFlow)
        shots.captureScreen("check_in_sheet_chrome_light")
        shots.appearance = Appearance.Dark
        shots.captureScreen("check_in_sheet_chrome_dark")
    }
}
