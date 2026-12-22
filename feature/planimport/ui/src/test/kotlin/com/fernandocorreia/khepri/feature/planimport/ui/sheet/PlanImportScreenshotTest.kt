package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanMacros
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanOverage
import com.fernandocorreia.khepri.feature.planimport.ui.source.PlanSourceSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The reviews are drawn in a window as tall as the whole draft, so one picture shows every row. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanImportScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var screen by mutableStateOf(PlanImportUiState())
    private val workout = PlanImportUiState(ImportPage.Workout(previewWorkout))
    private val meal =
        PlanImportUiState(
            ImportPage.Meal(previewMeal),
            notes = listOf(ImportNote.TwoPlans, ImportNote.Unread("The plan on page 3 could not be read.")),
            isLast = false,
        )

    private fun show(state: PlanImportUiState) {
        screen = state
        shots.show { PlanImportContent(screen, onEvent = {}, onChoose = {}) }
    }

    private fun captureVariants(name: String) {
        shots.capture("${name}_light")
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("${name}_pt_pt")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `the start, reading and a file that could not be read`() {
        compose.mainClock.autoAdvance = false
        show(PlanImportUiState(busy = ImportBusy.Reading))
        compose.mainClock.advanceTimeBy(500)
        shots.capture("plan_import_reading")
        compose.mainClock.autoAdvance = true
        screen = PlanImportUiState()
        shots.capture("plan_import_start")
        val locked = mapOf("file" to "This PDF is password-protected. Save a copy without the password.")
        screen = PlanImportUiState(problem = ImportProblem.Failed(AppError.FieldValidation("Invalid upload.", locked)))
        shots.capture("plan_import_failed")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `a workout plan`() {
        show(workout)
        captureVariants("plan_import_workout")
    }

    @Test
    @Config(qualifiers = TALLER)
    fun `a workout plan at large text`() {
        show(workout)
        shots.fontScale = 2f
        shots.capture("plan_import_workout_2x")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `a workout plan with a repeated weekday, once refused`() {
        val repeated = previewWorkout.copy(days = previewWorkout.days.map { it.copy(weekday = "Monday") })
        show(
            PlanImportUiState(
                ImportPage.Workout(repeated),
                notes = listOf(ImportNote.OtherKind(PlanKind.Workout)),
                problem = ImportProblem.Failed(AppError.Network(interrupted = false)),
            )
        )
        shots.capture("plan_import_workout_repeated_day")
    }

    @Test
    @Config(qualifiers = TALLER)
    fun `a meal plan`() {
        show(meal)
        captureVariants("plan_import_meal")
    }

    @Test
    @Config(qualifiers = TALLEST)
    fun `a meal plan at large text`() {
        show(meal)
        shots.fontScale = 2f
        shots.capture("plan_import_meal_2x")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `one day eaten every day, an own carb share and no target`() {
        val day = previewMeal.days[1]
        val draft =
            previewMeal.copy(
                planType = MealDraft.CUSTOM,
                customCarbPct = 35.5,
                hasTarget = false,
                everyDay = true,
                days = listOf(day),
            )
        show(PlanImportUiState(ImportPage.Meal(draft)))
        shots.capture("plan_import_meal_every_day")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `a plan over its target`() {
        val target = PlanMacros(1600.0, 140.0, 78.0, 60.0)
        val day = PlanOverage.Day(1, target, target.copy(carbG = 94.0, fatG = 62.0), PlanMacros(0.0, 0.0, 16.0, 2.0))
        screen = meal.copy(overage = PlanOverage(canConfirm = true, days = listOf(day)))
        shots.show {
            PlanImportContent(screen, onEvent = {}, onChoose = {})
            ImportDialogs(screen, onEvent = {})
        }
        shots.captureScreen("plan_import_over_target")
        screen = meal.copy(overage = PlanOverage(canConfirm = false, days = listOf(day)))
        shots.captureScreen("plan_import_over_target_easy")
        screen = workout.copy(confirmsDiscard = true)
        shots.captureScreen("plan_import_discard")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `where the plan comes from`() {
        shots.show {
            PlanImportContent(screen, onEvent = {}, onChoose = {})
            PlanSourceSheet(hasCamera = true, onPick = {}, onDismiss = {})
        }
        shots.captureScreen("plan_import_sources")
    }

    private companion object {
        const val PHONE = "w360dp-h800dp-xhdpi"
        const val TALL = "w360dp-h2000dp-xhdpi"
        const val TALLER = "w360dp-h3600dp-xhdpi"
        const val TALLEST = "w360dp-h5200dp-xhdpi"
    }
}
