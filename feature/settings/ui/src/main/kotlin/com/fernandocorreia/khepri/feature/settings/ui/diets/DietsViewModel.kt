package com.fernandocorreia.khepri.feature.settings.ui.diets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadDiets
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveDiets
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
class DietsViewModel
@Inject
constructor(
    loadDiets: LoadDiets,
    private val saveDiets: SaveDiets,
    private val writes: AccountWrites,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadDiets() })

    val state: StateFlow<Editable<List<Diet>>> =
        card.state
            .onStart { card.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), card.state.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Nutrition).collect { card.load() } }
    }

    fun onEvent(event: DietsEvent) {
        when (event) {
            is DietsEvent.Toggle ->
                card.change(writes, { diets -> saveDiets(diets.filter { it.selected }.map { it.id }) }) { diets ->
                    diets.map { if (it.id == event.id) it.copy(selected = event.on) else it }
                }
            DietsEvent.Retry -> card.load()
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
