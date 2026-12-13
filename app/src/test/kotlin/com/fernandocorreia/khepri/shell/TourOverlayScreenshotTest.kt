package com.fernandocorreia.khepri.shell

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TourOverlayScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = ScreenshotHarness(compose)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tour = GuidedTour(FakeTourFlags(), scope)
    private var selected by mutableStateOf(AppTab.Today)

    @After fun tearDown() = scope.cancel()

    @Test
    fun `the callout over Today, and a step with no anchor`() {
        shots.show {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                GuidedTourHost(tour, selected, atRoot = true, covered = false, onSelect = { selected = it }) {
                    FakeTabs(selected, onTap = {})
                }
            }
        }
        shots.capture("tour_today")
        shots.appearance = Appearance.Dark
        shots.capture("tour_today_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("tour_today_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("tour_today_pt_pt")
        shots.language = "en"
        // FakeTabs draws no Coach anchor, as AI turned off leaves none: the whole screen dims.
        tour.advance(TourStep.Today)
        shots.capture("tour_coach_no_anchor")
    }
}
