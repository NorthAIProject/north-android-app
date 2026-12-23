package com.fernandocorreia.khepri.core.testing

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** What a repository of one loaded thing holds: [answer] is what a refresh leaves in [held] when it is one. */
public class FakeHeld<T : Any> {
    public val held: MutableStateFlow<Cached<T>?> = MutableStateFlow<Cached<T>?>(null)
    public var answer: Outcome<T> = Outcome.Err(AppError.Network(interrupted = false))
    public var gate: CompletableDeferred<Unit>? = null
    public var refreshes: Int = 0

    public suspend fun refresh(): Outcome<Unit> {
        refreshes++
        gate?.await()
        return when (val answer = answer) {
            is Outcome.Ok -> Outcome.Ok(Unit).also { held.value = Cached(answer.value, Instant.EPOCH) }
            is Outcome.Err -> answer
        }
    }
}
