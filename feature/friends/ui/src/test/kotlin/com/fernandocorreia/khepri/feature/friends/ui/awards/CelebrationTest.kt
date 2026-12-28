package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The celebration as a window of its own over the app. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CelebrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(CelebrationUiState(ZoneOffset.UTC))
    private val events = mutableListOf<CelebrationEvent>()

    private fun show(vararg awards: Award) {
        compose.setContent { KhepriTheme { CelebrationWindow(state) { events += it } } }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        state = state.copy(awards = awards.toList())
        compose.waitForIdle()
    }

    @Test
    fun `each award says it is in front once it is, and never before`() {
        show(previewStreak, previewFirstWorkout)
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        assertEquals(listOf<CelebrationEvent>(CelebrationEvent.InFront("streak_30")), events)
        compose.onNodeWithTag("celebration-pages").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("First Workout", substring = true).assertIsDisplayed()
        assertEquals(CelebrationEvent.InFront("workouts_1"), events.last())
    }

    @Test
    fun `its buttons say what was chosen`() {
        show(previewStreak)
        events.clear()
        compose.onNodeWithTag("celebration-profile").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("celebration-done").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(CelebrationEvent.ViewProfile, CelebrationEvent.Done), events)
    }

    @Test
    fun `Back is Done`() {
        show(previewStreak)
        events.clear()
        Espresso.pressBack()
        compose.waitForIdle()
        assertEquals(listOf<CelebrationEvent>(CelebrationEvent.Done), events)
    }
}
