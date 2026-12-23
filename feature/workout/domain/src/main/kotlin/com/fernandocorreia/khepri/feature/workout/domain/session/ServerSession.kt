package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.CLOCK_SLACK
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The server's timer behind a workout. Nothing waits for it but the calls that need its id. */
internal class ServerSession(
    private val timer: WorkoutTimer,
    private val ends: SessionEnds,
    private val scope: CoroutineScope,
    private val workout: MutableStateFlow<Workout>,
    private val record: WorkoutRecord,
) {
    private var joining: Job? = null

    /** The server never said whether it has a session for this workout: it may, and then it is still to be ended. */
    var isUnanswered = true
        private set

    /** A pause, a resume and the stop reach the server in the order they were asked for. */
    private val order = Mutex()

    /**
     * Starts the timer once [before] is done, or joins a session already open on the account: started on the web, or by
     * an earlier run. One that should be over by now is ended first, and never joined.
     */
    fun start(before: suspend () -> Unit) {
        joining = scope.launch {
            before()
            ends.settleAll()
            val answer = timer.start(workout.value.day.weekday)
            if (answer is Outcome.Err) {
                val open = (timer.open() as? Outcome.Ok)?.value?.takeIf { it.canBeJoined() }
                isUnanswered = open == null && answer.error.isWorthRetrying()
                val notice =
                    when {
                        open == null -> WorkoutNotice.NotRecorded(answer.error)
                        // The start did arrive; only its answer was lost.
                        open.isFromHere() -> null
                        else -> WorkoutNotice.Continuing(open.activityName)
                    }
                workout.update { it.copy(recorded = open, notice = notice) }
            } else if (answer is Outcome.Ok) {
                show(answer.value)
            }
            record.write()
        }
    }

    /**
     * For a workout picked up before the server ever answered: joins the session open on the account, if the start did
     * reach the server. Starting one now would time the workout from the wrong moment.
     */
    fun rejoin() {
        joining = scope.launch {
            when (val answer = timer.open()) {
                is Outcome.Ok -> answer.value?.takeIf { it.canBeJoined() }?.let(::show) ?: notRecorded(NEVER_REACHED)
                is Outcome.Err -> notRecorded(answer.error)
            }
            record.write()
        }
    }

    /** The session's id once the server has answered; null when it does not record this workout. */
    suspend fun id(): String? {
        joining?.join()
        return workout.value.recorded?.id
    }

    fun pause() = send { timer.pause(it) }

    fun resume() = send { timer.resume(it) }

    /** Runs [call] with the session's id, if it has one, once everything asked for before has reached the server. */
    suspend fun inOrder(call: suspend (String?) -> Unit): Unit = order.withLock { call(id()) }

    private suspend fun RecordedSession.canBeJoined() = isOpen && !ends.owes(this)

    private fun RecordedSession.isFromHere() = startedAt?.let { it >= workout.value.startedAt - CLOCK_SLACK } == true

    private fun send(call: suspend (String) -> Outcome<RecordedSession>) {
        scope.launch {
            order.withLock {
                when (val answer = call(id() ?: return@withLock)) {
                    is Outcome.Ok -> show(answer.value)
                    is Outcome.Err -> workout.update { it.copy(notice = WorkoutNotice.Problem(answer.error)) }
                }
            }
            record.write()
        }
    }

    private fun show(session: RecordedSession) {
        isUnanswered = false
        workout.update { it.copy(recorded = session) }
    }

    private fun notRecorded(error: AppError) = workout.update {
        it.copy(notice = it.notice ?: WorkoutNotice.NotRecorded(error))
    }

    private companion object {
        val NEVER_REACHED = AppError.Network(interrupted = false)
    }
}
