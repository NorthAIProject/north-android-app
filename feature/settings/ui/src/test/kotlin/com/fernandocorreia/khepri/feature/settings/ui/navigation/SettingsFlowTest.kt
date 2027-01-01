package com.fernandocorreia.khepri.feature.settings.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.FakeTourFlags
import com.fernandocorreia.khepri.feature.settings.ui.appearanceChoice
import com.fernandocorreia.khepri.feature.settings.ui.exportAccount
import com.fernandocorreia.khepri.feature.settings.ui.settings.SettingsViewModel
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * More and Settings through the real `TabHost` and `SettingsEntries`, beside a stand-in for the check-ins feature's
 * section: rows, the deep link, Back, Show Me Around and the More tab tapped again.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SettingsFlowTest {
    @get:Rule val compose = createComposeRule()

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
    private val tour = GuidedTour(FakeTourFlags(), CoroutineScope(Dispatchers.Unconfined))
    private val unread =
        object : CrewUnread {
            override val counts = MutableStateFlow(UnreadCounts())

            override fun refresh() = Unit
        }
    private val entries =
        SettingsEntries(navigator, unread) {
            viewModel {
                SettingsViewModel(
                    LoadProfile(FakeSettingsRepository()),
                    SignOutAction {},
                    tour,
                    navigator,
                    ReviewPrompter(FakeReviewStore(), Clock.systemUTC(), CoroutineScope(Dispatchers.Unconfined)),
                    appearanceChoice(FakeSettingsRepository()),
                    exportAccount(),
                    createSavedStateHandle(),
                    FakeDataChangeBus(),
                    AppVersion("1.0", 1),
                )
            }
        }
    private val checkIns =
        object : EntryInstaller {
            override val sections: Map<String, @Composable () -> Unit> =
                mapOf("check-ins" to { Text("check-ins section", Modifier.testTag("check-ins-section")) })
        }

    private fun show() {
        compose.setContent {
            KhepriTheme {
                TabHost(host, setOf(entries, checkIns), unported = { Text("unported", Modifier.testTag("unported")) })
            }
        }
        compose.runOnIdle { host.select(AppTab.More) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.onNodeWithTag("section-back").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `a section another feature draws opens it, and one not built yet lands on the placeholder`() {
        show()
        tap("more-row-check-ins")
        compose.onNodeWithTag("check-ins-section").assertIsDisplayed()
        assertEquals(listOf(Route.TabRoot(AppTab.More), Route.Section("check-ins")), host.stack(AppTab.More))
        compose.runOnIdle { navigator.pop() }
        tap("more-row-goals")
        compose.onNodeWithTag("unported").assertIsDisplayed()
    }

    @Test
    fun `settings opens from its row and from the link, and Back returns to More`() {
        show()
        tap("more-row-settings")
        compose.onNodeWithTag("settings-screen").assertIsDisplayed()
        back()
        compose.onNodeWithTag("more-screen").assertIsDisplayed()
        assertEquals(listOf(Route.TabRoot(AppTab.More)), host.stack(AppTab.More))
        compose.runOnIdle { host.select(AppTab.Today) }
        compose.runOnIdle { navigator.open("khepri://settings") }
        compose.waitForIdle()
        assertEquals(AppTab.More, host.selected)
        compose.onNodeWithTag("settings-screen").assertIsDisplayed()
    }

    @Test
    fun `what is unread in the crews is on their row, as it changes`() {
        show()
        val row = compose.onNodeWithTag("more-row-crews")
        row.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.runOnIdle { unread.counts.value = UnreadCounts(4) }
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unread: 4"))
    }

    @Test
    fun `Show Me Around leaves Settings for More under the tour`() {
        show()
        tap("more-row-settings")
        tap("show-me-around")
        assertEquals(listOf(Route.TabRoot(AppTab.More)), host.stack(AppTab.More))
        assertEquals(true, tour.current.value != null)
    }

    @Test
    fun `the More tab tapped again goes back to the top`() {
        show()
        compose.onNodeWithTag("more-row-settings").performScrollTo()
        compose.onNodeWithTag("more-row-plan-week").assertIsNotDisplayed()
        compose.runOnIdle { host.select(AppTab.More) }
        compose.waitForIdle()
        compose.onNodeWithTag("more-row-plan-week").assertIsDisplayed()
    }
}
