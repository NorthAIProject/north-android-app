package com.fernandocorreia.khepri.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h200dp-xhdpi")
class TabBarScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    @Test
    fun `what is unread in the crews is on More`() {
        var unread by mutableIntStateOf(12)
        shots.show {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                TabBar(AppTab.Today, onSelect = {}, unread)
            }
        }
        shots.capture("tab_bar_unread")
        val more = compose.onNodeWithTag("tab-more")
        more.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unread: 12"))
        unread = 1_200
        shots.capture("tab_bar_unread_many")
        unread = 0
        more.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun `a label never breaks, whatever the font size and language`() {
        shots.show {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                TabBar(AppTab.Today, onSelect = {})
            }
        }
        shots.capture("tab_bar")
        shots.appearance = Appearance.Dark
        shots.capture("tab_bar_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("tab_bar_2x")
        shots.language = "pt-PT"
        shots.capture("tab_bar_2x_pt_pt")
    }
}
