package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsRange
import com.fernandocorreia.khepri.feature.progress.ui.curl
import com.fernandocorreia.khepri.feature.progress.ui.edited
import com.fernandocorreia.khepri.feature.progress.ui.repRecords
import com.fernandocorreia.khepri.feature.progress.ui.squat
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import com.fernandocorreia.khepri.feature.progress.ui.strength
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1100dp-xhdpi")
class LiftStatsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val content =
        LiftStatsUiState(
            "barbell-squat",
            "Barbell Squat",
            strength = loaded(strength()),
            recordsOpen = true,
            records = loaded(repRecords()),
        )
    private var screen by mutableStateOf(content)

    private fun show() = shots.show { LiftStatsContent(screen, onEvent = {}) }

    @Test
    fun `content in both appearances and Portuguese`() {
        show()
        shots.capture("lift_stats_content_light")
        shots.appearance = Appearance.Dark
        shots.capture("lift_stats_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("lift_stats_content_pt_pt")
    }

    @Test
    @Config(qualifiers = "w360dp-h2200dp-xhdpi")
    fun `content at large text`() {
        show()
        shots.fontScale = 2f
        shots.capture("lift_stats_content_2x")
    }

    @Test
    fun `plan changes close together lose their words, far apart they keep them`() {
        show()
        val renewed = edited.copy(date = edited.date.plusDays(5), RevisionKind.Generated, "New plan: Full Body")
        screen = content.copy(strength = loaded(strength(revisions = listOf(edited, renewed))), recordsOpen = false)
        shots.capture("lift_stats_plan_changes_close")
        val later = renewed.copy(date = edited.date.plusDays(17))
        screen = content.copy(strength = loaded(strength(revisions = listOf(edited, later))), recordsOpen = false)
        shots.capture("lift_stats_plan_changes_apart")
    }

    @Test
    fun `loading, empty, too short a window, failed and not on the server`() {
        show()
        screen = LiftStatsUiState("barbell-squat", "Barbell Squat")
        shots.capture("lift_stats_loading")
        screen =
            LiftStatsUiState(
                curl.key,
                curl.name,
                strength = loaded(strength()),
                recordsOpen = true,
                records = loaded(repRecords().copy(rows = emptyList())),
            )
        shots.capture("lift_stats_empty")
        val short = squat.copy(points = squat.points.takeLast(1))
        screen = content.copy(range = StatsRange.Month, strength = loaded(strength(listOf(short))), recordsOpen = false)
        shots.capture("lift_stats_short_window")
        screen = content.copy(strength = loaded(strength(listOf(curl))), recordsOpen = false)
        shots.capture("lift_stats_not_followed")
        val offline = failed(AppError.Network(interrupted = false))
        screen = content.copy(strength = offline, records = offline)
        shots.capture("lift_stats_failed")
        val missing = failed(AppError.NotFound(null))
        screen = content.copy(strength = missing, records = missing)
        shots.capture("lift_stats_unavailable")
    }
}
