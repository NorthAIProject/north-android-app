package com.fernandocorreia.khepri.feature.nutrition.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.nutrition.ui.NutritionShots
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ScanMealScreenshotTest : NutritionShots() {
    private var state by mutableStateOf(previewScan)
    private val events = mutableListOf<ScanMealEvent>()

    private fun show() = shots.show { ScanMealContent(state, { events += it }, hasCamera = true) }

    @Test
    fun `a plate to correct`() {
        show()
        everyVariant("scan_meal")
        tap("scan-meal-remove-2")
        tap("scan-meal-add")
        assertEquals(listOf(ScanMealEvent.Remove(2), ScanMealEvent.Add), events)
        state = previewScan.copy(draft = previewScan.draft?.weigh(0, ""))
        compose.onNodeWithTag("scan-meal-add").assertIsNotEnabled()
        shots.capture("scan_meal_weight_missing")
    }

    @Test
    fun `before a photo, without a plate in it, failed and unavailable`() {
        state = previewScan.copy(draft = null)
        show()
        shots.capture("scan_meal_empty")
        state = state.copy(isChoosing = true)
        shots.captureScreen("scan_meal_choose")
        state = state.copy(isChoosing = false, problem = ScanProblem.NoFood)
        shots.capture("scan_meal_no_food")
        state = state.copy(problem = null, work = ScanWork.Scanning)
        shots.capture("scan_meal_reading")
        state = ScanMealUiState(work = null, error = offline)
        shots.capture("scan_meal_failed")
        state = ScanMealUiState(work = null)
        shots.capture("scan_meal_unavailable")
    }
}
