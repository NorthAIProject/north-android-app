package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAgentActivity
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Settings → AI Assistants → Activity (iOS `ActivityList`): each tool call an agent or the coach made, newest first.
 */
@HiltViewModel
class AgentActivityViewModel @Inject constructor(loadActivity: LoadAgentActivity, clock: Clock) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadActivity() })

    /** The app clock's zone, for each call's date and time. */
    val zone: ZoneId = clock.zone

    val state: StateFlow<Editable<List<AgentActivity>>> =
        card.state
            .onStart { card.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), card.state.value)

    fun retry() = card.load()

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
