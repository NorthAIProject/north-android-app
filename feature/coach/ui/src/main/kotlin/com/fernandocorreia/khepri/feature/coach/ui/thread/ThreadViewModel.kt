package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.job

/**
 * A thread on screen: its [ConversationStore], and the words in the composer kept across process death. The store works
 * on the account's scope, so a reply on its way or an approval being answered goes on after Back, as iOS, and stops at
 * sign-out; anything else stops with the screen.
 */
@HiltViewModel(assistedFactory = ThreadViewModel.Factory::class)
class ThreadViewModel
@AssistedInject
constructor(
    @Assisted conversationId: String,
    stores: ConversationStore.Factory,
    private val saved: SavedStateHandle,
    @AccountScope account: CoroutineScope,
    dispatchers: DispatcherProvider,
) : ViewModel() {
    private val work = CoroutineScope(SupervisorJob(account.coroutineContext.job) + dispatchers.main)
    private val store = stores.create(conversationId, work)
    private var opened = false

    init {
        saved.get<String>(COMPOSER)?.let { store.onEvent(ThreadEvent.ComposerChanged(it)) }
    }

    /** The first subscriber opens the conversation. */
    val state: StateFlow<ThreadUiState> =
        store.state
            .onStart {
                // A later subscriber (back after a while) does nothing: Foreground recovers what is owed, and a refresh
                // would drop an unsent question or a stopped reply.
                if (!opened) {
                    opened = true
                    store.open()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), store.state.value)

    val effects: Flow<ThreadEffect> = store.effects

    fun onEvent(event: ThreadEvent) {
        store.onEvent(event)
        // Typed, or emptied by a Send.
        saved[COMPOSER] = store.state.value.composer
    }

    override fun onCleared() {
        store.leave(work)
    }

    @AssistedFactory
    interface Factory {
        fun create(conversationId: String): ThreadViewModel
    }

    private companion object {
        const val COMPOSER = "composer"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
