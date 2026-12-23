package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.ui.NutritionShots
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class BodyAndGoalScreenshotTest : NutritionShots() {
    @Test
    fun `body and goal`() {
        var state by mutableStateOf(previewBodyAndGoal)
        shots.show { BodyAndGoalContent(state, onEvent = {}) }
        everyVariant("body_and_goal")
        compose.onNodeWithTag("macro-goal").performScrollTo()
        everyVariant("body_and_goal_result")
        state = state.copy(open = BodyMenu.Activity)
        shots.captureScreen("body_and_goal_activity")
        state = state.copy(open = BodyMenu.Born)
        shots.captureScreen("body_and_goal_born")
        val options = (state.page.content as Loadable.Content).value.options
        state =
            BodyAndGoalUiState(
                PageState(Loadable.Content(BodyAndGoal(options))),
                BodyForm(154.0, 67.0, LocalDate.of(1996, 10, 14), imperial = true, isChanged = true),
                failed = BodyAndGoalUiState.Failed(BodyWrite.Measurements, offline),
            )
        shots.capture("body_and_goal_unmeasured")
        state = BodyAndGoalUiState(PageState(Loadable.Failed(offline)))
        shots.capture("body_and_goal_failed")
        state = BodyAndGoalUiState()
        shots.capture("body_and_goal_loading")
    }
}
