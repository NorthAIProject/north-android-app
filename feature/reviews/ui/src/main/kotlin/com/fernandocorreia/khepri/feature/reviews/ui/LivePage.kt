package com.fernandocorreia.khepri.feature.reviews.ui

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A [LoadedPage] of something held only as long as its screen. It is read each time [state] is watched again. */
internal class LivePage<T : Any>(
    private val clock: Clock,
    scope: CoroutineScope,
    private val load: suspend () -> Outcome<T>,
) {
    private val held = MutableStateFlow<Cached<T>?>(null)
    private val page = LoadedPage(held, ::read, clock, scope)
    val state: Flow<PageState<T>> = page.state
    val value: T?
        get() = held.value?.value

    fun refresh() = page.refresh()

    fun reload() = page.reload()

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load()) {
            is Outcome.Ok -> {
                held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
}
