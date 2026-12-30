package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDayTrends
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadYourWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.ObserveToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.RefreshToday
import com.fernandocorreia.khepri.feature.today.domain.usecase.StartFast
import com.fernandocorreia.khepri.feature.today.domain.usecase.StopFast
import com.fernandocorreia.khepri.feature.today.ui.FakeFitness
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayCards
import com.fernandocorreia.khepri.feature.today.ui.FakeTodayRepository
import com.fernandocorreia.khepri.feature.today.ui.MovableClock
import com.fernandocorreia.khepri.feature.today.ui.NOW
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.ZONE
import com.fernandocorreia.khepri.feature.today.ui.components.previewWeek
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.today as storedToday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Today tab through the real `TabHost`: tapped again, back to the top and reloaded; returned to, reloaded. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TodayReselectTest {
    @get:Rule val compose = createComposeRule()

    private val repository =
        FakeTodayRepository().apply {
            today.value = Cached(storedToday, NOW)
            day(TODAY).value = Cached(day(), NOW)
        }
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
    private val model by lazy {
        TodayViewModel(
            ObserveToday(repository),
            ObserveDay(repository),
            RefreshToday(repository),
            RefreshDay(repository),
            StartFast(repository, bus, immediateAccountWrites()),
            StopFast(repository, bus, immediateAccountWrites()),
            LoadDayTrends(repository),
            LoadYourWeek { Outcome.Ok(previewWeek) },
            FakeTodayCards().holder(bus),
            FakeFitness().reader(MovableClock(NOW, ZONE)),
            navigator,
            MovableClock(NOW, ZONE),
            bus,
            SavedStateHandle(),
        )
    }
    private val installers =
        setOf(
            object : EntryInstaller {
                override fun EntryProviderScope<Route>.install() = Unit

                override val roots: Map<AppTab, @Composable () -> Unit> =
                    mapOf(
                        AppTab.Today to
                            {
                                TodayScreen(
                                    viewModel = model,
                                    bell = {},
                                )
                            }
                    )

                // The coach's orb, as big as it is.
                override val floats: Map<AppTab, @Composable () -> Unit> =
                    mapOf(AppTab.Today to { Box(Modifier.size(60.dp).testTag("float")) })
            }
        )

    @Test
    fun `the tab tapped again goes back to the top and reloads`() {
        ScreenshotHarness(compose).show { TabHost(host, installers) }
        compose.onNodeWithTag("day-card-streak").performScrollTo()
        compose.onNodeWithTag("stat-check-in").assertIsNotDisplayed()
        val before = repository.todayRefreshes
        compose.runOnIdle { host.select(AppTab.Today) }
        compose.onNodeWithTag("stat-check-in").assertIsDisplayed()
        assertTrue(repository.todayRefreshes > before)
    }

    @Test
    fun `coming back from another tab reloads, as iOS does on appear`() {
        ScreenshotHarness(compose).show { TabHost(host, installers) }
        compose.onNodeWithTag("stat-check-in").assertIsDisplayed()
        compose.runOnIdle { host.select(AppTab.Coach) }
        compose.waitForIdle()
        val before = repository.todayRefreshes
        compose.runOnIdle { host.select(AppTab.Today) }
        compose.onNodeWithTag("stat-check-in").assertIsDisplayed()
        assertTrue(repository.todayRefreshes > before)
    }

    @Test
    fun `the last card scrolls clear of the orb`() {
        ScreenshotHarness(compose).show { TabHost(host, installers) }
        compose.onNodeWithTag("today-scroll").performTouchInput { repeat(20) { swipeUp() } }
        val float = compose.onNodeWithTag("float").getUnclippedBoundsInRoot()
        val last = compose.onNodeWithTag("my-day").getUnclippedBoundsInRoot()
        assertTrue("${last.bottom} under ${float.top}", last.bottom <= float.top)
    }
}
