package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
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
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadNudges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The bell in the real `TabHost`, which decides when the screen under a sheet is in front again. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class NudgesBellTest {
    @get:Rule val compose = createComposeRule()

    private val server = FakeNudges()
    private val bus = FakeDataChangeBus()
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
    private val model = BellViewModel(LoadNudges(server), navigator, bus)
    private val installers =
        setOf(
            object : EntryInstaller {
                override fun EntryProviderScope<Route>.install() {
                    screen<Sheet.Nudges> { DoneHeader("Sheet", { navigator.close(Sheet.Nudges) }, "done") }
                }

                override val roots: Map<AppTab, @Composable () -> Unit> =
                    mapOf(AppTab.Today to { NudgesBell(viewModel = model) })
            }
        )

    private fun says(text: String) = compose.onNodeWithTag("day-nudges").assertContentDescriptionEquals(text)

    @Test
    fun `the count is read again when the sheet closes, and a failed one keeps the last`() {
        ScreenshotHarness(compose).show { TabHost(host, installers) }
        says("Notifications, 1 unread")
        assertEquals(1, server.reads)

        compose.onNodeWithTag("day-nudges").performClick()
        compose.waitForIdle()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        assertEquals("not while the sheet is open", 1, server.reads)
        server.list = server.list.copy(unread = 0)
        compose.onNodeWithTag("done").performClick()
        compose.waitForIdle()
        assertEquals(2, server.reads)
        says("Notifications")

        server.list = server.list.copy(unread = 4)
        server.refusedList = AppError.Network(interrupted = false)
        compose.runOnIdle { model.read() }
        says("Notifications")
        server.refusedList = null
        compose.runOnIdle { model.read() }
        says("Notifications, 4 unread")
    }

    @Test
    fun `a change the server takes after the sheet has closed is counted`() {
        ScreenshotHarness(compose).show { TabHost(host, installers) }
        says("Notifications, 1 unread")
        server.list = server.list.copy(unread = 0)
        compose.runOnIdle { bus.changed(DataScope.Nudges) }
        says("Notifications")
    }
}
