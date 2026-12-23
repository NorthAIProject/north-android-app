package com.fernandocorreia.khepri.feature.settings.ui.units

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadPreferences
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SavePreferences
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Settings → Units (iOS `PreferenceSettings`): one control, so it saves as it changes rather than behind a button. */
@HiltViewModel
class UnitsViewModel
@Inject
constructor(
    loadPreferences: LoadPreferences,
    private val savePreferences: SavePreferences,
    private val writes: AccountWrites,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadPreferences() })

    val state: StateFlow<Editable<Preferences>> =
        card.state
            .onStart { card.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), card.state.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { card.load() } }
    }

    fun onEvent(event: UnitsEvent) {
        when (event) {
            is UnitsEvent.Pick ->
                if (event.units != card.state.value.value?.units) {
                    card.change(writes, { savePreferences(it) }) { it.copy(units = event.units) }
                }
            UnitsEvent.Retry -> card.load()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

sealed interface UnitsEvent {
    data class Pick(val units: UnitsSystem) : UnitsEvent

    data object Retry : UnitsEvent
}
