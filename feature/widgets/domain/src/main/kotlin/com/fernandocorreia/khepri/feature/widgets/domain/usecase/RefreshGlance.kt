package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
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

    /**
     * Lets go of a day that is over, and answers whether there is nothing of today. A widget that was touched in the
     * last minute is still being drawn by Glance, and looks at the date again only when what is stored changes.
     */
    suspend fun letGoOfYesterday(): Boolean = turn.withLock {
        val date = repository.glance().first()?.date
        val isOver = date != LocalDate.now(clock)
        if (date != null && isOver) repository.forgetDay()
        isOver
    }

    private suspend fun read(): Outcome<Unit> {
        // Before the answer: one that crosses midnight is then yesterday's, and not shown.
        val date = LocalDate.now(clock)
        return coroutineScope {
            val session = async { training.read() }
            when (val numbers = day.read()) {
                is Outcome.Err -> numbers.also { session.cancel() }
                is Outcome.Ok ->
                    repository.keep(glance(date, numbers.value, session.await())).also {
                        if (it is Outcome.Ok) taps.shown()
                    }
            }
        }
    }

    /** Without an answer about the training, today's last one stands. The day does not wait for it. */
    private suspend fun glance(date: LocalDate, day: DayNumbers, session: Outcome<GlanceSession?>): Glance =
        when (session) {
            is Outcome.Ok -> Glance(date, day, session.value)
            is Outcome.Err ->
                repository.glance().first()?.takeIf { it.date == date }?.copy(day = day)
                    ?: Glance(date, day, session = null, isSessionKnown = false)
        }
}
