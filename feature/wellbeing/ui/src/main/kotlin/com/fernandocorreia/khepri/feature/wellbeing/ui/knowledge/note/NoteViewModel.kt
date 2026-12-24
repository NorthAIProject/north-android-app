package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.note

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddNote
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSave
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NoteUiState(
    val title: String = "",
    val text: String = "",
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val save: FormSave
        get() = FormSave(title.isNotBlank() && text.isNotBlank(), saving, error)
}

sealed interface NoteEvent {
    data class Title(val text: String) : NoteEvent

    data class Text(val text: String) : NoteEvent

    data object Save : NoteEvent

    data object Cancel : NoteEvent
}

/**
 * iOS `NoteSheet`. What was written comes back after process death, unless it is longer than the system can keep: what
 * all the screens save goes to it in one piece of 1 MB at most, and more than that ends the app.
 */
@HiltViewModel
class NoteViewModel
@Inject
constructor(private val add: AddNote, private val navigator: Navigator, private val saved: SavedStateHandle) :
    ViewModel() {
    private val mutable = MutableStateFlow(NoteUiState(saved[TITLE] ?: "", saved[TEXT] ?: ""))
    val state: StateFlow<NoteUiState> = mutable.asStateFlow()

    fun onEvent(event: NoteEvent) {
        if (mutable.value.saving) return
        when (event) {
            is NoteEvent.Title -> {
                saved[TITLE] = event.text
                mutable.update { it.copy(title = event.text) }
            }
            is NoteEvent.Text -> {
                saved[TEXT] = event.text.takeIf { it.length <= MOST_KEPT }
                mutable.update { it.copy(text = event.text) }
            }
            NoteEvent.Save -> if (mutable.value.save.canSave) save(mutable.value)
            NoteEvent.Cancel -> navigator.close(Sheet.WriteNote)
        }
    }

    private fun save(note: NoteUiState) {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val answer = add(note.title, note.text)) {
                is Outcome.Ok -> navigator.close(Sheet.WriteNote)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = answer.error.shown()) }
            }
        }
    }

    private companion object {
        const val TITLE = "note-title"
        const val TEXT = "note-text"
        const val MOST_KEPT = 100_000
    }
}
