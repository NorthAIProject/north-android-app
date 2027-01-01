package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One tap at a time over all the widgets: one made while another is being saved does nothing. The session holds the
 * sign-out cleaners, this one too, so it is asked for only when a tap comes.
 */
@Singleton
class WidgetTaps @Inject constructor(private val session: Provider<SessionReading>) : SignOutCleaner {
    private val current = MutableStateFlow(TapState.Idle)
    val state: StateFlow<TapState> = current.asStateFlow()

    /** Runs [work] once it is known that somebody is signed in: a tap can be what started the process. */
    suspend fun save(work: suspend () -> Outcome<Unit>) {
        if (current.getAndUpdate { TapState.Saving } == TapState.Saving) return
        var end = TapState.Failed
        try {
            end = if (isSaved(work)) TapState.Idle else TapState.Failed
        } finally {
            current.value = end
        }
    }

    /** What the server has is on screen now, so what became of the last tap can be seen. */
    fun shown() {
        current.compareAndSet(TapState.Failed, TapState.Idle)
    }

    /** With nobody signed in there is nothing to save, and the widget says so itself. */
    private suspend fun isSaved(work: suspend () -> Outcome<Unit>): Boolean =
        when (session.get().settled(TAP_LIMIT)) {
            SessionOutlook.SignedIn ->
                work().let { it is Outcome.Ok || it is Outcome.Err && it.error is AppError.SignedOut }
            SessionOutlook.SignedOut,
            SessionOutlook.Onboarding -> true
            SessionOutlook.Reading,
            SessionOutlook.Unavailable -> false
        }

    override suspend fun afterLogout(reason: SignOutReason) {
        current.value = TapState.Idle
    }

    private companion object {
        val TAP_LIMIT = 8.seconds
    }
}

/** What there is to know once the session has been read, or [limit] has passed. */
suspend fun SessionReading.settled(limit: Duration): SessionOutlook =
    withTimeoutOrNull(limit) { outlook.first { it != SessionOutlook.Reading } } ?: SessionOutlook.Unavailable
