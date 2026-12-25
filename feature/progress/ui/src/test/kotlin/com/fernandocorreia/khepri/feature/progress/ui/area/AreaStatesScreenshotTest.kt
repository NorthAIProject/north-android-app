package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.Segment
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearContent
import com.fernandocorreia.khepri.feature.progress.ui.activityYear
import com.fernandocorreia.khepri.feature.progress.ui.bodyPage
import com.fernandocorreia.khepri.feature.progress.ui.emptyBody
import com.fernandocorreia.khepri.feature.progress.ui.lifted
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseContent
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseUiState
import com.fernandocorreia.khepri.feature.progress.ui.lifting
import com.fernandocorreia.khepri.feature.progress.ui.mindPage
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.sleepPage
import com.fernandocorreia.khepri.feature.progress.ui.spendPage
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import com.fernandocorreia.khepri.feature.progress.ui.trainingPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The areas with little or nothing to show, and the two pages they open. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AreaStatesScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var page by mutableStateOf<@Composable () -> Unit>({})

    private fun capture(name: String, state: AreaUiState) {
        page = { AreaContent(state, onEvent = {}) }
        shots.capture(name)
    }

    private fun empty(area: InsightsArea, page: AreaPage) = AreaUiState(area, "week", loaded(page))

    @Test
    @Config(qualifiers = "w360dp-h720dp-xhdpi")
    fun `loading, empty and failed`() {
        shots.show { page() }
        capture("area_loading", AreaUiState(InsightsArea.Body, "week"))
        capture("area_failed", AreaUiState(InsightsArea.Body, "week", failed(offline)))
        val noMind = mindPage().copy(0, null, null, 0, null, null)
        capture("area_mind_empty", empty(InsightsArea.Mind, noMind))
        val noSleep = sleepPage().copy(nights = emptyList())
        capture("area_sleep_empty", empty(InsightsArea.Sleep, noSleep))
        capture("area_cardio_empty", empty(InsightsArea.Cardio, NO_CARDIO))
        capture("area_patterns_empty", empty(InsightsArea.Patterns, PatternsPage(30, emptyList())))
        val noSpend = spendPage().copy("\$0.00", 0, 0, emptyList(), emptyList())
        capture("area_spend_empty", empty(InsightsArea.Spend, noSpend))
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `a new account's pages`() {
        shots.show { page() }
        val noTrend = loaded(emptyBody)
        capture("area_body_empty", empty(InsightsArea.Body, NO_BODY).copy(trend = noTrend))
        capture("area_progress_empty", empty(InsightsArea.Progress, NO_GOALS))
        capture("area_training_empty", empty(InsightsArea.Training, NO_TRAINING).copy(lifting = loaded(NO_LIFTING)))
        capture("area_nutrition_empty", empty(InsightsArea.Nutrition, NO_FOOD))
        val noCoach = CoachPage(0, 0, null, isCut = false, messages = null, highlights = emptyList())
        capture("area_coach_empty", empty(InsightsArea.Coach, noCoach))
    }

    @Test
    @Config(qualifiers = "w360dp-h1500dp-xhdpi")
    fun `a part that failed or has nothing leaves the page standing`() {
        shots.show { page() }
        val noWater = bodyPage().copy(water = null, sleep = null, habits = emptyList())
        capture(
            "area_body_trend_failed",
            empty(InsightsArea.Body, noWater).copy(range = "today", trend = failed(offline)),
        )
        val bare =
            trainingPage()
                .copy(
                    change = null,
                    plan = null,
                    lastWorkout = null,
                    burn = null,
                    kinds = emptyList(),
                    sessions = emptyList(),
                )
        val training = empty(InsightsArea.Training, bare)
        capture("area_training_lifting_failed", training.copy(lifting = failed(offline)))
        capture("area_training_no_sets", training.copy(lifting = loaded(lifting().copy(sets = 0))))
        capture("area_training_pounds", training.copy(lifting = loaded(lifting()), units = StatsUnits.Imperial))
    }

    @Test
    @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun `an activity's year`() {
        page = { ActivityYearContent("Running", PageUiState(loaded(activityYear())), onEvent = {}) }
        shots.show { page() }
        everyLook("activity_year")
        val none = activityYear().copy(sessions = 0)
        page = { ActivityYearContent("Running", PageUiState(loaded(none)), onEvent = {}) }
        shots.capture("activity_year_empty")
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `an exercise over the window`() {
        val state = LiftedExerciseUiState("Barbell Squat", PageUiState(loaded(lifted())))
        page = { LiftedExerciseContent(state, onEvent = {}) }
        shots.show { page() }
        everyLook("lifted_exercise")
        val dip = lifted().copy(bestWeightKg = 0.0, bestE1rmKg = 0.0, trend = emptyList())
        page = { LiftedExerciseContent(LiftedExerciseUiState("Dip", PageUiState(loaded(dip))), onEvent = {}) }
        shots.capture("lifted_exercise_no_estimate")
    }

    private fun everyLook(name: String) {
        shots.capture("${name}_light")
        shots.appearance = Appearance.Dark
        shots.language = "pt-PT"
        shots.capture("${name}_dark_pt_pt")
        shots.appearance = Appearance.Light
        shots.language = "en"
        shots.fontScale = 2f
        shots.capture("${name}_2x")
        shots.fontScale = 1f
    }

    private companion object {
        val NO_BODY = BodyPage(0, 0, null, null, water = null, sleep = null, adherence = 0, habits = emptyList())
        val NO_GOALS = GoalsPage(0, 0, 0, 0, emptyList(), listOf(Segment("Active", 0), Segment("Done", 0)), null)
        val NO_TRAINING =
            TrainingPage(0, "0m", 0.0, null, null, null, burn = null, kinds = emptyList(), sessions = emptyList())
        val NO_LIFTING = Lifting(0.0, 0.0, 0, 0, 0, emptyList(), emptyList(), emptyList(), emptyList())
        val NO_FOOD =
            NutritionPage(null, null, 0, 0, null, null, listOf(Segment("Protein", 0), Segment("Fat", 0)), emptyList())
        val NO_CARDIO =
            CardioPage(
                0,
                0,
                0.0,
                0.0,
                emptyList(),
                emptyList(),
                null,
                emptyList(),
                emptyList(),
                emptyList(),
                emptyList(),
            )
    }
}
