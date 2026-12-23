package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.domain.usecase.CreateAgent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `NewConnectionSheet` then `TokenSheet`, in one sheet: a name and an agent kind, then the token, shown this once,
 * with the agent's setup and the MCP endpoint. Create is off until a name is given; while it creates the sheet holds
 * still, and a refusal keeps the form with the reason. The token holds the sheet open (no swipe, no tap outside, no
 * Back) until it is copied, as iOS; Done always closes it.
 *
 * The token lives in this ViewModel only: never in `SavedStateHandle`, never in [toString], and the sheet is not
 * restored after process death.
 */
@HiltViewModel(assistedFactory = NewAgentViewModel.Factory::class)
class NewAgentViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.NewAgent,
    private val createAgent: CreateAgent,
    private val navigator: Navigator,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(
            NewAgentUiState(kind = AgentKind.entries.firstOrNull { it.wire == route.kind } ?: AgentKind.ClaudeCode)
        )
    val state: StateFlow<NewAgentUiState> = mutable.asStateFlow()

    fun onEvent(event: NewAgentEvent) {
        val form = mutable.value
        when (event) {
            is NewAgentEvent.NameTyped ->
                if (!form.creating) mutable.update { it.copy(name = event.text, error = null) }
            is NewAgentEvent.Pick -> if (!form.creating) mutable.update { it.copy(kind = event.kind, error = null) }
            NewAgentEvent.Create -> create()
            NewAgentEvent.Copied -> mutable.update { it.copy(copied = true) }
            NewAgentEvent.CopiedConfig -> mutable.update { it.copy(copiedConfig = true) }
            NewAgentEvent.Cancel -> if (!form.creating) navigator.close(route)
            NewAgentEvent.Done -> navigator.close(route)
        }
    }

    private fun create() {
        val form = mutable.value
        if (!form.canCreate) return
        mutable.update { it.copy(creating = true, error = null) }
        viewModelScope.launch {
            val outcome = createAgent(form.name, form.kind)
            mutable.update {
                when (outcome) {
                    is Outcome.Ok -> it.copy(creating = false, created = outcome.value)
                    is Outcome.Err -> it.copy(creating = false, error = outcome.error)
                }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.NewAgent): NewAgentViewModel
    }
}

/** The kinds iOS offers, in its order. */
internal val offeredKinds: List<AgentKind> =
    listOf(AgentKind.ClaudeCode, AgentKind.Codex, AgentKind.Hermes, AgentKind.Other)

/** The form, then [created]. [CreatedAgent.toString] leaves the token and the agent's setup out, so this does too. */
@Immutable
data class NewAgentUiState(
    val name: String = "",
    val kind: AgentKind = AgentKind.ClaudeCode,
    val creating: Boolean = false,
    val error: AppError? = null,
    val created: CreatedAgent? = null,
    val copied: Boolean = false,
    val copiedConfig: Boolean = false,
) {
    val canCreate: Boolean
        get() = name.isNotBlank() && !creating && created == null && kind != AgentKind.Unknown

    /** Creating, or a token not yet copied, holds the sheet; the form closes like any other. */
    val held: Boolean
        get() = creating || (created != null && !copied)
}

sealed interface NewAgentEvent {
    data class NameTyped(val text: String) : NewAgentEvent

    data class Pick(val kind: AgentKind) : NewAgentEvent

    data object Create : NewAgentEvent

    /** Copy Token was tapped: the token is on the clipboard. */
    data object Copied : NewAgentEvent

    /** The setup snippet was copied; only Copy Token lets the sheet go. */
    data object CopiedConfig : NewAgentEvent

    data object Cancel : NewAgentEvent

    data object Done : NewAgentEvent
}
