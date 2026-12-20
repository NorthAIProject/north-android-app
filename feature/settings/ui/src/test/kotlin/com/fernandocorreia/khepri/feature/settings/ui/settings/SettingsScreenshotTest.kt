package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SettingsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    private fun end() {
        compose.onNodeWithTag("sign-out").performScrollTo()
    }

    @Test
    fun `the rows, the top and the end, in each setting`() {
        shots.show {
            SettingsContent(
                SettingsUiState("0.1.0 (1)", AccountLine("Ana Moreira", "ana.moreira@example.com"), askToRate = true),
                onEvent = {},
                onOpen = {},
                onBack = {},
            )
        }
        shots.capture("settings")
        end()
        shots.capture("settings_end")
        shots.appearance = Appearance.Dark
        shots.capture("settings_end_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("settings_2x_middle")
        end()
        shots.capture("settings_end_2x")
        shots.language = "pt-PT"
        shots.fontScale = 1f
        end()
        shots.capture("settings_end_pt_pt")
    }

    @Test
    fun `before the profile loads, and the sign-out confirmation`() {
        var state by mutableStateOf(SettingsUiState("0.1.0 (1)", askToRate = true))
        shots.show { SettingsContent(state, onEvent = {}, onOpen = {}, onBack = {}) }
        shots.capture("settings_loading")
        state = state.copy(confirmingSignOut = true)
        shots.captureScreen("settings_sign_out")
        shots.appearance = Appearance.Dark
        shots.captureScreen("settings_sign_out_dark")
    }
}
