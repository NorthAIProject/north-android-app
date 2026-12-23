package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.domain.model.recap
import com.fernandocorreia.khepri.feature.workout.domain.repository.WorkoutRecaps
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutSession
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * iOS `WorkoutSessionView` and its summary. The workout belongs to [WorkoutHolder] and goes on without this screen; one
 * is started only when a [ScreenAsk.BeginWorkout] says so. The screen restored with nothing to show closes itself.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel
@Inject
constructor(
    private val holder: WorkoutHolder,
    private val catalog: ExerciseCatalog,
    private val recaps: WorkoutRecaps,
    private val reviews: ReviewPrompter,
    private val navigator: Navigator,
    private val clock: Clock,
    units: AccountUnits,
) : ViewModel() {
    private val error = MutableStateFlow<AppError?>(null)

    /** The drawing, and the slug it is of. */
    private val art = MutableStateFlow<Pair<String, ExerciseArtwork>?>(null)

    /** The server's recap, and the timed session it is of. */
    private val recap = MutableStateFlow<Pair<String, WorkoutRecap>?>(null)
    private var asked: ScreenAsk.BeginWorkout? = null
    private var opening: Job? = null

    /** Keeps the last one while the screen slides away after the holder has let go of it. */
    private val workout: Flow<Workout> = holder.session.flatMapLatest { it?.workout ?: emptyFlow() }

    val state: StateFlow<WorkoutUiState> =
        combine(workout.map<Workout, Workout?> { it }.onStart { emit(null) }, error, art, recap, units.imperial) {
                workout,
                error,
                art,
                recap,
                imperial ->
                WorkoutUiState(
                    workout = workout,
                    art = art?.takeIf { it.first == workout?.current?.catalogSlug }?.second,
                    recap = workout?.finishedRecap(recap),
                    imperial = imperial == true,
                    error = error,
                )
            }
            .onStart { viewModelScope.launch { units.refresh() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WorkoutUiState())

    val times: StateFlow<WorkoutTimes> =
        workout
            .flatMapLatest(::ticking)
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), WorkoutTimes())

    init {
        viewModelScope.launch {
            workout
                .map { it.current?.takeIf { exercise -> exercise.hasArt }?.catalogSlug }
                .distinctUntilChanged()
                .collectLatest { slug -> if (slug != null) draw(slug) }
        }
        viewModelScope.launch {
            workout.mapNotNull { it.savedAs }.distinctUntilChanged().collectLatest { saved(it) }
        }
        viewModelScope.launch {
            workout.first { it.phase == WorkoutPhase.Discarded }
            close()
        }
    }

    fun onEvent(event: WorkoutEvent) {
        when (event) {
            WorkoutEvent.Shown -> if (asked == null && opening == null) pickUp()
            is WorkoutEvent.Begin -> {
                asked = event.ask
                begin(event.ask)
            }
            WorkoutEvent.Retry -> asked?.let(::begin)
            WorkoutEvent.Close -> close()
            WorkoutEvent.SeeProgress -> {
                close()
                navigator.open(AppDestination.Tab(AppTab.Progress))
            }
            else -> holder.session.value?.let { during(it, event) }
        }
    }

    private fun during(session: WorkoutSession, event: WorkoutEvent) {
        val workout = session.workout.value
        when (event) {
            WorkoutEvent.Foreground -> session.onForeground()
            WorkoutEvent.PauseOrResume -> if (workout.isPaused) session.unpause() else session.pause()
            WorkoutEvent.EnterSet ->
                if (workout.phase == WorkoutPhase.Working && !workout.isPaused) {
                    navigator.push(Sheet.SetEntry(workout.logged.size))
                }
            WorkoutEvent.LongerRest -> session.extendRest(LONGER_REST)
            WorkoutEvent.SkipRest -> session.endRest()
            WorkoutEvent.HowTo -> workout.current?.catalogSlug?.let { navigator.push(Sheet.Exercise(it)) }
            WorkoutEvent.Finish -> session.finish()
            WorkoutEvent.Discard -> session.discard()
            else -> Unit
        }
    }

    private fun begin(ask: ScreenAsk.BeginWorkout) {
        opening?.cancel()
        error.value = null
        opening = viewModelScope.launch {
            val answer = holder.start(ask.planId, ask.dayIndex, ask.weekday)
            error.value = (answer as? Outcome.Err)?.error?.takeUnless { it is AppError.SignedOut }
        }
    }

    private fun pickUp() {
        opening = viewModelScope.launch {
            holder.restore()
            if (holder.session.value == null) navigator.close(Route.Workout)
        }
    }

    private fun close() {
        navigator.close(Route.Workout)
        holder.close()
    }

    private suspend fun draw(slug: String) {
        val drawing = (catalog.exercise(slug) as? Outcome.Ok)?.value?.art
        if (drawing != null) art.value = slug to drawing
    }

    /** The server has the finished workout: only then is it a success, and only then does it have a recap. */
    private suspend fun saved(sessionId: String) {
        reviews.recordSuccess()
        reviews.recordMilestone(once = "firstWorkout")
        val answer = recaps.recap(sessionId) as? Outcome.Ok
        // One recorded after the fact does not know its sets; the phone does.
        if (answer != null && answer.value.exercises.isNotEmpty()) recap.value = sessionId to answer.value
    }

    private fun ticking(workout: Workout): Flow<WorkoutTimes> = flow {
        while (true) {
            val now = clock.instant()
            emit(WorkoutTimes.of(workout, now))
            if (workout.isPaused || workout.isOver) return@flow
            delay(workout.untilNextSecond(now))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        val LONGER_REST: Duration = Duration.ofSeconds(15)
    }
}

/** The timed session a finished workout was recorded as; null until the server says it is complete. */
private val Workout.savedAs: String?
    get() = recorded?.takeIf { phase is WorkoutPhase.Finished && it.status == RecordedSession.Status.Completed }?.id

private fun Workout.finishedRecap(server: Pair<String, WorkoutRecap>?): WorkoutRecap? =
    when {
        phase !is WorkoutPhase.Finished -> null
        server != null && server.first == savedAs -> server.second
        else -> recap()
    }

/** Milliseconds until the moving time or the rest shows another second. */
private fun Workout.untilNextSecond(now: Instant): Long {
    val moving = MS_PER_SECOND - movingTime(now).toMillis().mod(MS_PER_SECOND)
    val rest = restEndsAt?.let { Duration.between(now, it).toMillis().mod(MS_PER_SECOND) } ?: MS_PER_SECOND
    return minOf(moving, if (rest == 0L) MS_PER_SECOND else rest)
}

private const val MS_PER_SECOND = 1_000L
