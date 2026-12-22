package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.MonthSteps
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.NOVEMBER
import com.fernandocorreia.khepri.feature.progress.ui.OCTOBER
import com.fernandocorreia.khepri.feature.progress.ui.WEEKS
import com.fernandocorreia.khepri.feature.progress.ui.balance
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.body
import com.fernandocorreia.khepri.feature.progress.ui.changes
import com.fernandocorreia.khepri.feature.progress.ui.emptyBalance
import com.fernandocorreia.khepri.feature.progress.ui.emptyBody
import com.fernandocorreia.khepri.feature.progress.ui.emptyChanges
import com.fernandocorreia.khepri.feature.progress.ui.noPlan
import com.fernandocorreia.khepri.feature.progress.ui.plan
import com.fernandocorreia.khepri.feature.progress.ui.strength
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal fun <T> loaded(value: T): StatsBlock<T> = StatsBlock(Loadable.Content(value))

internal fun failed(error: AppError): StatsBlock<Nothing> = StatsBlock(Loadable.Failed(error))

/** The window is as tall as the whole page, so one picture shows every section. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingStatsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val content =
        TrainingStatsUiState(
            changes = loaded(changes()),
            month = NOVEMBER,
            steps = MonthSteps(OCTOBER, null),
            plan = loaded(plan()),
            strength = loaded(strength()),
            balance = loaded(balance()),
            body = loaded(body()),
        )
    private var screen by mutableStateOf(content)

    private fun show() = shots.show { TrainingStatsContent(screen, onEvent = {}) }

    @Test
    @Config(qualifiers = TALL)
    fun `content in both appearances and Portuguese`() {
        show()
        shots.capture("training_stats_content_light")
        shots.appearance = Appearance.Dark
        shots.capture("training_stats_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("training_stats_content_pt_pt")
    }

    @Test
    @Config(qualifiers = TALLER)
    fun `content at large text`() {
        show()
        shots.fontScale = 2f
        shots.capture("training_stats_content_2x")
    }

    @Test
    @Config(qualifiers = TALL)
    fun `an earlier week, the running week and imperial units`() {
        show()
        screen =
            content.copy(
                pickedWeek = WEEKS[0],
                strength = loaded(strength(units = StatsUnits.Imperial)),
                body = loaded(body().copy(units = StatsUnits.Imperial)),
            )
        shots.capture("training_stats_earlier_week_imperial")
        screen = content.copy(pickedWeek = WEEKS[3])
        shots.capture("training_stats_running_week")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `the first screenful`() {
        show()
        shots.capture("training_stats_top")
        screen = content.copy(plan = content.plan.copy(refreshError = AppError.Network(interrupted = false)))
        shots.capture("training_stats_refresh_failed")
    }

    @Test
    @Config(qualifiers = MIDDLE)
    fun `loading, empty, failed and not on the server`() {
        show()
        screen = TrainingStatsUiState()
        shots.capture("training_stats_loading")
        screen =
            content.copy(
                changes = loaded(emptyChanges),
                plan = loaded(noPlan),
                strength = loaded(strength(lifts = emptyList())),
                balance = loaded(emptyBalance),
                body = loaded(emptyBody),
            )
        shots.capture("training_stats_empty")
        val offline = failed(AppError.Network(interrupted = false))
        screen =
            TrainingStatsUiState(
                changes = offline,
                plan = failed(AppError.Server(500, "The numbers are resting.", null)),
                strength = offline,
                balance = failed(AppError.NotFound(null)),
                body = offline,
            )
        shots.capture("training_stats_failed")
        val missing = failed(AppError.NotFound(null))
        screen = TrainingStatsUiState(missing, null, null, missing, missing, missing, null, missing)
        shots.capture("training_stats_unavailable")
    }

    private companion object {
        const val PHONE = "w360dp-h800dp-xhdpi"
        const val MIDDLE = "w360dp-h1200dp-xhdpi"
        const val TALL = "w360dp-h4200dp-xhdpi"
        const val TALLER = "w360dp-h7600dp-xhdpi"
    }
}
