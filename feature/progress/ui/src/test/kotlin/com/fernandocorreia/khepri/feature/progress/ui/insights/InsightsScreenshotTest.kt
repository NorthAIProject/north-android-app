package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.ui.WINDOWS
import com.fernandocorreia.khepri.feature.progress.ui.emptySummary
import com.fernandocorreia.khepri.feature.progress.ui.health
import com.fernandocorreia.khepri.feature.progress.ui.recovery
import com.fernandocorreia.khepri.feature.progress.ui.stats.failed
import com.fernandocorreia.khepri.feature.progress.ui.stats.loaded
import com.fernandocorreia.khepri.feature.progress.ui.summary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InsightsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val content =
        InsightsUiState(
            summary = loaded(summary()),
            health = loaded(health()),
            recovery = recovery(),
            windows = WINDOWS,
        )
    private var screen by mutableStateOf(content)

    private fun show() = shots.show { InsightsContent(screen, onEvent = {}) }

    @Test
    @Config(qualifiers = TALL)
    fun `content in both appearances and Portuguese`() {
        show()
        shots.capture("insights_content_light")
        shots.appearance = Appearance.Dark
        shots.capture("insights_content_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("insights_content_pt_pt")
    }

    @Test
    @Config(qualifiers = TALLER)
    fun `content at large text`() {
        show()
        shots.fontScale = 2f
        shots.capture("insights_content_2x")
    }

    @Test
    @Config(qualifiers = MIDDLE)
    fun `loading, empty, failed and another window on its way`() {
        show()
        screen = InsightsUiState()
        shots.capture("insights_loading")
        screen = InsightsUiState(summary = loaded(emptySummary()), health = loaded(emptyList()), windows = WINDOWS)
        shots.capture("insights_empty")
        val offline = AppError.Network(interrupted = false)
        screen = InsightsUiState(summary = failed(offline), health = failed(offline), windows = WINDOWS)
        shots.capture("insights_failed")
        screen =
            content.copy(
                health = failed(offline),
                recovery = null,
                summary = content.summary.copy(refreshError = offline),
            )
        shots.capture("insights_health_failed")
    }

    private companion object {
        const val MIDDLE = "w360dp-h1500dp-xhdpi"
        const val TALL = "w360dp-h2240dp-xhdpi"
        const val TALLER = "w360dp-h4000dp-xhdpi"
    }
}
