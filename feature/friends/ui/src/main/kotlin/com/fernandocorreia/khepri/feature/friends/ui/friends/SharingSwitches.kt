package com.fernandocorreia.khepri.feature.friends.ui.friends

import com.fernandocorreia.khepri.core.common.Settled
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedThing
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The switches of What Followers See. One shows as it flips; the flips are saved in order, ending on the last, and a
 * refusal puts back what the server has. [onKept] tells the screen what that is now.
 */
internal class SharingSwitches(
    private val scope: CoroutineScope,
    private val save: suspend (wish: () -> Sharing) -> Settled<Sharing>,
    private val onKept: (Sharing) -> Unit,
) {
    private val wanted = MutableStateFlow<Sharing?>(null)
    private val refusal = MutableStateFlow<AppError?>(null)

    /** What the switches show while a save is on its way, over what the server has. */
    val wish: StateFlow<Sharing?> = wanted.asStateFlow()
    val error: StateFlow<AppError?> = refusal.asStateFlow()

    /** Grows with each save: a read that began before one still has the old switches. */
    var saves = 0
        private set

    fun flip(server: Sharing, thing: SharedThing, on: Boolean) {
        val before = wanted.value
        var last = (before ?: server).with(thing, on)
        wanted.value = last
        refusal.value = null
        if (before != null) return
        scope.launch {
            do {
                val answer = save { wanted.value?.also { last = it } ?: last }
                answer.kept?.let {
                    saves++
                    onKept(it)
                }
                refusal.value = answer.error?.shown()
            } while (answer.error == null && wanted.value != answer.kept)
            wanted.value = null
        }
    }
}
