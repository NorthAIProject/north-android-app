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
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [progress] goes with the note only when it [saysProgress]. */
data class GoalNoteUiState(
    val text: String = "",
    val saysProgress: Boolean = false,
    val progress: Int = HALF_WAY,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(text.isNotBlank(), saving, error)

    companion object {
        const val STEP = 5
        const val DONE = 100
        private const val HALF_WAY = 50
    }
}

sealed interface GoalNoteEvent {
    data class Text(val text: String) : GoalNoteEvent

    data class SayProgress(val on: Boolean) : GoalNoteEvent

    data class Progress(val percent: Int) : GoalNoteEvent

    data object Save : GoalNoteEvent

    data object Cancel : GoalNoteEvent
}

/** iOS `GoalNoteSheet`. What was typed comes back after process death. */
@HiltViewModel(assistedFactory = GoalNoteViewModel.Factory::class)
class GoalNoteViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.GoalNote,
    private val changeGoal: ChangeGoal,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            GoalNoteUiState().let {
                it.copy(
                    text = saved[TEXT] ?: it.text,
                    saysProgress = saved[SAYS_PROGRESS] ?: it.saysProgress,
                    progress = saved[PROGRESS] ?: it.progress,
                )
            }
        )
    val state: StateFlow<GoalNoteUiState> = mutable.asStateFlow()

    fun onEvent(event: GoalNoteEvent) {
        if (mutable.value.saving) return
        when (event) {
            is GoalNoteEvent.Text -> edit { copy(text = event.text) }
            is GoalNoteEvent.SayProgress -> edit { copy(saysProgress = event.on) }
            is GoalNoteEvent.Progress -> edit { copy(progress = event.percent) }
            GoalNoteEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            GoalNoteEvent.Cancel -> navigator.close(route)
        }
    }

    private fun edit(change: GoalNoteUiState.() -> GoalNoteUiState) {
        mutable.update { it.change() }
        val form = mutable.value
        saved[TEXT] = form.text
        saved[SAYS_PROGRESS] = form.saysProgress
        saved[PROGRESS] = form.progress
    }

    private fun save(form: GoalNoteUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val note = GoalChange.AddNote(form.text, form.progress.takeIf { form.saysProgress })
            when (val answer = changeGoal(route.goalId, note)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.GoalNote): GoalNoteViewModel
    }

    private companion object {
        const val TEXT = "goal-note"
        const val SAYS_PROGRESS = "goal-note-says-progress"
        const val PROGRESS = "goal-note-progress"
    }
}
