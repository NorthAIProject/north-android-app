package com.fernandocorreia.khepri.feature.settings.ui.more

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
class MoreScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    @Test
    fun `the rows, the top and the end, in each setting`() {
        shots.show { MoreScreen(onOpen = {}, crewUnread = 2) }
        shots.capture("more")
        shots.appearance = Appearance.Dark
        shots.capture("more_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("more_2x")
        compose.onNodeWithTag("more-row-settings").performScrollTo()
        shots.capture("more_2x_end")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("more_pt_pt")
    }
}
