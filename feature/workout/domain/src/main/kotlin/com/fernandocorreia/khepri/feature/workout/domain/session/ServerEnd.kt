package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The end of a workout that is over, on the server: recorded when it was finished, gone when discarded. */
internal class ServerEnd(
    private val ends: SessionEnds,
    private val server: ServerSession,
    private val workout: MutableStateFlow<Workout>,
) {
    /** The end the server has not answered for. */
    private var unanswered: OwedEnd? = null

    /** The session still to be ended, which the workout no longer shows as recorded. Its late sets belong to it. */
    val openSession: String?
        get() = unanswered?.sessionId

    /** Writes down that the session is to end, if its id is known. */
    suspend fun owe(at: Instant) {
        workout.value.recorded?.let { ends.owe(endOf(it.id, at)) }
    }

    suspend fun tell(at: Instant): Unit = server.inOrder { tell(endOf(it, at)) }

    /** Tries once more what the server did not answer for. */
    suspend fun tellAgain() {
        unanswered?.let { tell(it) }
    }

    private suspend fun tell(end: OwedEnd) {
        val answer = ends.end(end)
        unanswered = end.takeIf { ends.owes(it.sessionId) }
        workout.update {
            when (answer) {
                is Outcome.Ok -> it.copy(recorded = answer.value, notice = it.notice.unlessNotStopped())
                is Outcome.Err -> it.copy(recorded = null, notice = WorkoutNotice.NotStopped(answer.error))
            }
        }
    }

    private fun endOf(id: String, at: Instant) =
        workout.value.let {
            OwedEnd(id, it.startedAt, at, it.movingTime(at), it.phase == WorkoutPhase.Discarded)
        }

    private fun WorkoutNotice?.unlessNotStopped() = takeUnless { it is WorkoutNotice.NotStopped }
}
