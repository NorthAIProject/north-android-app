package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.OrbHint
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.ui.thread.ConversationStore
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadEvent
import com.fernandocorreia.khepri.feature.coach.ui.thread.ThreadPhase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * iOS `QuickCoachSession`, typed: the orb, and visits to the overlay. Each visit is a normal Coach chat, made when its
 * first message goes, so opening and closing leaves nothing behind. It lives as long as the tabs' owner, so a rotation
 * keeps it; another account finds it closed. A visit runs on the account's scope: an approval answered before Close
 * goes on after it, also when the tabs' owner is gone, and stops at sign-out. Speech comes in Phase 4.
 */
@HiltViewModel
class QuickCoachViewModel
@Inject
constructor(
    private val startConversation: StartConversation,
    private val stores: ConversationStore.Factory,
    private val hint: OrbHint,
    aiSharing: AiSharing,
    tour: GuidedTour,
    signedIn: SignedInState,
    @AccountScope private val account: CoroutineScope,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    /** From the orb held until the overlay closes; its work stops with [scope]. */
    private class Visit(val scope: CoroutineScope) {
        var store: ConversationStore? = null
    }

    private var visit: Visit? = null

    /** Closed visits still taking a decided approval's reply. */
    private val leaving = mutableSetOf<Visit>()

    /** Kept here, so a rotation is not taken for a move. */
    private var place: Route? = null
    private val mutable = MutableStateFlow(QuickCoachUiState())

    val state: StateFlow<QuickCoachUiState> =
        combine(mutable, aiSharing.declined, tour.current, hint.shown) { current, declined, step, hinting ->
                val orb = if (hinting) Orb.WithHint else Orb.Shown
                current.copy(orb = if (declined || step != null) Orb.Hidden else orb)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), QuickCoachUiState())

    init {
        viewModelScope.launch { signedIn.account.drop(1).collect { close() } }
    }

    fun onEvent(event: QuickCoachEvent) {
        val store = visit?.store
        when (event) {
            QuickCoachEvent.Open -> open()
            is QuickCoachEvent.DraftChanged -> mutable.update { it.copy(draft = event.text) }
            QuickCoachEvent.Send -> send()
            QuickCoachEvent.Stop -> store?.onEvent(ThreadEvent.Stop)
            is QuickCoachEvent.Decide -> store?.onEvent(ThreadEvent.Decide(event.approve))
            is QuickCoachEvent.Rate -> store?.onEvent(ThreadEvent.Rate(event.messageId, event.helpful))
            is QuickCoachEvent.Moved -> {
                if (place != null && event.place != place) close()
                place = event.place
            }
            QuickCoachEvent.Foreground -> stores().forEach { it.onEvent(ThreadEvent.Foreground) }
            QuickCoachEvent.Background -> stores().forEach { it.onEvent(ThreadEvent.Background) }
            QuickCoachEvent.Close -> close()
        }
    }

    private fun open() {
        viewModelScope.launch { hint.held() }
        if (visit != null) return
        visit = Visit(CoroutineScope(SupervisorJob(account.coroutineContext.job) + dispatchers.main))
        mutable.value = QuickCoachUiState(open = true)
    }

    /**
     * Everything of the visit ends, but an approval being answered: the server runs its tools and waits to be asked for
     * the reply, so that goes on unseen, as iOS.
     */
    private fun close() {
        val leaving = visit ?: return
        visit = null
        mutable.value = QuickCoachUiState()
        val store = leaving.store
        if (store?.decision?.isActive != true) {
            leaving.scope.cancel()
            return
        }
        this.leaving += leaving
        leaving.scope.launch {
            try {
                store.decision?.join()
                // Also through a cut reply: the store asks the server until it has it.
                store.state.first { it.phase != ThreadPhase.Replying && it.owed == null }
            } finally {
                this@QuickCoachViewModel.leaving -= leaving
                leaving.scope.cancel()
            }
        }
    }

    private fun stores(): List<ConversationStore> = listOfNotNull(visit?.store) + leaving.mapNotNull { it.store }

    override fun onCleared() = close()

    /** Sends the draft, making the chat first if this is the visit's first message. On failure the draft stays. */
    private fun send() {
        val sending = visit ?: return
        if (!mutable.value.canSend) return
        mutable.update { it.copy(submitting = true, notice = null) }
        sending.scope.launch {
            val ready = ready(sending)
            val text = mutable.value.draft
            // Emptied while the chat was made: nothing to send, and the chat waits for the next words.
            if (ready is Outcome.Ok && ready.value.state.value.canSend && text.isNotBlank()) {
                mutable.update { it.copy(draft = "", submitting = false) }
                ready.value.onEvent(ThreadEvent.ComposerChanged(text))
                ready.value.onEvent(ThreadEvent.Send)
            } else {
                val error = (ready as? Outcome.Err)?.error?.takeIf { it != AppError.SignedOut }
                mutable.update { it.copy(submitting = false, notice = error) }
            }
        }
    }

    /** The visit's chat, made and loaded. */
    private suspend fun ready(sending: Visit): Outcome<ConversationStore> {
        val store =
            sending.store
                ?: when (val started = startConversation(ConversationKind.Chat)) {
                    is Outcome.Ok -> follow(sending, started.value.id)
                    is Outcome.Err -> return started
                }
        if (store.state.value.phase is ThreadPhase.Failed) store.onEvent(ThreadEvent.Refresh)
        val phase = store.state.first { it.phase != ThreadPhase.Loading }.phase
        return if (phase is ThreadPhase.Failed) Outcome.Err(phase.error) else Outcome.Ok(store)
    }

    private fun follow(sending: Visit, id: String): ConversationStore {
        val store = stores.create(id, sending.scope)
        sending.store = store
        mutable.update { it.copy(conversationId = id) }
        store.open()
        sending.scope.launch {
            store.state.collect { thread -> if (visit === sending) mutable.update { it.copy(thread = thread) } }
        }
        return store
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
