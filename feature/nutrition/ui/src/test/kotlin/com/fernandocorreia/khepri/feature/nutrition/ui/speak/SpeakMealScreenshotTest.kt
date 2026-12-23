package com.fernandocorreia.khepri.feature.nutrition.ui.speak

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.ui.NutritionShots
import com.fernandocorreia.khepri.feature.nutrition.ui.OnBackground
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SpeakMealScreenshotTest : NutritionShots() {
    @Test
    fun `say a meal`() {
        var state by mutableStateOf(previewSpokenMeal)
        shots.show { OnBackground { SpeakMealContent(state, onEvent = {}) } }
        everyVariant("speak_meal")
        state = state.copy(choosing = 1)
        shots.captureScreen("speak_meal_choosing")
        state = SpeakMealUiState()
        shots.capture("speak_meal_empty")
        state = SpeakMealUiState(text = "good morning", foods = emptyList())
        shots.capture("speak_meal_nothing_found")
        state = SpeakMealUiState(text = "two eggs", error = offline)
        shots.capture("speak_meal_failed")
    }
}
