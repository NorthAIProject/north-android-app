package com.fernandocorreia.khepri.feature.wellbeing.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Rule

/** What the screenshot tests of this feature share. */
abstract class WellbeingShots {
    @get:Rule val compose = createComposeRule()

    protected val shots = ScreenshotHarness(compose)
    protected val offline = AppError.Network(interrupted = false)

    protected fun show(content: @Composable () -> Unit) = shots.show(content)

    /** Light, dark, then large Portuguese text. */
    protected fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        large("${name}_2x_pt_pt")
    }

    protected fun large(name: String) {
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture(name)
        shots.language = "en"
        shots.fontScale = 1f
    }

    protected fun tap(tag: String) =
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)

    protected fun scrollTo(tag: String) {
        compose.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo()
    }
}
