package com.fernandocorreia.khepri.feature.training.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.ReminderAccess
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.LoadPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveTraining
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshTraining
import com.fernandocorreia.khepri.feature.training.ui.components.Thumbnails
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * iOS `DayView`: a day of the followed plan, to train and to edit, or of another saved one, to train. Every edit names
 * the version on screen, so one made over a plan that has since changed is refused rather than applied to another day.
 */
@HiltViewModel(assistedFactory = DayViewModel.Factory::class)
class DayViewModel
@AssistedInject
constructor(
    @Assisted private val target: DayTarget,
    private val observe: ObserveTraining,
    private val refresh: RefreshTraining,
    private val load: LoadPlan,
    private val edit: EditPlan,
    private val navigator: Navigator,
    @AccountClock private val clock: Clock,
    catalog: ExerciseCatalog,
    reminders: WorkoutReminders,
    access: ReminderAccess,
) : ViewModel() {
    private val thumbnails = Thumbnails(catalog, viewModelScope)

    /** Why there is no plan to show, when nothing is stored or the other plan could not be read. */
    private val error = MutableStateFlow<AppError?>(null)
    private var refreshing: Job? = null
    private var loading: Job? = null
    private var starting: Job? = null

    val state: StateFlow<DayUiState> =
        combine(observe(), error, thumbnails.drawn, reminders.choice) { cached, error, art, choice ->
                val training = cached?.value
                DayUiState(
                    page(training, error),
                    training?.notice,
                    training?.isEditing == true,
                    art,
                    choice.leadMinutes.takeIf { choice.enabled && access.read().notifications },
                )
            }
            .onStart { launchRefresh() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DayUiState())

    init {
        // A session of a plan that is neither followed nor read yet: the week reads those it can.
        viewModelScope.launch {
            observe().collect { cached -> cached?.value?.let { if (plan(it) == null) launchLoad(it) } }
        }
    }

    fun onEvent(event: DayEvent) {
        when (event) {
            DayEvent.Back -> navigator.pop()
            DayEvent.Retry -> retry()
            DayEvent.Reload -> launchRefresh()
            DayEvent.StartWhenReady -> startWhenReady()
            DayEvent.Left -> starting?.cancel()
            is DayEvent.Open -> navigator.push(Sheet.Exercise(event.slug))
            is DayEvent.WantArt -> thumbnails.want(event.slug)
            else -> (state.value.page as? DayPage.Content)?.let { act(event, it) }
        }
    }

    private fun act(event: DayEvent, shown: DayPage.Content) {
        val day = target.dayIndex
        when (event) {
            DayEvent.StartWorkout -> startWorkout(shown)
            DayEvent.MarkDone ->
                (shown.week as? InWeek.Open)?.let { navigator.push(Sheet.MarkDone(it.date.toString())) }
            DayEvent.Add -> navigator.push(Sheet.ExercisePicker(shown.planId, day))
            is DayEvent.Swap -> navigator.push(Sheet.ExercisePicker(shown.planId, day, event.index))
            is DayEvent.Prescribe -> navigator.push(Sheet.Prescription(shown.planId, day, event.index))
            is DayEvent.StartAt -> change(shown, PlanEdit.StartTime(day, event.time))
            is DayEvent.Move -> change(shown, PlanEdit.Move(day, event.index, event.up))
            is DayEvent.Remove -> change(shown, PlanEdit.Remove(day, event.index))
            else -> Unit
        }
    }

    /** What it answers, a failure included, is in the plan and its notice. */
    private fun change(shown: DayPage.Content, change: PlanEdit) {
        if (shown.isFollowed) viewModelScope.launch { edit(shown.planId, change) }
    }

    private fun startWorkout(shown: DayPage.Content) {
        if (shown.day.exercises.isEmpty()) return
        navigator.open(AppDestination.PlanWorkout(shown.planId, target.dayIndex, shown.weekday))
    }

    private fun startWhenReady() {
        starting?.cancel()
        starting = viewModelScope.launch {
            val page = state.first { it.page is DayPage.Content || it.page == DayPage.Gone }.page
            (page as? DayPage.Content)?.let(::startWorkout)
        }
    }

    private fun retry() {
        error.value = null
        launchRefresh()
        viewModelScope.launch { observe().first()?.value?.let { if (plan(it) == null) launchLoad(it) } }
    }

    private fun launchRefresh() {
        if (refreshing?.isActive == true) return
        refreshing = viewModelScope.launch {
            (refresh() as? Outcome.Err)?.let { if (observe().first() == null) error.value = it.error }
        }
    }

    private fun launchLoad(training: Training) {
        val planId = target.planIn(training) ?: return
        if (loading?.isActive == true || error.value != null) return
        loading = viewModelScope.launch { error.value = (load(planId) as? Outcome.Err)?.error }
    }

    private fun plan(training: Training): Plan? =
        if (target.planId == null) training.plan else target.planIn(training)?.let(training::detail)

    private fun page(training: Training?, error: AppError?): DayPage {
        val plan = training?.let(::plan)
        val day = plan?.days?.getOrNull(target.dayIndex)
        val isMissing = training != null && (plan != null || target.planId == null)
        return when {
            plan != null && day != null -> content(training, plan, day)
            isMissing -> DayPage.Gone
            error != null && error !is AppError.SignedOut -> DayPage.Failed(error)
            else -> DayPage.Loading
        }
    }

    private fun content(training: Training, plan: Plan, day: PlanDay): DayPage.Content {
        val weekday = target.weekday ?: day.weekday
        val session = training.scheduled(plan.id, target.dayIndex, weekday)
        return DayPage.Content(
            planId = plan.id,
            planName = plan.name,
            weekday = weekday,
            day = day,
            isFollowed = training.isFollowed(plan.id),
            usualStart = plan.usualStart,
            week =
                when {
                    session == null -> null
                    session.completed -> InWeek.Completed
                    session.canMarkDone(clock) -> InWeek.Open(session.date)
                    else -> null
                },
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(target: DayTarget): DayViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The version to show and to edit: the one opened may have been replaced since. Null for the followed plan. */
private fun DayTarget.planIn(training: Training): String? = planId?.let { training.planOf(it, dayIndex, weekday) }
