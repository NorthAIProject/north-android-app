package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadDecision
import com.fernandocorreia.khepri.feature.coach.domain.usecase.SaveDecision
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One decision, opened from the list or a link (a nudge to look back on it): fetched by id, edited, saved. */
data class DecisionUiState(val decision: Loadable<Decision> = Loadable.Loading, val form: DecisionForm? = null)

sealed interface DecisionEvent {
    data object Reload : DecisionEvent

    data object Back : DecisionEvent

    data class Changed(val draft: DecisionDraft) : DecisionEvent

    data object Save : DecisionEvent
}

/** The form fills from the server once; a reload after that leaves what is being written alone. */
@HiltViewModel(assistedFactory = DecisionViewModel.Factory::class)
class DecisionViewModel
@AssistedInject
constructor(
    @Assisted private val id: String,
    private val loadDecision: LoadDecision,
    private val saveDecision: SaveDecision,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DecisionUiState(form = saved.form(KEY)))
    private var loading = false

    val state: StateFlow<DecisionUiState> =
        mutableState
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    fun onEvent(event: DecisionEvent) {
        when (event) {
            DecisionEvent.Reload -> launchLoad()
            DecisionEvent.Back -> navigator.close(Route.Decision(id))
            is DecisionEvent.Changed ->
                mutableState.value.form
                    ?.takeUnless { it.saving }
                    ?.let { form(it.copy(draft = event.draft, error = null)) }
            DecisionEvent.Save -> save()
        }
    }

    private fun launchLoad() {
        if (loading || mutableState.value.decision is Loadable.Content) return
        loading = true
        mutableState.update { it.copy(decision = Loadable.Loading) }
        viewModelScope.launch {
            val outcome = loadDecision(id)
            loading = false
            when (outcome) {
                is Outcome.Ok -> {
                    mutableState.update { it.copy(decision = Loadable.Content(outcome.value)) }
                    if (mutableState.value.form == null) form(DecisionForm(DecisionDraft.of(outcome.value)))
                }
                is Outcome.Err -> mutableState.update { it.copy(decision = Loadable.Failed(outcome.error)) }
            }
        }
    }

    private fun form(form: DecisionForm?) {
        mutableState.update { it.copy(form = form) }
        saved.keep(KEY, form)
    }

    /** Closes once the server took it; a refusal stays on screen with the reason. */
    private fun save() {
        val form = mutableState.value.form?.takeIf { it.canSave } ?: return
        form(form.copy(saving = true, error = null))
        viewModelScope.launch {
            when (val outcome = saveDecision(id, form.draft)) {
                is Outcome.Ok -> {
                    saved.keep(KEY, null)
                    navigator.close(Route.Decision(id))
                }
                is Outcome.Err -> if (outcome.error != AppError.SignedOut) form(form.copy(error = outcome.error))
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(id: String): DecisionViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY = "decision-draft"
    }
}
