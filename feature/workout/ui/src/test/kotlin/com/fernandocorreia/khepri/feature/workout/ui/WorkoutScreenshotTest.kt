package com.fernandocorreia.khepri.feature.workout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.workout.domain.model.BestSet
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.RecapExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.domain.model.recap
import com.fernandocorreia.khepri.feature.workout.ui.entry.SetEntryContent
import com.fernandocorreia.khepri.feature.workout.ui.entry.SetEntryEvent
import com.fernandocorreia.khepri.feature.workout.ui.entry.SetEntryUiState
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutContent
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutEvent
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutTimes
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutUiState
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class WorkoutScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val start = Instant.parse("2026-12-21T07:30:00Z")
    private val events = mutableListOf<WorkoutEvent>()
    private val times = WorkoutTimes(Duration.ofSeconds(754), Duration.ofSeconds(75))
    private val working =
        Workout(
            fullBody,
            start,
            setNumber = 2,
            completedSets = 1,
            logged = listOf(squat(0, 10.0, 12, SetKind.WarmUp), squat(1, 22.5, 8, rir = 2)),
        )
    private val finished =
        working.copy(
            phase = WorkoutPhase.Finished(start.plusSeconds(2_430)),
            completedSets = 3,
            recorded = RecordedSession("s1", "Strength training", RecordedSession.Status.Completed, 212.0),
        )

    private fun squat(set: Int, kg: Double, reps: Int, kind: SetKind = SetKind.Work, rir: Int? = null) =
        LoggedSet("$set", "goblet-squat", "Goblet squat", null, set, kg, reps, kind, rir, start, SetUpload.Pending)

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Composable
    private fun Screen(state: WorkoutUiState) {
        WorkoutContent(state, { times }, onEvent = { events += it })
    }

    private fun press(tag: String) {
        // Not a tap: a ripple would still be fading in the pictures.
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun `a set in hand, a rest, a pause`() {
        var state by mutableStateOf(WorkoutUiState(working))
        shots.show { Screen(state) }
        everyVariant("workout")
        press("set-done")
        assertEquals(listOf<WorkoutEvent>(WorkoutEvent.EnterSet), events)
        val resting = working.copy(phase = WorkoutPhase.Resting(start.plusSeconds(829)))
        state = WorkoutUiState(resting)
        everyVariant("workout_rest")
        state = WorkoutUiState(resting.copy(pause = Pause(start, Duration.ofSeconds(75))))
        shots.capture("workout_paused")
        compose.onNodeWithTag("rest-skip").assertIsNotEnabled()
        state = WorkoutUiState(working.copy(notice = WorkoutNotice.NotRecorded(offline), logged = emptyList()))
        shots.capture("workout_not_recorded")
    }

    @Test
    fun `being opened, and not opened`() {
        var state by mutableStateOf(WorkoutUiState())
        shots.show { Screen(state) }
        shots.capture("workout_opening")
        state = WorkoutUiState(error = offline)
        shots.capture("workout_failed")
    }

    @Test
    fun `End asks, and Keep Going answers nothing`() {
        shots.show { Screen(WorkoutUiState(working)) }
        press("workout-end")
        shots.captureScreen("workout_end")
        press("end-keep-going")
        assertEquals(emptyList<WorkoutEvent>(), events)
        press("workout-end")
        press("end-discard")
        assertEquals(listOf<WorkoutEvent>(WorkoutEvent.Discard), events)
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-xhdpi")
    fun `the summary, against last time and on its own`() {
        val server =
            WorkoutRecap(
                "40 minutes, 6 sets, 1,460 kg. Your squat is up.",
                listOf(
                    RecapExercise("Bench press", 3, 720.0, BestSet(60.0, 8), 76.0, 1.5, 690.0),
                    RecapExercise("Bent-over row, chest supported", 3, 740.0, BestSet(62.5, 8), 79.2),
                    RecapExercise("Goblet squat", 3, 400.0, BestSet(22.5, 6), 27.0, -2.0, 900.0),
                    RecapExercise("Push-up", 3, 0.0),
                ),
            )
        var state by mutableStateOf(WorkoutUiState(finished, recap = server))
        shots.show { Screen(state) }
        everyVariant("summary")
        press("summary-progress")
        assertEquals(listOf<WorkoutEvent>(WorkoutEvent.SeeProgress), events)
        val alone =
            finished.copy(
                recorded = null,
                notice = WorkoutNotice.NotStopped(offline),
                logged = finished.logged.map { it.copy(upload = SetUpload.Failed) },
            )
        state = WorkoutUiState(alone, recap = alone.recap(), imperial = true)
        shots.capture("summary_not_recorded")
        val bodyweight = finished.copy(logged = listOf(squat(1, 0.0, 12)))
        state = WorkoutUiState(bodyweight, recap = bodyweight.recap())
        shots.capture("summary_bodyweight")
    }

    @Test
    fun `a set being entered`() {
        val entered = mutableListOf<SetEntryEvent>()
        val form =
            SetEntryUiState(
                "Goblet squat",
                2,
                stepped = 22.5,
                reps = 8,
                rir = 2,
                suggestion = "You did 20 kg for 8 last time.",
                lastTime = listOf(PastSet(0, 10.0, 12, SetKind.WarmUp), PastSet(1, 20.0, 8), PastSet(2, 0.0, 15)),
                isLoaded = true,
            )
        var state by mutableStateOf(form)
        shots.show {
            Box(Modifier.background(KhepriTheme.colors.background)) { SetEntryContent(state, { entered += it }) }
        }
        everyVariant("set_entry")
        press("weight-more")
        press("log-set")
        assertEquals(listOf(SetEntryEvent.StepWeight(up = true), SetEntryEvent.Log), entered)
        state = form.copy(kind = SetKind.WarmUp, isBodyweight = true, rir = null)
        shots.capture("set_entry_warm_up")
        state = form.copy(typed = "6250")
        shots.capture("set_entry_too_heavy")
        compose.onNodeWithTag("log-set").assertIsNotEnabled()
    }
}
