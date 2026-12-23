package com.fernandocorreia.khepri.feature.training.ui.picker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.SearchExercises
import com.fernandocorreia.khepri.feature.training.domain.usecase.SuggestExercises
import com.fernandocorreia.khepri.feature.training.ui.components.Thumbnails
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerUiState(
    val isSwap: Boolean = false,
    val query: String = "",
    /** What fits; null until it is read. */
    val suggested: List<ExerciseListing>? = null,
    /** What the last finished search found; null before the first one. It stays while the next one runs. */
    val found: List<ExerciseListing>? = null,
    val error: AppError? = null,
    val art: Map<String, ExerciseArtwork> = emptyMap(),
) {
    /** What the list shows for what is typed; null while there is nothing to show yet. */
    val listed: List<ExerciseListing>?
        get() = if (query.isBlank()) suggested else found
}

sealed interface PickerEvent {
    data class Search(val query: String) : PickerEvent

    data class Pick(val slug: String) : PickerEvent

    data class WantArt(val slug: String) : PickerEvent

    data object Retry : PickerEvent

    data object Cancel : PickerEvent
}

/**
 * iOS `ExercisePicker`: what fits the day, or a search of the library. A pick closes the sheet and changes the plan.
 */
@HiltViewModel(assistedFactory = PickerViewModel.Factory::class)
class PickerViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.ExercisePicker,
    private val suggest: SuggestExercises,
    private val search: SearchExercises,
    private val edit: EditPlan,
    private val navigator: Navigator,
    catalog: ExerciseCatalog,
) : ViewModel() {
    private val thumbnails = Thumbnails(catalog, viewModelScope)
    private val mutable = MutableStateFlow(PickerUiState(isSwap = route.index != null))
    private var suggesting: Job? = null
    private var searching: Job? = null

    val state: StateFlow<PickerUiState> =
        combine(mutable, thumbnails.drawn) { state, art -> state.copy(art = art) }
            .onStart { launchSuggest() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: PickerEvent) {
        when (event) {
            is PickerEvent.Search -> typed(event.query)
            is PickerEvent.Pick -> pick(event.slug)
            is PickerEvent.WantArt -> thumbnails.want(event.slug)
            PickerEvent.Retry -> if (mutable.value.query.isBlank()) launchSuggest() else launchSearch(waitMs = 0)
            PickerEvent.Cancel -> navigator.close(route)
        }
    }

    private fun typed(query: String) {
        mutable.update { it.copy(query = query, error = null) }
        searching?.cancel()
        if (query.isBlank()) launchSuggest() else launchSearch(SEARCH_DELAY_MS)
    }

    private fun launchSearch(waitMs: Long) {
        searching?.cancel()
        searching = viewModelScope.launch {
            delay(waitMs)
            val answer = search(mutable.value.query)
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(found = answer.value, error = null)
                    is Outcome.Err -> it.copy(error = answer.error)
                }
            }
        }
    }

    private fun launchSuggest() {
        if (mutable.value.suggested != null || suggesting?.isActive == true) return
        mutable.update { it.copy(error = null) }
        suggesting = viewModelScope.launch {
            val answer = suggest(route.planId, route.day, route.index)
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(suggested = answer.value)
                    // Once something is typed the list is the search's, and so is its error.
                    is Outcome.Err -> if (it.query.isBlank()) it.copy(error = answer.error) else it
                }
            }
        }
    }

    private fun pick(slug: String) {
        val index = route.index
        val change = if (index == null) PlanEdit.Add(route.day, slug) else PlanEdit.Swap(route.day, index, slug)
        viewModelScope.launch { edit(route.planId, change) }
        navigator.close(route)
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.ExercisePicker): PickerViewModel
    }

    internal companion object {
        const val SEARCH_DELAY_MS = 250L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
