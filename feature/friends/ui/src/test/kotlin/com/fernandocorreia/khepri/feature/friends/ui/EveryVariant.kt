package com.fernandocorreia.khepri.feature.friends.ui

import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness

/** Light, dark, then large Portuguese text. */
internal fun ScreenshotHarness.everyVariant(name: String) {
    capture(name)
    appearance = Appearance.Dark
    capture("${name}_dark")
    appearance = Appearance.Light
    language = "pt-PT"
    fontScale = 2f
    capture("${name}_2x_pt_pt")
    language = "en"
    fontScale = 1f
}
