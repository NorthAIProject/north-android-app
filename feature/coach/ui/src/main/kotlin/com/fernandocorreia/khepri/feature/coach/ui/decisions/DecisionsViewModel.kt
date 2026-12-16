package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteDecision
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadDecisions
import com.fernandocorreia.khepri.feature.coach.domain.usecase.SaveDecision
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The decision log, read live as iOS does; it reloads when a decision is saved or deleted anywhere. */
@HiltViewModel
class DecisionsViewModel
@Inject
constructor(
    private val loadDecisions: LoadDecisions,
    private val saveDecision: SaveDecision,
    private val deleteDecision: DeleteDecision,
    private val navigator: Navigator,
    bus: DataChangeBus,
    clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DecisionsUiState(zone = clock.zone, creating = saved.form(NEW)))
    private var refreshing: Job? = null

    val state: StateFlow<DecisionsUiState> =
        mutableState
            .onStart { launchRefresh(pull = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Decisions).collect { launchRefresh(pull = false) } }
    }

    fun onEvent(event: DecisionsEvent) {
        when (event) {
            DecisionsEvent.Reload -> launchRefresh(pull = false)
            DecisionsEvent.Refresh -> launchRefresh(pull = true)
            DecisionsEvent.Back -> navigator.pop()
            is DecisionsEvent.Open -> navigator.push(Route.Decision(event.id))
            is DecisionsEvent.Delete -> delete(event.id)
            is DecisionsEvent.UndoDelete -> undoDelete(event.id)
            is DecisionsEvent.CommitDelete -> commitDelete(event.id)
            DecisionsEvent.New -> form(DecisionForm())
            is DecisionsEvent.FormChanged ->
                mutableState.value.creating
                    ?.takeUnless { it.saving }
                    ?.let { form(it.copy(draft = event.draft, error = null)) }
            DecisionsEvent.Save -> save()
            DecisionsEvent.CloseForm -> form(null)
        }
    }

    /** The latest wins: a load that started before a change would put back what the change replaced. */
    private fun launchRefresh(pull: Boolean) {
        refreshing?.cancel()
        mutableState.update { state ->
            val shown = state.log
            state.copy(log = if (shown is Loadable.Content) shown.copy(refreshing = pull) else Loadable.Loading)
        }
        refreshing = viewModelScope.launch {
            val outcome = loadDecisions()
            mutableState.update { state ->
                when (outcome) {
                    is Outcome.Ok -> state.copy(log = Loadable.Content(outcome.value), problem = null)
                    is Outcome.Err ->
                        when (val shown = state.log) {
                            is Loadable.Content -> state.copy(log = shown.copy(refreshing = false)).said(outcome.error)
                            else -> state.copy(log = Loadable.Failed(outcome.error))
                        }
                }
            }
        }
    }

    private fun delete(id: String) {
        mutableState.value.undoable?.let(::commitDelete)
        mutableState.update { it.copy(deleted = it.deleted + id, undoable = id) }
    }

    private fun undoDelete(id: String) {
        if (mutableState.value.undoable == id) {
            mutableState.update { it.copy(deleted = it.deleted - id, undoable = null) }
        }
    }

    /** The decision comes back, with the reason, when the server did not delete it. */
    private fun commitDelete(id: String) {
        if (mutableState.value.undoable != id) return
        mutableState.update { it.copy(undoable = null) }
        viewModelScope.launch {
            val error = (deleteDecision(id) as? Outcome.Err)?.error
            if (error != null && error !is AppError.NotFound) {
                mutableState.update { it.copy(deleted = it.deleted - id).said(error) }
            }
        }
    }

    private fun form(form: DecisionForm?) {
        mutableState.update { it.copy(creating = form) }
        saved.keep(NEW, form)
    }

    /** A refused save stays in the form with the reason; the list reloads through the bus. */
    private fun save() {
        val form = mutableState.value.creating?.takeIf { it.canSave } ?: return
        val sent = form.copy(saving = true, error = null)
        form(sent)
        viewModelScope.launch {
            val outcome = saveDecision(id = null, form.draft)
            // The sheet may have been closed meanwhile, or another opened: only the one that sent it hears back.
            val open = mutableState.value.creating === sent
            when (outcome) {
                is Outcome.Ok -> if (open) form(null)
                is Outcome.Err ->
                    if (open && outcome.error != AppError.SignedOut) {
                        form(form.copy(error = outcome.error))
                    } else {
                        mutableState.update { it.said(outcome.error) }
                    }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NEW = "decision-new"
    }
}

private fun DecisionsUiState.said(error: AppError): DecisionsUiState =
    if (error == AppError.SignedOut) this else copy(problem = error)
