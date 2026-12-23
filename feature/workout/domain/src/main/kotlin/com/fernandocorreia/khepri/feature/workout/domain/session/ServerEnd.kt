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

    /** Writes down that the workout is to end on the server, unless the server said no to it. */
    suspend fun owe(at: Instant) {
        val id = workout.value.recorded?.id
        if (id != null || server.isUnanswered) ends.owe(endOf(id, at))
    }

    suspend fun tell(at: Instant): Unit = server.inOrder { id ->
        val end = endOf(id, at)
        if (id != null || server.isUnanswered) tell(end) else ends.forget(end)
    }

    /** Tries once more what the server did not answer for; answers whether it has now. */
    suspend fun tellAgain(): Boolean {
        unanswered?.let { tell(it) } ?: return false
        return unanswered == null
    }

    private suspend fun tell(end: OwedEnd) {
        val answer = ends.end(end)
        unanswered = ends.left(end)
        workout.update {
            when (answer) {
                is Outcome.Ok -> it.copy(recorded = answer.value, notice = it.notice.unlessUnrecorded())
                is Outcome.Err -> it.copy(recorded = null, notice = WorkoutNotice.NotStopped(answer.error))
            }
        }
    }

    private fun endOf(id: String?, at: Instant) =
        workout.value.let {
            OwedEnd(id, it.startedAt, at, it.movingTime(at), it.phase == WorkoutPhase.Discarded)
        }

    private fun WorkoutNotice?.unlessUnrecorded() = takeUnless {
        it is WorkoutNotice.NotStopped || it is WorkoutNotice.NotRecorded
    }
}
