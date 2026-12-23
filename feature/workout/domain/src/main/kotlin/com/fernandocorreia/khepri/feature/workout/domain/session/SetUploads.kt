package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * Sends each set until the server has it: again after 2 s, 4 s, 8 s and so on up to a minute, for as long as that can
 * help. A set the server refused for what it is waits for [retryFailed].
 */
internal class SetUploads(
    private val lifts: LiftSets,
    private val scope: CoroutineScope,
    private val workout: MutableStateFlow<Workout>,
    private val record: WorkoutRecord,
    private val sessionId: suspend () -> String?,
) {
    private val sending = mutableMapOf<String, Job>()

    /** Tries so far for each set the server has not taken. */
    private val attempts = mutableMapOf<String, Int>()

    /** Sets the server answered no to, so it cannot have them. */
    private val refused = mutableSetOf<String>()
    private var retrying: Job? = null

    /** A set is written down before it leaves: the server must never have one the phone could lose. */
    fun send(set: LoggedSet) {
        if (set.id in sending) return
        attempts[set.id] = triesOf(set) + 1
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                record.write()
                val answer = lifts.log(set, sessionId())
                sending -= set.id
                answered(set, answer)
                record.write()
            }
        sending[set.id] = job
        job.start()
    }

    /** Every set the server never answered for, after the app was killed. */
    fun sendUnanswered() = workout.value.logged.filter { it.upload !is SetUpload.Saved }.forEach(::send)

    /** Every set the server has not taken, now. */
    fun retryFailed() {
        stopRetrying()
        failed.forEach(::send)
    }

    /** One last try for the failed ones, and no more by itself. */
    suspend fun finish() {
        retryFailed()
        settle()
    }

    /**
     * Takes back every set the server has. One whose answer was lost may be there too: sent again under the same id, it
     * comes back with the server's.
     */
    suspend fun takeBack() {
        stopRetrying()
        settle()
        failed.filter { it.id !in refused }.forEach(::send)
        settle()
        workout.value.logged.mapNotNull { it.upload as? SetUpload.Saved }.forEach { lifts.delete(it.id) }
    }

    private suspend fun settle() {
        sending.values.toList().joinAll()
        stopRetrying()
    }

    private fun stopRetrying() {
        retrying?.cancel()
        retrying = null
    }

    private fun answered(set: LoggedSet, answer: Outcome<String>) {
        when (answer) {
            is Outcome.Ok -> {
                attempts -= set.id
                mark(set, SetUpload.Saved(answer.value))
            }
            is Outcome.Err -> {
                mark(set, SetUpload.Failed)
                if (answer.error.isWorthRetrying()) {
                    scheduleRetry()
                } else {
                    attempts[set.id] = MOST_TRIES
                    refused += set.id
                }
            }
        }
    }

    private fun mark(set: LoggedSet, upload: SetUpload) = workout.update {
        it.copy(logged = it.logged.map { one -> if (one.id == set.id) one.copy(upload = upload) else one })
    }

    private fun scheduleRetry() {
        val fewest = failed.minOfOrNull(::triesOf) ?: return
        if (retrying != null || workout.value.isOver || fewest >= MOST_TRIES) return
        retrying = scope.launch {
            delay(minOf(LONGEST_WAIT_MS, FIRST_WAIT_MS shl (fewest - 1)))
            retrying = null
            failed.filter { triesOf(it) < MOST_TRIES }.forEach(::send)
        }
    }

    private val failed: List<LoggedSet>
        get() = workout.value.logged.filter { it.upload == SetUpload.Failed }

    private fun triesOf(set: LoggedSet) = attempts[set.id] ?: 0

    private companion object {
        const val MOST_TRIES = 8
        const val FIRST_WAIT_MS = 2_000L
        const val LONGEST_WAIT_MS = 60_000L
    }
}

private const val REQUEST_TIMEOUT = 408
private const val TOO_MANY_REQUESTS = 429
private const val SERVER_ERRORS = 500

/** The connection or the server's own trouble, not a refusal of the set. */
internal fun AppError.isWorthRetrying(): Boolean =
    when (this) {
        is AppError.Network,
        AppError.InvalidResponse -> true
        is AppError.Server -> status == REQUEST_TIMEOUT || status == TOO_MANY_REQUESTS || status >= SERVER_ERRORS
        else -> false
    }
