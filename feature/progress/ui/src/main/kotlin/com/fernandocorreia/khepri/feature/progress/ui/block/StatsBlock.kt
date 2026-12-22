package com.fernandocorreia.khepri.feature.progress.ui.block

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable

/**
 * One part of a stats screen. Each has its own, so one failing leaves the others standing. [refreshError] is the last
 * refresh that failed over content that stays.
 */
@Immutable
data class StatsBlock<out T>(val shown: Loadable<T> = Loadable.Loading, val refreshError: AppError? = null) {
    val value: T?
        get() = (shown as? Loadable.Content)?.value

    /** The server does not have this yet and nothing is shown: the app is ahead of it. */
    val isMissing: Boolean
        get() = (shown as? Loadable.Failed)?.error is AppError.NotFound

    /**
     * After [outcome]. A failure keeps what is there; one from a server that does not have the block says nothing over
     * it. A sign-out changes nothing.
     */
    internal fun after(outcome: Outcome<@UnsafeVariance T>): StatsBlock<T> =
        when (outcome) {
            is Outcome.Ok -> StatsBlock(Loadable.Content(outcome.value))
            is Outcome.Err ->
                when {
                    outcome.error == AppError.SignedOut -> this
                    shown is Loadable.Content -> copy(refreshError = outcome.error.takeIf { it !is AppError.NotFound })
                    else -> StatsBlock(Loadable.Failed(outcome.error))
                }
        }
}
