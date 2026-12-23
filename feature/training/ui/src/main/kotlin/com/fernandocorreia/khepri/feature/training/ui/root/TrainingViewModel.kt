package com.fernandocorreia.khepri.feature.training.ui.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.staleness
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.usecase.FollowPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshTraining
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * iOS `TrainingScreen`, cache first. One refresh runs at a time; a change made during one asks for one more after it.
 * The next session is opened from the newest plan the server gives within [PATIENCE_MS], else from what is stored.
 */
@HiltViewModel
class TrainingViewModel
@Inject
constructor(
    private val observe: ObserveTraining,
    private val refresh: RefreshTraining,
    private val follow: FollowPlan,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val error = MutableStateFlow<AppError?>(null)
    private val busy = MutableStateFlow(false)
    private var refreshing: Job? = null
    private var again = false
    private var opening: Job? = null

    val state: StateFlow<TrainingUiState> =
        combine(observe(), error, busy, ::render)
            .onStart { launchRefresh(rerun = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TrainingUiState())

    init {
        viewModelScope.launch { bus.reloads(DataScope.Training).collect { launchRefresh(rerun = true) } }
    }

    fun onEvent(event: TrainingEvent) {
        when (event) {
            TrainingEvent.Refresh -> {
                busy.value = true
                launchRefresh(rerun = false)
            }
            TrainingEvent.Reload -> launchRefresh(rerun = false)
            TrainingEvent.Left -> opening?.cancel()
            is TrainingEvent.OpenNext -> openNext(event.start)
            is TrainingEvent.Follow -> followPlan(event.planId)
            else -> navigator.push(event.route() ?: return)
        }
    }

    private fun TrainingEvent.route(): Route? =
        when (this) {
            is TrainingEvent.OpenDay -> Route.TrainingDay(index)
            is TrainingEvent.OpenSession -> Route.PlanSession(session.planId, session.dayIndex, session.weekday)
            TrainingEvent.EditWeek -> Sheet.WeekEditor
            TrainingEvent.NewPlan -> Sheet.NewPlan
            TrainingEvent.ImportPlan -> Sheet.PlanImport(PlanKind.Workout)
            TrainingEvent.OpenLibrary -> Route.ExerciseLibrary()
            TrainingEvent.OpenMuscles -> Route.Muscles
            TrainingEvent.OpenHistory -> Route.ActivityHistory
            else -> null
        }

    private fun launchRefresh(rerun: Boolean) {
        if (refreshing?.isActive == true) {
            if (rerun) again = true
            return
        }
        refreshing = viewModelScope.launch {
            do {
                again = false
                error.value = (refresh() as? Outcome.Err)?.error?.takeUnless { it is AppError.SignedOut }
            } while (again)
            busy.value = false
        }
    }

    /** What it answers, a failure included, is in the plan's notice. */
    private fun followPlan(planId: String) {
        busy.value = true
        viewModelScope.launch {
            follow(planId)
            if (refreshing?.isActive != true) busy.value = false
        }
    }

    private fun openNext(start: Boolean) {
        opening?.cancel()
        opening = viewModelScope.launch {
            busy.value = true
            launchRefresh(rerun = false)
            val round = refreshing
            withTimeoutOrNull(PATIENCE_MS) { round?.join() }
            if (shown()?.plan == null) round?.join()
            val next = shown()?.nextSession() ?: return@launch
            navigator.push(Route.PlanSession(next.planId, next.dayIndex, next.weekday))
            if (start && next.hasExercises) {
                navigator.open(AppDestination.PlanWorkout(next.planId, next.dayIndex, next.weekday))
            }
        }
    }

    private suspend fun shown(): Training? = observe().first()?.value

    /** The week decides which is next; the plan's own days do when there is no week. */
    private fun Training.nextSession(): NextSession? {
        val plan = plan ?: return null
        val session = week?.next
        val index = plan.nextDayIndex
        return when {
            session != null -> NextSession(session.planId, session.dayIndex, session.weekday, session.exerciseCount > 0)
            index != null -> {
                val day = plan.days[index]
                NextSession(plan.id, index, day.weekday, day.exercises.isNotEmpty())
            }
            else -> null
        }
    }

    private class NextSession(
        val planId: String,
        val dayIndex: Int,
        val weekday: String,
        val hasExercises: Boolean,
    )

    private fun render(cached: Cached<Training>?, error: AppError?, busy: Boolean): TrainingUiState =
        when {
            cached != null -> {
                // A storage error shows the server's answer from memory: nothing on screen is out of date.
                val failed = (cached.refreshError ?: error)?.takeUnless { it is AppError.Storage }
                TrainingUiState(
                    Loadable.Content(cached.value, refreshing = busy),
                    failed?.let { staleness(it, cached.fetchedAt, clock) },
                )
            }
            error != null && !busy -> TrainingUiState(Loadable.Failed(error))
            else -> TrainingUiState()
        }

    internal companion object {
        const val PATIENCE_MS = 3_000L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
