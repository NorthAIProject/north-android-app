package com.fernandocorreia.khepri.feature.friends.ui.profile

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedAwards
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.ui.everyVariant
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutContent
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsContent
import com.fernandocorreia.khepri.feature.friends.ui.workout.previewWorkout
import com.fernandocorreia.khepri.feature.friends.ui.workout.previewWorkouts
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A profile, all its workouts, and one of them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h900dp-xhdpi")
class ProfileScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) { content() }
    }

    @Test
    fun `somebody's profile`() {
        var state by mutableStateOf(previewProfile.shown())
        show { ProfileContent(state, onEvent = {}) }
        shots.everyVariant("profile")
        state = previewProfile.copy(isFollowing = true).shown().copy(error = offline)
        shots.capture("profile_following_refused")
        state =
            previewProfile
                .copy(isSelf = true, workouts = SharedWorkouts.None, awards = SharedAwards.None, challenge = null)
                .shown()
        shots.capture("profile_mine_empty")
        state =
            previewProfile
                .copy(
                    level = null,
                    workoutCount = null,
                    workouts = SharedWorkouts.Hidden,
                    awards = SharedAwards.Hidden,
                    challenge = null,
                )
                .shown()
        shots.capture("profile_private")
        state = state.copy(page = PageState(Loadable.Loading))
        shots.capture("profile_loading")
        state = state.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("profile_failed")
    }

    @Test
    fun `all their workouts`() {
        var state by mutableStateOf(previewWorkouts)
        show { ProfileWorkoutsContent(state, onEvent = {}) }
        shots.everyVariant("profile_workouts")
        state = previewWorkouts.copy(moreError = offline)
        shots.capture("profile_workouts_more_failed")
        state = state.copy(page = PageState(Loadable.Content(WorkoutPage(emptyList(), null, shared = false))))
        shots.capture("profile_workouts_private")
        state = state.copy(page = PageState(Loadable.Loading))
        shots.capture("profile_workouts_loading")
        state = state.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("profile_workouts_failed")
    }

    @Test
    fun `one workout`() {
        var state by mutableStateOf(previewWorkout)
        show { ProfileWorkoutContent(state, onEvent = {}) }
        shots.everyVariant("profile_workout")
        state = state.copy(page = PageState(Loadable.Loading))
        shots.capture("profile_workout_loading")
        state = state.copy(page = PageState(Loadable.Failed(offline)))
        shots.capture("profile_workout_failed")
    }
}
