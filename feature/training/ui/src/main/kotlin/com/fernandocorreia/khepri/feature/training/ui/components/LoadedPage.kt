package com.fernandocorreia.khepri.feature.training.ui.components

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.core.ui.staleness
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What a page of one loaded thing shows; [stale] when that is not the server's newest. */
data class PageState<out T>(val content: Loadable<T> = Loadable.Loading, val stale: Staleness? = null)

/**
 * A page of one thing: what is held at once, then the server's. One read runs at a time, and a [reload] during one asks
 * for one more after it.
 */
internal class LoadedPage<T>(
    held: Flow<Cached<T>?>,
    private val read: suspend () -> Outcome<Unit>,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val error = MutableStateFlow<AppError?>(null)
    private val busy = MutableStateFlow(false)
    private var reading: Job? = null
    private var again = false

    val state: StateFlow<PageState<T>> =
        combine(held, error, busy, ::render)
            .onStart { launchRead() }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PageState())

    /** The person asked, so it shows that it is reading. */
    fun refresh() {
        busy.value = true
        launchRead()
    }

    fun reload() {
        if (reading?.isActive == true) again = true else launchRead()
    }

    private fun launchRead() {
        if (reading?.isActive == true) return
        reading = scope.launch {
            do {
                again = false
                error.value = (read() as? Outcome.Err)?.error?.takeUnless { it is AppError.SignedOut }
            } while (again)
            busy.value = false
        }
    }

    private fun render(held: Cached<T>?, error: AppError?, busy: Boolean): PageState<T> =
        when {
            held != null ->
                PageState(
                    Loadable.Content(held.value, refreshing = busy),
                    // After a storage error the newest answer is shown, from memory.
                    error?.takeUnless { it is AppError.Storage }?.let { staleness(it, held.fetchedAt, clock) },
                )
            error != null && !busy -> PageState(Loadable.Failed(error))
            else -> PageState()
        }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
