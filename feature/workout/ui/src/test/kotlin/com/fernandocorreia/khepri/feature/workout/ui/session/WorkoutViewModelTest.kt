package com.fernandocorreia.khepri.feature.workout.ui.session

import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.feature.workout.domain.model.RecapExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.ui.FakeUnits
import com.fernandocorreia.khepri.feature.workout.ui.Gym
import com.fernandocorreia.khepri.feature.workout.ui.fullBody
import com.fernandocorreia.khepri.feature.workout.ui.offline
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val gym = Gym(scope, dispatcher)
    private val reviews = FakeReviewStore()
    private val drawing = ExerciseArtwork(24, listOf("M12 2L22 22H2Z"), credit = "")
    private var recap: Outcome<WorkoutRecap> = Outcome.Err(offline)
    private lateinit var model: WorkoutViewModel

    private val state
        get() = model.state.value

    private val workout: Workout
        get() = requireNotNull(state.workout)

    private val ask = ScreenAsk.BeginWorkout("plan-1", 0, "Monday")

    @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun open(vararg events: WorkoutEvent) {
        val detail = ExerciseDetail("goblet-squat", "Goblet squat", emptyList(), emptyList(), art = drawing)
        model =
            WorkoutViewModel(
                gym.holder,
                { Outcome.Ok(detail) },
                { recap },
                ReviewPrompter(reviews, gym.clock, scope.backgroundScope),
                gym.navigator,
                gym.clock,
                FakeUnits(imperial = true),
            )
        scope.backgroundScope.launch { model.state.collect {} }
        scope.backgroundScope.launch { model.times.collect {} }
        does(*events)
    }

    private fun does(vararg events: WorkoutEvent) {
        events.forEach(model::onEvent)
        scope.runCurrent()
    }

    private fun later(by: Duration) {
        scope.advanceTimeBy(by.toMillis())
        scope.runCurrent()
    }

    private fun log(entry: SetEntry = SetEntry(20.0, 8)) {
        requireNotNull(gym.holder.session.value).completeSet(entry)
        scope.runCurrent()
    }

    @Test
    fun `an ask starts the day once, and the screen shown again starts nothing`() = scope.runTest {
        open(WorkoutEvent.Begin(ask), WorkoutEvent.Shown)
        assertEquals(fullBody, workout.day)
        assertEquals(drawing, state.art)
        assertTrue(state.imperial)
        does(WorkoutEvent.Shown)
        assertEquals(1, gym.days.asked.size)
        assertTrue(gym.navigator.closed.isEmpty())
    }

    @Test
    fun `restored with no workout it closes itself, and starts nothing`() = scope.runTest {
        open(WorkoutEvent.Shown)
        assertEquals(listOf<Route>(Route.Workout), gym.navigator.closed)
        assertTrue(gym.days.asked.isEmpty())
        assertNull(gym.holder.session.value)
    }

    @Test
    fun `restored after a kill it shows the workout left under way`() = scope.runTest {
        gym.store.saved = Workout(fullBody, gym.clock.instant().minusSeconds(600), completedSets = 1, setNumber = 2)
        open(WorkoutEvent.Shown)
        assertEquals(2, workout.setNumber)
        assertEquals(Duration.ofSeconds(600), model.times.value.moving)
        assertTrue(gym.navigator.closed.isEmpty())
    }

    @Test
    fun `a day that cannot be read says why, and Try Again asks for the same one`() = scope.runTest {
        gym.days.answer = Outcome.Err(offline)
        open(WorkoutEvent.Begin(ask), WorkoutEvent.Shown)
        assertEquals(WorkoutUiState(imperial = true, error = offline), state)
        gym.days.answer = Outcome.Ok(fullBody)
        does(WorkoutEvent.Retry)
        assertNull(state.error)
        assertEquals("Full body", workout.day.focus)
        assertEquals(List(2) { Triple("plan-1", 0, "Monday") }, gym.days.asked)
    }

    @Test
    fun `a sign-out while it opens says nothing`() = scope.runTest {
        gym.days.answer = Outcome.Err(AppError.SignedOut)
        open(WorkoutEvent.Begin(ask))
        assertNull(state.error)
    }

    @Test
    fun `the set is entered before it counts, and not while paused or resting`() = scope.runTest {
        open(WorkoutEvent.Begin(ask))
        does(WorkoutEvent.EnterSet)
        assertEquals(listOf<Route>(Sheet.SetEntry(0)), gym.navigator.pushed)
        assertEquals(0, workout.completedSets)
        does(WorkoutEvent.PauseOrResume, WorkoutEvent.EnterSet)
        assertTrue(workout.isPaused)
        does(WorkoutEvent.PauseOrResume)
        log()
        does(WorkoutEvent.EnterSet)
        assertEquals(1, gym.navigator.pushed.size)
        does(WorkoutEvent.SkipRest, WorkoutEvent.EnterSet)
        assertEquals(Sheet.SetEntry(1), gym.navigator.pushed.last())
    }

    @Test
    fun `the rest counts down by the second and the moving time up, both still while paused`() = scope.runTest {
        open(WorkoutEvent.Begin(ask))
        later(Duration.ofMillis(10_400))
        assertEquals(WorkoutTimes(Duration.ofSeconds(10)), model.times.value)
        log()
        assertEquals(Duration.ofSeconds(90), model.times.value.rest)
        later(Duration.ofSeconds(1))
        assertEquals(WorkoutTimes(Duration.ofSeconds(11), Duration.ofSeconds(89)), model.times.value)
        does(WorkoutEvent.LongerRest)
        assertEquals(Duration.ofSeconds(104), model.times.value.rest)
        does(WorkoutEvent.PauseOrResume)
        later(Duration.ofSeconds(30))
        assertEquals(Duration.ofSeconds(11), model.times.value.moving)
        does(WorkoutEvent.PauseOrResume)
        later(Duration.ofSeconds(104))
        assertNull(model.times.value.rest)
        assertEquals(WorkoutPhase.Working, workout.phase)
    }

    @Test
    fun `How To opens the exercise, and one outside the catalog has none`() = scope.runTest {
        open(WorkoutEvent.Begin(ask))
        does(WorkoutEvent.HowTo)
        assertEquals(listOf<Route>(Sheet.Exercise("goblet-squat")), gym.navigator.pushed)
        log()
        does(WorkoutEvent.SkipRest)
        log()
        does(WorkoutEvent.HowTo)
        assertEquals("Push-up", workout.current?.name)
        assertNull(state.art)
        assertEquals(1, gym.navigator.pushed.size)
    }

    @Test
    fun `a finished workout the server took is a success once, with the server's recap`() = scope.runTest {
        val server = WorkoutRecap("40 minutes, 1 set.", listOf(RecapExercise("Goblet squat", 1, 160.0)))
        recap = Outcome.Ok(server)
        open(WorkoutEvent.Begin(ask))
        log()
        does(WorkoutEvent.Finish)
        assertEquals(server, state.recap)
        assertEquals(1, reviews.stored.value.successCount)
        assertEquals(setOf("firstWorkout"), reviews.stored.value.milestones)
        does(WorkoutEvent.SeeProgress)
        assertEquals(listOf<Route>(Route.Workout), gym.navigator.closed)
        assertEquals(listOf<AppDestination>(AppDestination.Tab(AppTab.Progress)), gym.navigator.opened)
        assertNull(gym.holder.session.value)
        assertTrue(workout.isOver, "it stays drawn while it slides away")
    }

    @Test
    fun `one the server did not take is no success, and the phone's recap stands`() = scope.runTest {
        gym.timer.stop = Outcome.Err(offline)
        recap = Outcome.Ok(WorkoutRecap("not this one", emptyList()))
        open(WorkoutEvent.Begin(ask))
        log()
        does(WorkoutEvent.Finish)
        assertNull(state.recap?.sentence)
        assertEquals(listOf("Goblet squat"), state.recap?.exercises?.map { it.name })
        assertEquals(0, reviews.stored.value.successCount)
    }

    @Test
    fun `a discarded workout closes the screen and is gone`() = scope.runTest {
        open(WorkoutEvent.Begin(ask))
        does(WorkoutEvent.Discard)
        assertEquals(listOf<Route>(Route.Workout), gym.navigator.closed)
        assertNull(gym.holder.session.value)
    }
}
