package com.fernandocorreia.khepri.feature.coach.ui.list

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * New chat, from the list's header and a thread's: starts a conversation, hands its id over to be opened, and refreshes
 * the stored list so the new one is there on the way back. A second tap while one is starting does nothing.
 */
class NewChats
@Inject
constructor(private val startConversation: StartConversation, private val refreshConversations: RefreshConversations) {
    private var starting: Job? = null

    fun start(scope: CoroutineScope, reflection: Boolean, onStarted: (String) -> Unit, onFailed: (AppError) -> Unit) {
        if (starting?.isActive == true) return
        starting = scope.launch {
            val kind = if (reflection) ConversationKind.Reflection else ConversationKind.Chat
            when (val outcome = startConversation(kind)) {
                is Outcome.Ok -> {
                    onStarted(outcome.value.id)
                    scope.launch { refreshConversations() }
                }
                is Outcome.Err -> if (outcome.error != AppError.SignedOut) onFailed(outcome.error)
            }
        }
    }
}
