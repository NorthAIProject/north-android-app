package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignedInState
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
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * How the card sheet leaves: always, even when a drag takes it as it slides, and into the check-in sheet when its Check
 * in is tapped. The host closes the card and opens `Sheet.CheckInFlow` as `TodayViewModel` does, in the real `TabHost`;
 * the check-in sheet's content is a stand-in, as `:feature:checkins` is another feature.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DayCardSheetLeavingTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var sheet by mutableStateOf(DaySheet(openCard = DayCardKind.Streak, zone = ZoneOffset.UTC))
    private var taps = 0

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

    private fun onEvent(event: TodayEvent) {
        when (event) {
            TodayEvent.OpenCheckIn -> {
                sheet = sheet.copy(openCard = null)
                navigator.open(AppDestination.CheckInFlow)
            }
            TodayEvent.CloseCard -> sheet = sheet.copy(openCard = null)
            else -> Unit
        }
    }

    private val installers =
        setOf(
            object : EntryInstaller {
                override fun EntryProviderScope<Route>.install() {
                    screen<Sheet.CheckInFlow> { Box(Modifier.fillMaxWidth().height(400.dp).testTag("check-in-sheet")) }
                }

                override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Today to { Today() })
            }
        )

    @Composable
    private fun Today() {
        Column {
            Text("under the sheet", Modifier.testTag("under-sheet").clickable { taps++ })
            MyDaySection(Loadable.Content(day()), sheet, ::onEvent)
        }
    }

    private fun show() = shots.show { TabHost(host, installers) }

    private fun frames(count: Int) = repeat(count) { compose.mainClock.advanceTimeByFrame() }

    @Test
    fun `a drag that takes the card sheet as it slides away does not leave its window behind`() {
        show()
        compose.onNodeWithTag("day-sheet-streak").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        sheet = sheet.copy(openCard = null)
        frames(SLIDE_FRAMES)
        compose.onNodeWithTag("day-sheet-streak").performTouchInput {
            down(center)
            moveBy(Offset(0f, -DRAG_PX))
        }
        frames(SLIDE_FRAMES)
        compose.onNodeWithTag("day-sheet-streak").performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onAllNodes(hasTestTag("day-sheet-streak")).assertCountEquals(0)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onAllNodes(isRoot()).assertCountEquals(1)
        compose.onNodeWithTag("under-sheet").performClick()
        compose.runOnIdle { assertEquals(1, taps) }
    }

    @Test
    fun `the streak sheet's Check in hands over to the check-in sheet, one window at the end`() {
        show()
        compose.onNodeWithTag("day-sheet-check-in").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasTestTag("day-sheet-streak")).assertCountEquals(0)
        compose.onNodeWithTag("check-in-sheet").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onAllNodes(isRoot()).assertCountEquals(2)
        assertEquals(listOf(Route.TabRoot(AppTab.Today), Sheet.CheckInFlow), host.stack(AppTab.Today))
    }

    private companion object {
        const val SLIDE_FRAMES = 4
        const val DRAG_PX = 120f
    }
}
