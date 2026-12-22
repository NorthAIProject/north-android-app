package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ConnectCalendar
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DisconnectCalendar
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadCalendar
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * Settings → Calendar (iOS `CalendarSettings`): off on a server that cannot read one; the calendar connected, with its
 * status and last problem, and Disconnect; or an MCP server URL and an optional token to connect one. Connect is off
 * until a URL is given and while it connects; a refusal keeps what was typed, with the reason.
 *
 * The token lives in this ViewModel only: never in `SavedStateHandle`, never in [toString].
 */
@HiltViewModel
class CalendarViewModel
@Inject
constructor(
    loadCalendar: LoadCalendar,
    private val connect: ConnectCalendar,
    private val disconnect: DisconnectCalendar,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadCalendar() })
    private val form = MutableStateFlow(CalendarForm())

    val state: StateFlow<CalendarUiState> =
        combine(card.state, form) { calendar, form -> CalendarUiState(calendar, form) }
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                CalendarUiState(card.state.value, form.value),
            )

    fun onEvent(event: CalendarEvent) {
        when (event) {
            is CalendarEvent.EndpointTyped -> form.update { it.copy(endpoint = event.text) }
            is CalendarEvent.TokenTyped -> form.update { it.copy(token = event.text) }
            CalendarEvent.Connect -> {
                val typed = form.value
                // From the sources, not [state]: it lags what was just typed, and Done on the keyboard comes at once.
                if (!CalendarUiState(card.state.value, typed).canConnect) return
                card.save({ connect(CalendarLink(typed.endpoint.trim(), typed.token)) }) {
                    form.update { it.copy(token = "") }
                }
            }
            CalendarEvent.Disconnect -> card.save({ settings -> disconnect().map { settings.copy(connected = null) } })
            CalendarEvent.Retry -> card.load()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** What is typed to connect a calendar. [toString] leaves the token out. */
@Immutable
data class CalendarForm(val endpoint: String = "", val token: String = "") {
    override fun toString(): String = "CalendarForm(endpoint=$endpoint)"
}

@Immutable
data class CalendarUiState(
    val calendar: Editable<CalendarSettings> = Editable(),
    val form: CalendarForm = CalendarForm(),
) {
    val canConnect: Boolean
        get() = form.endpoint.isNotBlank() && !calendar.saving
}

sealed interface CalendarEvent {
    data class EndpointTyped(val text: String) : CalendarEvent

    /** [toString] leaves the token out. */
    class TokenTyped(val text: String) : CalendarEvent {
        override fun toString(): String = "TokenTyped"
    }

    data object Connect : CalendarEvent

    data object Disconnect : CalendarEvent

    data object Retry : CalendarEvent
}
