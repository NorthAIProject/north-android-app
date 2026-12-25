package com.fernandocorreia.khepri.feature.progress.ui.goals.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.FormSave
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MilestoneUiState(
    val title: String,
    val day: DayChoice,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(title.isNotBlank(), saving, error)
}

sealed interface MilestoneEvent {
    data class Title(val text: String) : MilestoneEvent

    data class Day(val event: DayEvent) : MilestoneEvent

    data object Save : MilestoneEvent

    data object Cancel : MilestoneEvent
}

/** iOS `MilestoneSheet`. What was typed comes back after process death. */
@HiltViewModel(assistedFactory = MilestoneViewModel.Factory::class)
class MilestoneViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.EditMilestone,
    private val changeGoal: ChangeGoal,
    private val navigator: Navigator,
    clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(MilestoneUiState(saved[TITLE] ?: route.title, saved.day(DAY, route.due, LocalDate.now(clock))))
    val state: StateFlow<MilestoneUiState> = mutable.asStateFlow()

    fun onEvent(event: MilestoneEvent) {
        if (mutable.value.saving) return
        when (event) {
            is MilestoneEvent.Title -> edit { copy(title = event.text) }
            is MilestoneEvent.Day -> edit { copy(day = day.after(event.event)) }
            MilestoneEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            MilestoneEvent.Cancel -> navigator.close(route)
        }
    }

    private fun edit(change: MilestoneUiState.() -> MilestoneUiState) {
        mutable.update { it.change() }
        saved[TITLE] = mutable.value.title
        saved.keep(DAY, mutable.value.day)
    }

    private fun save(form: MilestoneUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val milestone = GoalChange.EditMilestone(route.milestoneId, form.title, form.day.chosen)
            when (val answer = changeGoal(route.goalId, milestone)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.EditMilestone): MilestoneViewModel
    }

    private companion object {
        const val TITLE = "milestone-title"
        const val DAY = "milestone-day"
    }
}
