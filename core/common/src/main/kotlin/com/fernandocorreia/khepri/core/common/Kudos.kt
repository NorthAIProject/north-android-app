package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome

/** What the server was left with: [kept] is the last kudos it took, null if none, and [error] why it stopped. */
public data class KudosAnswer(val kept: Boolean?, val error: AppError?)

/**
 * Gives kudos or takes them back with [send], one request at a time, until the server has the last [wish]. All of it
 * outlives the screen, so leaving after two quick taps still ends on the second.
 */
public suspend fun AccountWrites.settleKudos(
    wish: () -> Boolean,
    send: suspend (given: Boolean) -> Outcome<Unit>,
): KudosAnswer {
    val answer = run {
        var kept: Boolean? = null
        var error: AppError? = null
        while (error == null && kept != wish()) {
            val sent = wish()
            when (val answer = send(sent)) {
                is Outcome.Ok -> kept = sent
                is Outcome.Err -> error = answer.error
            }
        }
        Outcome.Ok(KudosAnswer(kept, error))
    }
    return when (answer) {
        is Outcome.Ok -> answer.value
        is Outcome.Err -> KudosAnswer(kept = null, answer.error)
    }
}
