package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAgents
import com.fernandocorreia.khepri.feature.settings.domain.usecase.RevokeAgent
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → AI Assistants (iOS `AgentConnections`): what a connected assistant can answer, the agents connected with
 * Revoke, Connect an Agent, Activity, and how to connect an assistant that signs in or one that takes a key. Connect an
 * Agent opens the sheet on Claude Code, Create a Key on Other; the page reloads when the sheet's connection lands. A
 * revoke drops the agent from the list once the server confirms it, and a refusal stays on the page with the reason.
 */
@HiltViewModel
class AssistantsViewModel
@Inject
constructor(
    loadAgents: LoadAgents,
    private val revokeAgent: RevokeAgent,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadAgents() })

    val state: StateFlow<AssistantsUiState> =
        card.state
            .map { AssistantsUiState(it, clock.instant()) }
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AssistantsUiState(card.state.value, clock.instant()),
            )

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { card.load(announce = true) } }
    }

    fun onEvent(event: AssistantsEvent) {
        when (event) {
            is AssistantsEvent.Connect -> navigator.push(Sheet.NewAgent(event.kind.wire))
            is AssistantsEvent.Revoke ->
                card.save({ list ->
                    revokeAgent(event.id).map {
                        list.copy(connections = list.connections.filterNot { it.id == event.id })
                    }
                })
            AssistantsEvent.OpenActivity -> navigator.push(Route.SettingsPage(SettingsPageId.AssistantActivity))
            AssistantsEvent.Retry -> card.load()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The agents, and the app clock's now for "used 5 minutes ago". */
@Immutable data class AssistantsUiState(val list: Editable<AgentConnections> = Editable(), val now: Instant)

sealed interface AssistantsEvent {
    /** Connect an Agent ([AgentKind.ClaudeCode]) or Create a Key ([AgentKind.Other]). */
    data class Connect(val kind: AgentKind) : AssistantsEvent

    data class Revoke(val id: String) : AssistantsEvent

    data object OpenActivity : AssistantsEvent

    data object Retry : AssistantsEvent
}
