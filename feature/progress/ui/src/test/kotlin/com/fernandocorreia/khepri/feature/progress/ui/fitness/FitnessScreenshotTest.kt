package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.WorkoutKind
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FitnessScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    @Test
    @Config(qualifiers = "w360dp-h2100dp-xhdpi")
    fun `everything there is`() {
        shots.show { FitnessContent(previewFitness, onEvent = {}) }
        shots.capture("fitness")
        shots.appearance = Appearance.Dark
        shots.language = "pt-PT"
        shots.capture("fitness_dark_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h3600dp-xhdpi")
    fun `at twice the text size`() {
        shots.fontScale = 2f
        shots.show { FitnessContent(previewFitness, onEvent = {}) }
        shots.capture("fitness_2x")
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-xhdpi")
    fun `empty, waiting, failed, and a phone with no Health Connect`() {
        var state by mutableStateOf(previewFitnessEmpty)
        shots.show { FitnessContent(state, onEvent = {}) }
        shots.capture("fitness_empty")
        state = previewFitnessEmpty.copy(sync = FitnessSync(refused = true, syncing = true))
        shots.capture("fitness_nothing_allowed")
        state = FitnessUiState(isAvailable = true, previewToday)
        shots.capture("fitness_loading")
        val failed = Loadable.Failed(AppError.Network(interrupted = false))
        state = FitnessUiState(true, previewToday, StatsBlock(failed), StatsBlock(failed))
        shots.capture("fitness_failed")
        val stale = AppError.Network(interrupted = false)
        state =
            previewFitness.copy(
                movement = previewFitness.movement.copy(refreshError = stale),
                body = previewFitness.body.copy(refreshError = stale),
            )
        shots.capture("fitness_stale")
        state = previewFitness.copy(isAvailable = false, movement = StatsBlock())
        shots.capture("fitness_unavailable")
        state = state.copy(sync = FitnessSync(canInstall = true))
        shots.capture("fitness_install")
    }

    @Test
    @Config(qualifiers = "w360dp-h2400dp-xhdpi")
    fun `every kind of workout has its name and picture`() {
        val one = previewReading.snapshot.workouts.first()
        shots.show {
            Column {
                WorkoutKind.entries.chunked(5).forEach { kinds ->
                    RecentWorkouts(
                        kinds.map { one.copy(id = it.name, kind = it) },
                        thisWeek = 0,
                        zone = previewReading.zone,
                        onSeeAll = {},
                    )
                }
            }
        }
        shots.capture("fitness_kinds")
    }
}
