package com.fernandocorreia.khepri.core.ui

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A [LoadedPage] of something held only as long as its screen. It is read each time [state] is watched again. */
public class LivePage<T : Any>(
    private val clock: Clock,
    scope: CoroutineScope,
    private val load: suspend () -> Outcome<T>,
) {
    private val held = MutableStateFlow<Cached<T>?>(null)
    private val page = LoadedPage(held, ::read, clock, scope)
    public val state: Flow<PageState<T>> = page.state
    public val value: T?
        get() = held.value?.value

    public fun refresh(): Unit = page.refresh()

    public fun reload(): Unit = page.reload()

    /** Shows what a write has just changed, before it is read again. */
    public fun edit(change: (T) -> T): Unit = held.update { it?.copy(value = change(it.value)) }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                // The very page already shown is no newer than when it was read.
                if (answer.value !== value) held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
}
