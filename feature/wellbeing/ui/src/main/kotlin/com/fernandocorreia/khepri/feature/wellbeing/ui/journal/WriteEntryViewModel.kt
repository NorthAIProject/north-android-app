package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.WriteJournalEntry
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSave
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The [mood] goes with the entry only when [withMood]. */
data class WriteEntryUiState(
    val content: String = "",
    val withMood: Boolean = false,
    val mood: Int = MIDDLE_MOOD,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(content.isNotBlank(), saving, error)

    companion object {
        const val MAX_MOOD = 5
        const val MIDDLE_MOOD = 3
    }
}

sealed interface WriteEntryEvent {
    data class Content(val text: String) : WriteEntryEvent

    data class WithMood(val on: Boolean) : WriteEntryEvent

    data class Mood(val mood: Int) : WriteEntryEvent

    data object Save : WriteEntryEvent

    data object Cancel : WriteEntryEvent
}

/** iOS `JournalSheet`. What was written comes back after process death. */
@HiltViewModel
class WriteEntryViewModel
@Inject
constructor(
    private val write: WriteJournalEntry,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            WriteEntryUiState(
                content = saved[CONTENT] ?: "",
                withMood = saved[WITH_MOOD] ?: false,
                mood = saved[MOOD] ?: WriteEntryUiState.MIDDLE_MOOD,
            )
        )
    val state: StateFlow<WriteEntryUiState> = mutable.asStateFlow()

    fun onEvent(event: WriteEntryEvent) {
        if (mutable.value.saving) return
        when (event) {
            is WriteEntryEvent.Content -> edit { copy(content = event.text) }
            is WriteEntryEvent.WithMood -> edit { copy(withMood = event.on) }
            is WriteEntryEvent.Mood -> edit { copy(mood = event.mood) }
            WriteEntryEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            WriteEntryEvent.Cancel -> navigator.close(Sheet.WriteJournal)
        }
    }

    private fun edit(change: WriteEntryUiState.() -> WriteEntryUiState) {
        mutable.update { it.change() }
        val form = mutable.value
        saved[CONTENT] = form.content
        saved[WITH_MOOD] = form.withMood
        saved[MOOD] = form.mood
    }

    private fun save(form: WriteEntryUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val answer = write(form.content, form.mood.takeIf { form.withMood })) {
                is Outcome.Ok -> navigator.close(Sheet.WriteJournal)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    private companion object {
        const val CONTENT = "entry-content"
        const val WITH_MOOD = "entry-with-mood"
        const val MOOD = "entry-mood"
    }
}
