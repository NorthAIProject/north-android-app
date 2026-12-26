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
import com.fernandocorreia.khepri.feature.progress.domain.model.GOAL_CATEGORIES
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveGoal
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [earliest] is the first deadline the server takes. */
data class GoalFormUiState(
    val title: String = "",
    val motivation: String = "",
    val success: String = "",
    val category: String = "personal",
    val deadline: DayChoice,
    val earliest: LocalDate,
    val isNew: Boolean = true,
    val choosingArea: Boolean = false,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(title.isNotBlank(), saving, error)

    /** What can be picked: the areas there are, and the goal's own when this build does not know it. */
    val categories: List<String>
        get() = if (category in GOAL_CATEGORIES) GOAL_CATEGORIES else GOAL_CATEGORIES + category
}

sealed interface GoalFormEvent {
    data class Title(val text: String) : GoalFormEvent

    data class Motivation(val text: String) : GoalFormEvent

    data class Success(val text: String) : GoalFormEvent

    data class AreaMenu(val open: Boolean) : GoalFormEvent

    data class Area(val category: String) : GoalFormEvent

    data class Deadline(val event: DayEvent) : GoalFormEvent

    data object Save : GoalFormEvent

    data object Cancel : GoalFormEvent
}

/** iOS `GoalForm`, for a new goal or one that is changed. What was typed comes back after process death. */
@HiltViewModel(assistedFactory = GoalFormViewModel.Factory::class)
class GoalFormViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.GoalForm,
    private val saveGoal: SaveGoal,
    private val navigator: Navigator,
    clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            GoalFormUiState(
                title = saved[TITLE] ?: route.title,
                motivation = saved[MOTIVATION] ?: route.motivation,
                success = saved[SUCCESS] ?: route.success,
                category = saved[CATEGORY] ?: route.category,
                deadline = saved.day(DEADLINE, route.due, LocalDate.now(clock).plusMonths(MONTHS_AHEAD)),
                // The server compares days in UTC, whatever the zone here.
                earliest = clock.instant().atZone(ZoneOffset.UTC).toLocalDate(),
                isNew = route.id == null,
            )
        )
    val state: StateFlow<GoalFormUiState> = mutable.asStateFlow()

    fun onEvent(event: GoalFormEvent) {
        if (mutable.value.saving) return
        when (event) {
            is GoalFormEvent.Title -> edit { copy(title = event.text) }
            is GoalFormEvent.Motivation -> edit { copy(motivation = event.text) }
            is GoalFormEvent.Success -> edit { copy(success = event.text) }
            is GoalFormEvent.AreaMenu -> edit { copy(choosingArea = event.open) }
            is GoalFormEvent.Area -> edit { copy(category = event.category, choosingArea = false) }
            is GoalFormEvent.Deadline -> edit { copy(deadline = deadline.after(event.event)) }
            GoalFormEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            GoalFormEvent.Cancel -> navigator.close(route)
        }
    }

    private fun edit(change: GoalFormUiState.() -> GoalFormUiState) {
        mutable.update { it.change() }
        val form = mutable.value
        saved[TITLE] = form.title
        saved[MOTIVATION] = form.motivation
        saved[SUCCESS] = form.success
        saved[CATEGORY] = form.category
        saved.keep(DEADLINE, form.deadline)
    }

    private fun save(form: GoalFormUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val draft = GoalDraft(form.title, form.motivation, form.success, form.category, form.deadline.chosen)
            when (val answer = saveGoal(route.id, draft)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.GoalForm): GoalFormViewModel
    }

    private companion object {
        const val TITLE = "goal-title"
        const val MOTIVATION = "goal-motivation"
        const val SUCCESS = "goal-success"
        const val CATEGORY = "goal-category"
        const val DEADLINE = "goal-deadline"
        const val MONTHS_AHEAD = 3L
    }
}
