package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.RemoveAiKey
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
 * Settings → AI Provider (iOS `AIProviderSettings`): the key in use and whether it runs the coach's tools, or Khepri's
 * providers. Change Key and Use My Own Key open the key sheet; the page reloads when the sheet's save lands, and says
 * so if that reload fails (the key in use has changed under what it shows). Use Khepri's Providers removes the key; a
 * refusal stays on the page with the reason.
 */
@HiltViewModel
class AiProviderViewModel
@Inject
constructor(
    loadAiSettings: LoadAiSettings,
    private val removeAiKey: RemoveAiKey,
    private val navigator: Navigator,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadAiSettings() })

    val state: StateFlow<Editable<AiSettings>> =
        card.state
            .onStart { card.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), card.state.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { card.load(announce = true) } }
    }

    fun onEvent(event: AiProviderEvent) {
        when (event) {
            AiProviderEvent.EditKey -> navigator.push(Sheet.AiKey)
            AiProviderEvent.UseKhepris -> card.save({ settings -> removeAiKey().map { settings.copy(current = null) } })
            AiProviderEvent.Retry -> card.load()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

sealed interface AiProviderEvent {
    /** Change Key, or Use My Own Key. */
    data object EditKey : AiProviderEvent

    /** Use Khepri's Providers. */
    data object UseKhepris : AiProviderEvent

    data object Retry : AiProviderEvent
}
