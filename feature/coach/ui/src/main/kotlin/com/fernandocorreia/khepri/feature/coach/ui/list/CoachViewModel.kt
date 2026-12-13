package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.ui.components.staleness
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `CoachScreen`: the conversations, newest first, stored ones before the server answers, and a way to start one.
 * Nothing loads while AI data sharing is declined; allowing it loads the list.
 */
@HiltViewModel
class CoachViewModel
@Inject
constructor(
    observeConversations: ObserveConversations,
    private val refreshConversations: RefreshConversations,
    private val deleteConversation: DeleteConversation,
    private val startConversation: StartConversation,
    private val aiSharing: AiSharing,
    private val clock: Clock,
) : ViewModel() {
    /** [deleted] rows stay hidden once the server agreed, whatever the stored list still says. */
    private data class Local(
        val deleted: Set<String> = emptySet(),
        val undoable: String? = null,
        val loadError: AppError? = null,
        val pulling: Boolean = false,
        val starting: Boolean = false,
        val problem: AppError? = null,
    ) {
        fun withProblem(error: AppError?) =
            if (error == null || error == AppError.SignedOut) this else copy(problem = error)
    }

    /** The conversation being started is to be opened, with [draft] in its composer. */
    private class Opening(val draft: String?)

    private var opening: Opening? = null

    private val local = MutableStateFlow(Local())
    private var refreshing: Job? = null

    val state: StateFlow<CoachUiState> =
        combine(observeConversations(), aiSharing.declined, local, ::render)
            .onStart { launchRefresh() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CoachUiState())

    private val effectChannel = Channel<CoachEffect>(Channel.BUFFERED)
    val effects: Flow<CoachEffect> = effectChannel.receiveAsFlow()

    init {
        viewModelScope.launch { aiSharing.declined.drop(1).collect { declined -> if (!declined) launchRefresh() } }
    }

    fun onEvent(event: CoachEvent) {
        when (event) {
            CoachEvent.Reload -> launchRefresh()
            CoachEvent.Refresh -> {
                local.update { it.copy(pulling = true) }
                launchRefresh()
            }
            is CoachEvent.Open -> open(event.id)
            is CoachEvent.New -> start(event.reflection, draft = null)
            is CoachEvent.Ask -> start(reflection = false, event.draft)
            is CoachEvent.Delete -> delete(event.id)
            is CoachEvent.UndoDelete -> undoDelete(event.id)
            is CoachEvent.CommitDelete -> commitDelete(event.id)
            CoachEvent.DismissProblem -> local.update { it.copy(problem = null) }
        }
    }

    private fun render(stored: Cached<List<ConversationSummary>>?, declined: Boolean, local: Local): CoachUiState {
        val failure = local.loadError?.takeIf { it != AppError.SignedOut }
        return CoachUiState(
            aiOff = declined,
            conversations =
                when {
                    stored != null ->
                        Loadable.Content(stored.value.filterNot { it.id in local.deleted }, refreshing = local.pulling)
                    failure != null && !local.pulling -> Loadable.Failed(failure)
                    else -> Loadable.Loading
                },
            stale =
                stored
                    ?.refreshError
                    ?.takeIf { it != AppError.SignedOut && it != AppError.Storage }
                    ?.let { staleness(it, stored.fetchedAt, clock) },
            now = clock.instant(),
            undoable = local.undoable,
            starting = local.starting,
            problem = local.problem,
        )
    }

    /** Joins a refresh already running. */
    private fun launchRefresh() {
        if (refreshing?.isActive == true) return
        refreshing = viewModelScope.launch {
            val outcome = if (aiSharing.declined.first()) null else refreshConversations()
            local.update { it.copy(loadError = (outcome as? Outcome.Err)?.error, pulling = false) }
        }
    }

    /**
     * Starts one conversation however often it is asked for, and opens it unless a row was opened meanwhile. An ask
     * that comes while one is starting gives that one its draft.
     */
    private fun start(reflection: Boolean, draft: String?) {
        opening = Opening(draft ?: opening?.draft)
        if (local.value.starting) return
        local.update { it.copy(starting = true) }
        viewModelScope.launch {
            // Declined: the tab says AI is off, and a thread could not answer.
            val kind = if (reflection) ConversationKind.Reflection else ConversationKind.Chat
            val outcome = if (aiSharing.declined.first()) null else startConversation(kind)
            if (outcome is Outcome.Ok) {
                opening?.let { effectChannel.trySend(CoachEffect.Open(outcome.value.id, it.draft)) }
                launchRefresh()
            }
            opening = null
            local.update { it.copy(starting = false).withProblem((outcome as? Outcome.Err)?.error) }
        }
    }

    private fun open(id: String) {
        opening = null
        effectChannel.trySend(CoachEffect.Open(id, draft = null))
    }

    /** Gone from the list at once, as iOS; a swipe is easily made by mistake, so the server hears of it later. */
    private fun delete(id: String) {
        if (id in local.value.deleted) return
        local.value.undoable?.let(::commitDelete)
        local.update { it.copy(deleted = it.deleted + id, undoable = id) }
    }

    private fun undoDelete(id: String) {
        if (local.value.undoable == id) local.update { it.copy(deleted = it.deleted - id, undoable = null) }
    }

    /** The row comes back, with the reason, when the server did not delete it. */
    private fun commitDelete(id: String) {
        if (local.value.undoable != id) return
        local.update { it.copy(undoable = null) }
        viewModelScope.launch {
            val error = (deleteConversation(id) as? Outcome.Err)?.error ?: return@launch
            local.update { it.copy(deleted = it.deleted - id).withProblem(error) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
