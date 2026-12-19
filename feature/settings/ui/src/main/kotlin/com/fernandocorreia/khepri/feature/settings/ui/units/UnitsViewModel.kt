package com.fernandocorreia.khepri.feature.settings.ui.units

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadPreferences
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SavePreferences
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

/** Settings → Units (iOS `PreferenceSettings`): one control, so it saves as it changes rather than behind a button. */
@HiltViewModel
class UnitsViewModel
@Inject
constructor(private val loadPreferences: LoadPreferences, savePreferences: SavePreferences) : ViewModel() {
    private val mutable = MutableStateFlow(Editable<Preferences>())
    private val saving = SaveAsChanged(viewModelScope, mutable) { savePreferences(it) }
    private var loading: Job? = null

    val state: StateFlow<Editable<Preferences>> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: UnitsEvent) {
        when (event) {
            is UnitsEvent.Pick ->
                if (event.units != mutable.value.value?.units) saving.change { it.copy(units = event.units) }
            UnitsEvent.Retry -> launchLoad()
        }
    }

    private fun launchLoad() {
        // A reload never overwrites a change still on its way.
        if (mutable.value.saving || mutable.value.hasChanges) return
        loading?.cancel()
        loading = viewModelScope.launch {
            val outcome = loadPreferences()
            if (!mutable.value.saving && !mutable.value.hasChanges) mutable.value = mutable.value.loaded(outcome)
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
