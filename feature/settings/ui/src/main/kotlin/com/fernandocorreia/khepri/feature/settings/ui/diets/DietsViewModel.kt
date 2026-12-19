package com.fernandocorreia.khepri.feature.settings.ui.diets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadDiets
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveDiets
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.SaveAsChanged
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → Diets (iOS `DietSettings`): the diets the coach and the meal planner respect. Each switch saves as it
 * changes; a save sends every diet switched on at that moment.
 */
@HiltViewModel
class DietsViewModel @Inject constructor(private val loadDiets: LoadDiets, saveDiets: SaveDiets) : ViewModel() {
    private val mutable = MutableStateFlow(Editable<List<Diet>>())
    private val saving =
        SaveAsChanged(viewModelScope, mutable) { diets -> saveDiets(diets.filter { it.selected }.map { it.id }) }
    private var loading: Job? = null

    val state: StateFlow<Editable<List<Diet>>> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: DietsEvent) {
        when (event) {
            is DietsEvent.Toggle ->
                saving.change { diets ->
                    diets.map { if (it.id == event.id) it.copy(selected = event.on) else it }
                }
            DietsEvent.Retry -> launchLoad()
        }
    }

    private fun launchLoad() {
        // A reload never overwrites a change still on its way.
        if (mutable.value.saving || mutable.value.hasChanges) return
        loading?.cancel()
        loading = viewModelScope.launch {
            val outcome = loadDiets()
            if (!mutable.value.saving && !mutable.value.hasChanges) mutable.value = mutable.value.loaded(outcome)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

sealed interface DietsEvent {
    data class Toggle(val id: String, val on: Boolean) : DietsEvent

    data object Retry : DietsEvent
}
