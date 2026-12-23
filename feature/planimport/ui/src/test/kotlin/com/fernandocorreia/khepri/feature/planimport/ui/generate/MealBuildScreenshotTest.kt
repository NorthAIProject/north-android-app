package com.fernandocorreia.khepri.feature.planimport.ui.generate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportBusy
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.ImportProblem
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportUiState
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MealBuildScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    @Test
    fun `build with AI`() {
        val answered = MealBuildUiState(MealBuildForm(exclusions = "dairy, peanuts"), hasTarget = true)
        var state by mutableStateOf(answered.copy(review = PlanImportUiState(busy = ImportBusy.Building)))
        compose.mainClock.autoAdvance = false
        shots.show { MealBuildContent(state, onEvent = {}) }
        compose.mainClock.advanceTimeBy(500)
        shots.capture("meal_build_building")
        compose.mainClock.autoAdvance = true
        state = answered
        shots.capture("meal_build")
        shots.appearance = Appearance.Dark
        shots.capture("meal_build_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("meal_build_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
        val declined = AppError.Server(503, "The coach could not build a plan that fits. Try again.", null)
        state = answered.copy(review = PlanImportUiState(problem = ImportProblem.Failed(declined)))
        shots.capture("meal_build_failed")
        state = MealBuildUiState(hasTarget = false)
        shots.capture("meal_build_no_target")
    }
}
