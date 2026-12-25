package com.fernandocorreia.khepri.feature.progress.ui.goals.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadGoal
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `GoalDetailView`. What is changed waits until the goal is read again, so what shows is always the server's. The
 * milestone being typed survives process death.
 */
@HiltViewModel(assistedFactory = GoalViewModel.Factory::class)
class GoalViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.Goal,
    private val load: LoadGoal,
    private val changeGoal: ChangeGoal,
    private val deleteGoal: DeleteGoal,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<GoalDetail>?>(null)

    /** Grows with each change announced: a read that began before one is out of date, and another follows it. */
    private var changes = 0

    /** What [changes] was when the last read that counted began. */
    private var landed = 0

    /** What was changed since the last read, still pending. */
    private val unread = mutableSetOf<String>()

    /** The goal is being deleted: a read that no longer finds it has nothing to say. */
    private var isLeaving = false
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(GoalUiState(milestone = saved[MILESTONE] ?: ""))
    val state: StateFlow<GoalUiState> =
        combine(own, page.state) { own, page -> own.copy(page = page, now = clock.instant()) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                own.value.copy(now = clock.instant()),
            )

    init {
        viewModelScope.launch {
            bus.reloads(DataScope.Goals).collect {
                changes++
                page.reload()
            }
        }
    }

    fun onEvent(event: GoalEvent) {
        when (event) {
            is GoalEvent.Show -> own.update { it.copy(overlay = event.overlay) }
            is GoalEvent.PickStatus -> pick(event.status)
            is GoalEvent.Mark -> change(GoalChange.MarkMilestone(event.id, event.done), event.id)
            is GoalEvent.Type -> type(event.milestone)
            GoalEvent.AddMilestone -> if (own.value.canAdd) add(own.value.milestone)
            is GoalEvent.DeleteMilestone -> change(GoalChange.DeleteMilestone(event.id), event.id)
            GoalEvent.Delete -> delete()
            GoalEvent.Refresh -> {
                own.update { it.copy(refusal = null) }
                page.refresh()
            }
            GoalEvent.Back -> navigator.close(route)
            GoalEvent.Edit,
            GoalEvent.AddNote,
            is GoalEvent.EditMilestone -> {
                own.update { it.copy(overlay = null) }
                event.sheet()?.let(navigator::push)
            }
        }
    }

    private fun GoalEvent.sheet(): Sheet? =
        when (this) {
            GoalEvent.AddNote -> Sheet.GoalNote(route.id)
            is GoalEvent.EditMilestone ->
                Sheet.EditMilestone(route.id, milestone.id, milestone.title, milestone.due?.toString())
            else ->
                held.value?.value?.run {
                    Sheet.GoalForm(goal.id, goal.title, motivation, success, goal.category, goal.due?.toString())
                }
        }

    private suspend fun read(): Outcome<Unit> {
        val before = changes
        val answer = load(route.id)
        if (before != changes) return Outcome.Ok(Unit)
        landed = before
        own.update { it.copy(pending = it.pending - unread) }
        unread.clear()
        return when (answer) {
            is Outcome.Ok -> {
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> if (isLeaving) Outcome.Ok(Unit) else answer.also { forgetIfGone(it.error) }
        }
    }

    /** A goal deleted elsewhere is not kept on screen: nothing done to it would work. */
    private fun forgetIfGone(error: AppError) {
        if (error is AppError.NotFound) held.value = null
    }

    private fun type(text: String) {
        saved[MILESTONE] = text
        own.update { it.copy(milestone = text) }
    }

    /** What was [typed] goes once it is in, unless something else was typed meanwhile. */
    private fun add(typed: String) =
        change(GoalChange.AddMilestone(typed), GoalUiState.NEW_MILESTONE) {
            if (own.value.milestone == typed) type("")
        }

    private fun pick(status: GoalStatus) {
        own.update { it.copy(overlay = null) }
        if (status != held.value?.value?.goal?.status) {
            change(GoalChange.SetStatus(status), GoalUiState.GOAL, GoalPart.Goal)
        }
    }

    /**
     * Makes [change] unless the same [key] is still being changed; the key stays pending until the goal is read again.
     * A refusal keeps the page, and has it read again too.
     */
    private fun change(
        change: GoalChange,
        key: String,
        part: GoalPart = GoalPart.Milestones,
        onDone: () -> Unit = {},
    ) {
        if (key in own.value.pending) return
        own.update { it.copy(pending = it.pending + key, refusal = null) }
        val before = changes
        viewModelScope.launch {
            val answer = changeGoal(route.id, change)
            val error = (answer as? Outcome.Err)?.error
            if (error == null) {
                onDone()
                // The announcement has the goal read again; that may have ended already.
                if (landed > before) own.update { it.copy(pending = it.pending - key) } else unread += key
                return@launch
            }
            if (error !is AppError.Network) page.reload()
            // What is gone already is what a removal asked for.
            val isGone = change is GoalChange.DeleteMilestone && error is AppError.NotFound
            val refusal = error.shown()?.takeUnless { isGone }?.let { GoalRefusal(part, it) }
            own.update { it.copy(pending = it.pending - key, refusal = refusal) }
        }
    }

    /** The page closes once the goal is gone, and stays with the reason when it is not. */
    private fun delete() {
        if (GoalUiState.GOAL in own.value.pending) return
        isLeaving = true
        own.update { it.copy(pending = it.pending + GoalUiState.GOAL, refusal = null, overlay = null) }
        viewModelScope.launch {
            val error = (deleteGoal(route.id) as? Outcome.Err)?.error
            if (error == null || error is AppError.NotFound) {
                navigator.close(route)
                return@launch
            }
            isLeaving = false
            val refusal = error.shown()?.let { GoalRefusal(GoalPart.Goal, it) }
            own.update { it.copy(pending = it.pending - GoalUiState.GOAL, refusal = refusal) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.Goal): GoalViewModel
    }

    private companion object {
        const val MILESTONE = "goal-milestone"
    }
}
