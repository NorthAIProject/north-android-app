package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.isOf
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Ends the server's sessions, and goes on owing each end until the server has answered for it. */
@Singleton
class SessionEnds
@Inject
constructor(timer: WorkoutTimer, private val owed: OwedEnds, private val bus: DataChangeBus, clock: Clock) {
    private val order = Mutex()
    private val settling = EndSettling(timer, owed, clock)

    /** Writes [end] down, to be settled later even if the app is killed now. */
    suspend fun owe(end: OwedEnd): Unit = order.withLock { owed.add(end) }

    /** The server never had this one after all. */
    suspend fun forget(end: OwedEnd): Unit = order.withLock { owed.remove(end) }

    /** Ends it now; answers with the finished session, or null for a discarded one. */
    suspend fun end(end: OwedEnd): Outcome<RecordedSession?> = order.withLock {
        owed.add(end)
        settle(end)
    }

    /** Tries every end still owed again. */
    suspend fun settleAll(): Unit = order.withLock {
        val answers = owed.all().map { settle(it) }
        if (answers.any { it is Outcome.Ok }) bus.changed(DataScope.Training)
    }

    /** Whether [session] is one that should be over, and so is nobody's to join. */
    suspend fun owes(session: RecordedSession): Boolean = owed.all().any { session.isOf(it) }

    /** What is still to be answered for of [end], which may be less than all of it. */
    suspend fun left(end: OwedEnd): OwedEnd? = owed.all().firstOrNull { it.startedAt == end.startedAt }

    private suspend fun settle(end: OwedEnd): Outcome<RecordedSession?> {
        val answer = settling.settle(end)
        if (answer !is Outcome.Err || !answer.error.mayPass()) owed.remove(end)
        return answer
    }

    /** Not the server's word on this session, so asking again can still end it. */
    private fun AppError.mayPass() =
        isWorthRetrying() || this is AppError.Unauthorized || this == AppError.SignedOut || this == AppError.Locked
}
