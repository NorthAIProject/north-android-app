package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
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
    private val newChats: NewChats,
    private val aiSharing: AiSharing,
    private val clock: Clock,
) : ViewModel() {
    /** [deleted] rows stay hidden once the server agreed, whatever the stored list still says. */
    private data class Local(
        val deleted: Set<String> = emptySet(),
        val loadError: AppError? = null,
        val pulling: Boolean = false,
        val problem: AppError? = null,
    )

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
            is CoachEvent.New -> start(event.reflection, draft = null)
            is CoachEvent.Ask -> start(reflection = false, event.draft)
            is CoachEvent.Delete -> delete(event.id)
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

    private fun start(reflection: Boolean, draft: String?) {
        viewModelScope.launch {
            // The tab says AI is off; a thread could not answer.
            if (aiSharing.declined.first()) return@launch
            newChats.start(
                viewModelScope,
                reflection,
                onStarted = { effectChannel.trySend(CoachEffect.Open(it, draft)) },
                onFailed = { error -> local.update { it.copy(problem = error) } },
            )
        }
    }

    /** Gone from the list at once, as iOS; back, with the reason, when the server did not delete it. */
    private fun delete(id: String) {
        local.update { it.copy(deleted = it.deleted + id) }
        viewModelScope.launch {
            val error = (deleteConversation(id) as? Outcome.Err)?.error ?: return@launch
            local.update {
                it.copy(
                    deleted = it.deleted - id,
                    problem = error.takeIf { cause -> cause != AppError.SignedOut } ?: it.problem,
                )
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
