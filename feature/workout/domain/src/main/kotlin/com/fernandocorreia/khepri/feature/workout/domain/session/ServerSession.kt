package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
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
    private val scope: CoroutineScope,
    private val workout: MutableStateFlow<Workout>,
    private val record: WorkoutRecord,
) {
    private var joining: Job? = null

    /** A pause, a resume and the stop reach the server in the order they were asked for. */
    private val order = Mutex()

    /** Starts the timer, or joins a session already open on the account: started on the web, or by an earlier run. */
    fun start() {
        joining = scope.launch {
            val answer = timer.start(workout.value.day.weekday)
            if (answer is Outcome.Err) {
                val open = (timer.open() as? Outcome.Ok)?.value?.takeIf { it.isOpen }
                val notice =
                    open?.let { WorkoutNotice.Continuing(it.activityName) } ?: WorkoutNotice.NotRecorded(answer.error)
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
                is Outcome.Ok -> answer.value?.takeIf { it.isOpen }?.let(::show) ?: notRecorded(NEVER_REACHED)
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

    suspend fun stop() = order.withLock {
        val id = id() ?: return@withLock
        when (val answer = timer.stop(id)) {
            is Outcome.Ok -> show(answer.value)
            is Outcome.Err ->
                workout.update { it.copy(recorded = null, notice = WorkoutNotice.NotStopped(answer.error)) }
        }
    }

    suspend fun cancel() = order.withLock { id()?.let { timer.cancel(it) } }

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

    private fun show(session: RecordedSession) = workout.update { it.copy(recorded = session) }

    private fun notRecorded(error: AppError) = workout.update {
        it.copy(notice = it.notice ?: WorkoutNotice.NotRecorded(error))
    }

    private companion object {
        val NEVER_REACHED = AppError.Network(interrupted = false)
    }
}
