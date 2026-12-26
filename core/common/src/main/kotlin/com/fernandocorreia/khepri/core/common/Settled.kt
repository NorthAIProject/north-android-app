package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome

/** What the server was left with: [kept] is the last wish it took, null if none, and [error] why it stopped. */
public data class Settled<out T : Any>(val kept: T?, val error: AppError?)

/**
 * Sends a [wish] that can change while it is being sent (kudos, a switch), one request at a time, until the server has
 * the last one. All of it outlives the screen, so leaving after two quick taps still ends on the second.
 */
public suspend fun <T : Any> AccountWrites.settle(
    wish: () -> T,
    send: suspend (T) -> Outcome<Unit>,
): Settled<T> {
    val answer = run {
        var kept: T? = null
        var error: AppError? = null
        while (error == null && kept != wish()) {
            val sent = wish()
            when (val answer = send(sent)) {
                is Outcome.Ok -> kept = sent
                is Outcome.Err -> error = answer.error
            }
        }
        Outcome.Ok(Settled(kept, error))
    }
    return when (answer) {
        is Outcome.Ok -> answer.value
        is Outcome.Err -> Settled(kept = null, answer.error)
    }
}
