package com.fernandocorreia.khepri.feature.crews.ui

import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness

/** Light, dark, then large Portuguese text. [shoot] is [ScreenshotHarness.captureScreen] for a window of its own. */
internal fun ScreenshotHarness.everyVariant(name: String, shoot: (String) -> Unit = ::capture) {
    shoot(name)
    appearance = Appearance.Dark
    shoot("${name}_dark")
    appearance = Appearance.Light
    language = "pt-PT"
    fontScale = 2f
    shoot("${name}_2x_pt_pt")
    language = "en"
    fontScale = 1f
}
