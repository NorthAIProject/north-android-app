package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class GoalOrderStepTest {
    @get:Rule val compose = createComposeRule()

    private val goals = mutableStateListOf<RankedGoal>()

    private var moves = 0

    private fun show(count: Int, long: Int? = null) {
        goals += List(count) { RankedGoal("$it", if (it == long) "Goal $it\n".repeat(6) else "Goal $it") }
        compose.setContent {
            KhepriTheme {
                GoalOrderStep(
                    goals.toList(),
                    onEvent = { event ->
                        moves++
                        val move = event as WeeklyReviewEvent.Move
                        val goal = goals.first { it.id == move.id }
                        goals -= goal
                        goals.add(move.place, goal)
                    },
                    Modifier.height(400.dp),
                )
            }
        }
    }

    private val order
        get() = goals.joinToString("") { it.id }

    /** Drags the handle of the row at [place] by [rows] rows, a little at a time as a finger does. */
    private fun drag(place: Int, rows: Float) =
        touch(place) {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop + 1))
            repeat(STEPS) { moveBy(Offset(0f, rows * height / STEPS)) }
            up()
        }

    private fun touch(place: Int, block: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag("weekly-goal-$place-handle", useUnmergedTree = true).performTouchInput(block)
        compose.waitForIdle()
    }

    @Test
    fun `a goal dragged down takes the place it is let go at`() {
        show(4)
        drag(0, rows = 2f)
        assertEquals("1203", order)
        compose.onNodeWithTag("weekly-goal-2").assertTextContains("Goal 0")
    }

    @Test
    fun `and up again`() {
        show(4)
        drag(3, rows = -3f)
        assertEquals("3012", order)
    }

    @Test
    fun `past a taller goal it changes places once`() {
        show(3, long = 1)
        drag(0, rows = 2f)
        assertEquals("102", order)
        assertEquals(1, moves)
        drag(1, rows = -2f)
        assertEquals("012", order)
        assertEquals(2, moves)
    }

    @Test
    fun `a nudge moves nothing`() {
        show(4)
        drag(1, rows = 0.2f)
        assertEquals("0123", order)
    }

    @Test
    fun `held at the edge, the list scrolls and the goal goes on down`() {
        show(20)
        touch(0) {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop + 1))
            repeat(STEPS) { moveBy(Offset(0f, 8f * height / STEPS)) }
        }
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertEquals("0", goals.last().id)
        compose.onNodeWithText("Goal 0").assertIsDisplayed()
    }

    @Test
    fun `TalkBack moves a goal by its actions, which end at the ends`() {
        show(3)
        val actions = { place: Int ->
            compose.onNodeWithTag("weekly-goal-$place").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        }
        assertEquals(listOf("Move Down"), actions(0).map { it.label })
        assertEquals(listOf("Move Up", "Move Down"), actions(1).map { it.label })
        assertEquals(listOf("Move Up"), actions(2).map { it.label })
        compose.runOnIdle { actions(2).single().action() }
        compose.waitForIdle()
        assertEquals("021", order)
    }

    private companion object {
        const val STEPS = 20
    }
}
