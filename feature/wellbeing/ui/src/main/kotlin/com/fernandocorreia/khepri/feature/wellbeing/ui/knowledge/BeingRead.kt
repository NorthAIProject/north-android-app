package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

/**
 * Asks [again] every few seconds while there is something the server is still to read, for as long as this flow is
 * collected: combined into a screen's state, that is while the screen is in front. Never for ever: after two minutes
 * without a change it stops, and [gaveUp] is told; one more of [pulls] starts it afresh. Emits at once, so it never
 * holds the state back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Set<String>>.whileBeingRead(
    pulls: Flow<Int>,
    again: () -> Unit,
    gaveUp: () -> Unit,
): Flow<Unit> =
    combine(this, pulls, ::Pair).distinctUntilChanged().transformLatest { (waiting, _) ->
        emit(Unit)
        if (waiting.isNotEmpty()) {
            repeat(TRIES) {
                delay(PERIOD_MS)
                again()
            }
            gaveUp()
        }
    }

private const val PERIOD_MS = 5_000L
private const val TRIES = 24
