package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Ends the server's sessions, and goes on owing each end until the server has answered for it. */
@Singleton
class SessionEnds
@Inject
constructor(private val timer: WorkoutTimer, private val owed: OwedEnds, private val clock: Clock) {
    private val order = Mutex()

    /** Writes [end] down, to be settled later even if the app is killed now. */
    suspend fun owe(end: OwedEnd): Unit = order.withLock { owed.add(end) }

    /** Ends it now; answers with the finished session, or null for a discarded one. */
    suspend fun end(end: OwedEnd): Outcome<RecordedSession?> = order.withLock {
        owed.add(end)
        settle(end)
    }

    /** Tries every end still owed again. */
    suspend fun settleAll(): Unit = order.withLock { owed.all().forEach { settle(it) } }

    /** Whether [sessionId] is one that should be over, and so is nobody's to join. */
    suspend fun owes(sessionId: String): Boolean = owed.all().any { it.sessionId == sessionId }

    private suspend fun settle(end: OwedEnd): Outcome<RecordedSession?> {
        val isLate = Duration.between(end.endedAt, clock.instant()) > LATE
        val answer = if (end.discarded || isLate) timer.cancel(end.sessionId) else timer.stop(end.sessionId)
        if (answer is Outcome.Err && answer.error.mayPass()) return answer
        owed.remove(end.sessionId)
        return when (answer) {
            is Outcome.Err -> answer
            // The server times a stop to its own now, which by then would add the wait to the workout.
            is Outcome.Ok -> if (isLate && !end.discarded) timer.log(end.startedAt, end.moving) else answer.session()
        }
    }

    private fun Outcome.Ok<Any>.session() = Outcome.Ok(value as? RecordedSession)

    /** Not the server's word on this session, so asking again can still end it. */
    private fun AppError.mayPass() =
        isWorthRetrying() || this is AppError.Unauthorized || this == AppError.SignedOut || this == AppError.Locked

    private companion object {
        val LATE: Duration = Duration.ofMinutes(10)
    }
}
