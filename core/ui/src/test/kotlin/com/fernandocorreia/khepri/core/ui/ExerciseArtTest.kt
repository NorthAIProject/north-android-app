package com.fernandocorreia.khepri.core.ui

import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ExerciseArtTest {
    @get:Rule val compose = createComposeRule()

    /** The left half filled, then the right half. */
    private val halves = ExerciseArtwork(10, listOf("M0 0H5V10H0Z", "M5 0H10V10H5Z"), credit = "")
    private var playing by mutableStateOf(true)
    private var stillPhone by mutableStateOf(false)

    private fun show(art: ExerciseArtwork) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides stillPhone) {
                KhepriTheme {
                    ExerciseArt(
                        art,
                        Modifier.size(40.dp).testTag("art").background(ComposeColor.White),
                        playing = playing,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /** Which of the two halves is drawn. */
    private fun shown(): String {
        val image = compose.onNodeWithTag("art").captureToImage().asAndroidBitmap()
        fun inked(x: Int) = image.getPixel(x, image.height / 2) != Color.WHITE
        return listOfNotNull("left".takeIf { inked(image.width / 4) }, "right".takeIf { inked(image.width * 3 / 4) })
            .joinToString(" and ")
    }

    private fun step(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.mainClock.advanceTimeByFrame()
    }

    @Test
    fun `the poses take turns, one every beat`() {
        show(halves)
        assertEquals("left", shown())
        step(BEAT_MS + SETTLED_MS)
        assertEquals("right", shown())
        step(BEAT_MS)
        assertEquals("left", shown())
    }

    @Test
    fun `stopped, or on a phone without animations, it rests on the first pose`() {
        show(halves)
        step(BEAT_MS + SETTLED_MS)
        compose.runOnUiThread { playing = false }
        step(SETTLED_MS)
        assertEquals("left", shown())
        compose.runOnUiThread {
            playing = true
            stillPhone = true
        }
        step(BEAT_MS + SETTLED_MS)
        assertEquals("left", shown())
    }

    @Test
    fun `a frame that does not parse is left out and the others stay`() {
        val odd = ExerciseArtwork(10, listOf("M0 0H5V10H0Z", "not a path", "", "M0 0L5", "M0 0L1e 2"), credit = "")
        assertEquals(1, odd.poses().size)
        assertEquals(0, halves.copy(size = 0).poses().size)
    }

    @Test
    fun `a shape begun from the end of another is where it belongs`() {
        // The second shape begins at 2,2 from the start of the first, not from the last point drawn.
        val pose = ExerciseArtwork(10, listOf("M0 0h4v4h-2zm2 2h1v1h-1z"), credit = "").poses().single()
        assertEquals(Rect(0f, 0f, 4f, 4f), pose.getBounds())
    }

    private companion object {
        const val SETTLED_MS = 300L
    }
}
