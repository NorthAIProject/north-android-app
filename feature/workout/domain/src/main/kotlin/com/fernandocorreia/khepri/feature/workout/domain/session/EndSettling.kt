package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.isOf
import java.time.Clock
import java.time.Duration

/**
 * The calls that end one workout on the server. The server times a stop to its own now, so one told late would count
 * the wait as training: then the session is cancelled and the workout recorded with its real start and length.
 */
internal class EndSettling(private val timer: WorkoutTimer, private val owed: OwedEnds, private val clock: Clock) {
    suspend fun settle(end: OwedEnd): Outcome<RecordedSession?> =
        when {
            end.cancelled -> record(end)
            end.sessionId != null -> settle(end, end.sessionId)
            else ->
                timer.recent().then { all ->
                    val lost = all.firstOrNull { it.isOpen && it.isOf(end) }?.id
                    if (lost == null) {
                        if (end.discarded) NOTHING else record(end)
                    } else {
                        // By the next try it is no longer open, so it could not be found again.
                        val found = end.copy(sessionId = lost)
                        owed.add(found)
                        settle(found, lost)
                    }
                }
        }

    private suspend fun settle(end: OwedEnd, id: String): Outcome<RecordedSession?> =
        when {
            end.discarded -> cancel(id).map { null }
            Duration.between(end.endedAt, clock.instant()) <= LATE -> stop(id)
            else ->
                cancel(id).then { finished ->
                    if (finished != null) {
                        Outcome.Ok(finished)
                    } else {
                        val gone = end.copy(cancelled = true)
                        owed.add(gone)
                        record(gone)
                    }
                }
        }

    /** "Already finished" can be the answer to an earlier try of the same call, so the session itself decides. */
    private suspend fun stop(id: String): Outcome<RecordedSession?> {
        val answer = timer.stop(id)
        if (answer !is Outcome.Err || answer.error !is AppError.Conflict) return answer
        return finished(id).then { if (it != null) Outcome.Ok(it) else answer }
    }

    /**
     * Answers the finished session when a stop had got there first. One that is gone already is as good as cancelled.
     */
    private suspend fun cancel(id: String): Outcome<RecordedSession?> =
        when (val answer = timer.cancel(id)) {
            is Outcome.Ok -> NOTHING
            is Outcome.Err ->
                when (answer.error) {
                    is AppError.Conflict -> finished(id)
                    is AppError.NotFound -> NOTHING
                    else -> answer
                }
        }

    private suspend fun finished(id: String): Outcome<RecordedSession?> =
        timer.recent().map { all ->
            all.firstOrNull { it.id == id && it.status == RecordedSession.Status.Completed }
        }

    /** Records the workout with no session, unless an earlier try did and its answer was lost. */
    private suspend fun record(end: OwedEnd): Outcome<RecordedSession?> =
        timer.recent().then { all ->
            val before = all.firstOrNull {
                it.startedAt == end.startedAt && it.status == RecordedSession.Status.Completed
            }
            if (before != null) Outcome.Ok(before) else timer.log(end.startedAt, end.moving)
        }

    private companion object {
        val LATE: Duration = Duration.ofMinutes(10)
        val NOTHING = Outcome.Ok(null)
    }
}

private suspend fun <T, R> Outcome<T>.then(next: suspend (T) -> Outcome<R>): Outcome<R> =
    when (this) {
        is Outcome.Ok -> next(value)
        is Outcome.Err -> this
    }
