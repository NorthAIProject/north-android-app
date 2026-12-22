package com.fernandocorreia.khepri.feature.planimport.ui.root

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class PlanRootScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var kind by mutableStateOf(PlanKind.Workout)
    private var saved by mutableStateOf(emptyList<SavedPlans.Plan>())

    @Test
    fun `training and nutrition, before and after a save`() {
        shots.show { PlanRootContent(kind, saved, onImport = {}, onBack = {}) }
        shots.capture("plan_root_training")
        saved =
            listOf(
                SavedPlans.Plan(PlanKind.Meal, "Autumn cut", PlanKind.Workout),
                SavedPlans.Plan(PlanKind.Workout, "Strength, 2 days", PlanKind.Workout),
            )
        shots.capture("plan_root_training_saved")
        shots.appearance = Appearance.Dark
        shots.capture("plan_root_training_saved_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.language = "pt-PT"
        shots.capture("plan_root_training_saved_2x_pt_pt")
        shots.fontScale = 1f
        shots.language = "en"
        kind = PlanKind.Meal
        saved = listOf(SavedPlans.Plan(PlanKind.Meal, "", PlanKind.Meal))
        shots.capture("plan_root_nutrition_saved")
    }
}
