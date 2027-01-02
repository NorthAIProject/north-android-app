package com.fernandocorreia.khepri.feature.training.ui.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.RecentExercise
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExerciseUiState(val exercise: Loadable<ExerciseDetail> = Loadable.Loading, val playing: Boolean = true)

sealed interface ExerciseEvent {
    data object Reload : ExerciseEvent

    /** Stops the drawing where the movement starts, or plays it again. */
    data object TogglePlaying : ExerciseEvent

    data object Done : ExerciseEvent
}

@HiltViewModel(assistedFactory = ExerciseViewModel.Factory::class)
class ExerciseViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.Exercise,
    private val catalog: ExerciseCatalog,
    private val navigator: Navigator,
    private val recent: RecentExercise,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ExerciseUiState())
    private var loading = false

    val state: StateFlow<ExerciseUiState> =
        mutableState
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    fun onEvent(event: ExerciseEvent) {
        when (event) {
            ExerciseEvent.Reload -> launchLoad()
            ExerciseEvent.TogglePlaying -> mutableState.update { it.copy(playing = !it.playing) }
            ExerciseEvent.Done -> navigator.close(route)
        }
    }

    private fun launchLoad() {
        if (loading || mutableState.value.exercise is Loadable.Content) return
        loading = true
        mutableState.update { it.copy(exercise = Loadable.Loading) }
        viewModelScope.launch {
            val outcome = catalog.exercise(route.slug)
            loading = false
            mutableState.update {
                it.copy(
                    exercise =
                        when (outcome) {
                            is Outcome.Ok -> Loadable.Content(outcome.value)
                            is Outcome.Err -> Loadable.Failed(outcome.error)
                        }
                )
            }
            if (outcome is Outcome.Ok) recent.opened(route.slug, outcome.value.name)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.Exercise): ExerciseViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
