package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.common.SessionAtAGlance
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Reads again what the widgets show (iOS `Glance.load`). One at a time, so an older answer never replaces a newer. */
@Singleton
class RefreshGlance
@Inject
constructor(
    private val day: DayAtAGlance,
    private val training: SessionAtAGlance,
    private val repository: WidgetRepository,
    private val taps: WidgetTaps,
    @AccountClock private val clock: Clock,
) {
    private val turn = Mutex()

    suspend operator fun invoke(): Outcome<Unit> = turn.withLock { read() }

    /** Only when there is nothing of today yet, as for a widget just placed, or the first one drawn in the morning. */
    suspend fun ifNothingOfToday() {
        turn.withLock { if (repository.glance().first()?.date != LocalDate.now(clock)) read() }
    }

    private suspend fun read(): Outcome<Unit> {
        // Before the answer: one that crosses midnight is then yesterday's, and not shown.
        val date = LocalDate.now(clock)
        return coroutineScope {
            val session = async { training.read() }
            when (val numbers = day.read()) {
                is Outcome.Err -> numbers.also { session.cancel() }
                is Outcome.Ok ->
                    keep(date, session.await()) { Glance(date, numbers.value, it) }
                        .also { if (it is Outcome.Ok) taps.shown() }
            }
        }
    }

    /** Without an answer about the training, today's last one stands: "No plan yet" would be untrue. */
    private suspend fun keep(
        date: LocalDate,
        session: Outcome<GlanceSession?>,
        glance: (GlanceSession?) -> Glance,
    ): Outcome<Unit> {
        val shown = repository.glance().first()?.takeIf { it.date == date }
        return when {
            session is Outcome.Ok -> Outcome.Ok(repository.keep(glance(session.value)))
            shown != null -> Outcome.Ok(repository.keep(glance(shown.session)))
            else -> session as Outcome.Err
        }
    }
}
