package com.fernandocorreia.khepri.core.ui

import com.fernandocorreia.khepri.core.common.Settled
import com.fernandocorreia.khepri.core.model.AppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The kudos taps of a screen, shown at once. While a thing's kudos are being sent, a tap only changes what they end on.
 * The screen draws [wishes] over what the server gave, and [onKept] tells it what the server took.
 */
public class KudosTaps(
    private val scope: CoroutineScope,
    private val send: suspend (id: String, wish: () -> Boolean) -> Settled<Boolean>,
    private val onKept: (id: String, given: Boolean) -> Unit,
) {
    private val asked = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val refusal = MutableStateFlow<Pair<String, AppError>?>(null)

    /** Kudos given or taken back that the server has not answered yet, by id. */
    public val wishes: StateFlow<Map<String, Boolean>> = asked.asStateFlow()

    /** The thing whose kudos the server did not take, and why. */
    public val refused: StateFlow<Pair<String, AppError>?> = refusal.asStateFlow()

    /** Grows with each kudos taken: a read that began before one still has the thing without it. */
    public var changes: Int = 0
        private set

    public fun tap(id: String, given: Boolean) {
        val isSending = id in asked.value
        asked.update { it + (id to given) }
        refusal.value = null
        if (isSending) return
        scope.launch {
            do {
                val answer = send(id) { asked.value.getValue(id) }
                answer.kept?.let {
                    changes++
                    onKept(id, it)
                }
                refusal.value = answer.error?.shown()?.let { id to it }
                // A tap can land after the last answer and before this screen hears of it.
            } while (answer.error == null && asked.value[id] != answer.kept)
            asked.update { it - id }
        }
    }
}
