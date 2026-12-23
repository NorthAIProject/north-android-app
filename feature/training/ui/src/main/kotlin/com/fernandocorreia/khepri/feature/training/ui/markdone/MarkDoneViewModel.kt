package com.fernandocorreia.khepri.feature.training.ui.markdone

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.usecase.MarkDone
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MarkDoneUiState(val minutes: Int = 60, val saving: Boolean = false, val error: AppError? = null) {
    companion object {
        val MINUTES = 5..300
        const val STEP = 5
    }
}

sealed interface MarkDoneEvent {
    data class Minutes(val count: Int) : MarkDoneEvent

    data object Save : MarkDoneEvent

    data object Cancel : MarkDoneEvent
}

/** iOS `MarkDoneSheet`: how long it took, saved as a finished strength session. */
@HiltViewModel(assistedFactory = MarkDoneViewModel.Factory::class)
class MarkDoneViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.MarkDone,
    private val markDone: MarkDone,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(MarkDoneUiState().let { it.copy(minutes = saved[MINUTES] ?: it.minutes) })
    val state: StateFlow<MarkDoneUiState> = mutable.asStateFlow()

    fun onEvent(event: MarkDoneEvent) {
        if (mutable.value.saving) return
        when (event) {
            is MarkDoneEvent.Minutes -> {
                saved[MINUTES] = event.count
                mutable.update { it.copy(minutes = event.count) }
            }
            MarkDoneEvent.Save -> save()
            MarkDoneEvent.Cancel -> navigator.close(route)
        }
    }

    private fun save() {
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val outcome = markDone(LocalDate.parse(route.date), mutable.value.minutes)) {
                is Outcome.Ok -> navigator.close(route)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error) }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.MarkDone): MarkDoneViewModel
    }

    private companion object {
        const val MINUTES = "minutes"
    }
}
