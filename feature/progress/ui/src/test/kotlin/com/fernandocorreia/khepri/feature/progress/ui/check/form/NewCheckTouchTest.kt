package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The form under a finger and a keyboard. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewCheckTouchTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var state by mutableStateOf(previewPhotosStep)

    private val box: FaceBox
        get() = checkNotNull(state.masks[Pose.Front]?.place).box

    private fun show() = shots.show {
        Surface(color = KhepriTheme.colors.card, contentColor = KhepriTheme.colors.cardForeground) {
            NewCheckContent(state, ::onEvent, hasCamera = true, onUnlock = {})
        }
    }

    private fun onEvent(event: NewCheckEvent) {
        if (event !is NewCheckEvent.MoveBox) return
        val frame = checkNotNull(state.masks[event.pose])
        val place = frame.place?.let { it.copy(box = it.box.moved(event.dx, event.dy)) }
        state = state.copy(masks = state.masks + (event.pose to frame.copy(place = place)))
    }

    private fun touchBox(gesture: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag(BOX).performTouchInput(gesture)
        compose.waitForIdle()
    }

    private fun topOfBox() = compose.onNodeWithTag(BOX).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `a swipe that starts on the box scrolls the page and leaves the face covered`() {
        show()
        compose.onNodeWithTag(BOX).performScrollTo()
        val before = box
        val top = topOfBox()
        touchBox {
            down(center)
            repeat(STEPS) { moveBy(Offset(0f, -UP)) }
            up()
        }
        assertEquals(before, box)
        assertNotEquals(top, topOfBox())
    }

    @Test
    fun `the box moves once it is held, by as much as the finger does, and the page stays`() {
        show()
        compose.onNodeWithTag(BOX).performScrollTo()
        val before = box
        val photo = compose.onNodeWithTag("preview-front").fetchSemanticsNode()
        touchBox { down(center) }
        // The finger rests: nothing but the clock moves.
        compose.mainClock.advanceTimeBy(LONG_PRESS_MS)
        assertEquals(before, box)
        shots.capture("new_check_face_held")
        touchBox {
            repeat(STEPS) { moveBy(Offset(ACROSS, UP)) }
            up()
        }
        assertEquals(before.x + STEPS * ACROSS / photo.size.width, box.x, CLOSE)
        assertEquals(before.y + STEPS * UP / photo.size.height, box.y, CLOSE)
        assertEquals(photo.positionInRoot, compose.onNodeWithTag("preview-front").fetchSemanticsNode().positionInRoot)
    }

    @Test
    fun `the keyboard goes from each number to the next`() {
        state = previewNewCheck
        show()
        compose.onNodeWithTag("progress-height").performScrollTo().performClick()
        FIELDS.zipWithNext().forEach { (field, next) ->
            compose.onNodeWithTag(field).performImeAction()
            compose.onNodeWithTag(next).assertIsFocused()
        }
    }

    private companion object {
        const val BOX = "face-box-front"
        const val LONG_PRESS_MS = 1_000L
        const val STEPS = 8
        const val UP = 12f
        const val ACROSS = 6f
        const val CLOSE = 0.001
        val FIELDS = listOf("progress-height", "progress-weight", "progress-waist", "progress-neck")
    }
}
