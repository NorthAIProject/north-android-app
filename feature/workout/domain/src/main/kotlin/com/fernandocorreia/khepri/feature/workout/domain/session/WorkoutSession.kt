package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Clock
import java.time.Duration
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One training day, done: set by set, with rest between, timed on the server so the web, the coach and calorie totals
 * see it (iOS `WorkoutSession`).
 *
 * It never waits on the network: the server's session is joined when it answers, and when the server refuses the
 * workout goes on and the finish says why it was not recorded. Nor does it depend on the app staying alive: every
 * change is written down, and [resume] picks it up from there.
 *
 * Not thread safe: [scope] runs on one thread, and every function is called on it. They all return at once.
 */
class WorkoutSession
private constructor(
    initial: Workout,
    private val ports: WorkoutPorts,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val state = MutableStateFlow(initial)
    val workout: StateFlow<Workout> = state.asStateFlow()

    private val record = WorkoutRecord(ports.store, state)
    private val server = ServerSession(ports.timer, scope, state, record)
    private val uploads = SetUploads(ports.lifts, scope, state, record, server::id)
    private val outside = WorkoutOutside(ports, clock, scope, ::endRest)

    /**
     * The set in hand is done: rest, then the next one; or the workout is. With an [entry] it is logged, here at once
     * and on the server as soon as it answers. A warm-up is logged but leaves the plan where it is.
     */
    fun completeSet(entry: SetEntry? = null) {
        val before = state.value
        if (before.phase != WorkoutPhase.Working || before.isPaused) return
        val set = entry?.let { before.setDone(it, UUID.randomUUID().toString(), clock.instant()) }
        if (set != null) {
            state.update { it.copy(logged = it.logged + set) }
            uploads.send(set)
        }
        when {
            entry?.kind?.counts == false -> Unit
            before.isLastSet -> {
                state.update { it.copy(completedSets = it.completedSets + 1) }
                finish()
            }
            else -> change { afterSet(clock.instant()) }
        }
    }

    fun endRest(): Unit = change { withoutRest() }

    fun extendRest(by: Duration): Unit = change { withLongerRest(by, clock.instant()) }

    fun pause() {
        if (state.value.isOver || state.value.isPaused) return
        change { paused(clock.instant()) }
        server.pause()
    }

    fun unpause() {
        if (!state.value.isPaused) return
        change { resumed(clock.instant()) }
        server.resume()
    }

    /** The app is in front again: a rest that ran out is over, and the sets the server missed go again now. */
    fun onForeground() {
        if (state.value.isOver) return
        change { at(clock.instant()) }
        uploads.retryFailed()
    }

    /** Ends the workout and records it, sets done or not. The workout is over at once; the server's part follows. */
    fun finish() {
        if (state.value.isOver) return
        val end = clock.instant()
        over(WorkoutPhase.Finished(end)) {
            ports.finished.finished(state.value.startedAt, end)
            uploads.finish()
            server.stop()
        }
    }

    /** Throws the workout away, here and on the server. */
    fun discard() {
        if (state.value.isOver) return
        over(WorkoutPhase.Discarded) {
            uploads.takeBack()
            server.cancel()
        }
    }

    private fun over(phase: WorkoutPhase, serverSide: suspend () -> Unit) {
        state.update { it.resumed(clock.instant()).copy(phase = phase) }
        outside.end()
        scope.launch {
            ports.grace.run("workout") {
                record.write()
                serverSide()
                ports.bus.changed(DataScope.Training)
            }
        }
    }

    private fun change(step: Workout.() -> Workout) {
        val before = state.value
        val after = before.step()
        if (after == before) return
        state.value = after
        outside.show(after)
        scope.launch { record.write() }
    }

    /**
     * What each set starts from. Last time's numbers come back with a workout picked up again and stay as they were:
     * asked for in the middle of it, "last time" could be today. Suggestions are not kept, so they are asked for again.
     */
    private fun readPrefill() {
        val keys = state.value.exercises.map { LiftMath.key(it.catalogSlug, it.name) }.distinct().sorted()
        scope.launch {
            val next = async { ports.lifts.next(keys) }
            val last = if (state.value.lastTime.isEmpty()) ports.lifts.last(keys) else null
            if (last is Outcome.Ok) state.update { it.copy(lastTime = last.value) }
            (next.await() as? Outcome.Ok)?.let { answer -> state.update { it.copy(nextSets = answer.value) } }
            record.write()
        }
    }

    companion object {
        /** Starts [day] now; null when it has nothing to do. */
        fun begin(day: WorkoutDay, ports: WorkoutPorts, clock: Clock, scope: CoroutineScope): WorkoutSession? {
            if (day.exercises.isEmpty()) return null
            return WorkoutSession(Workout(day, clock.instant()), ports, clock, scope).apply {
                ports.presence.show(state.value)
                scope.launch { record.write() }
                server.start()
                readPrefill()
            }
        }

        /** Picks up [workout] where a killed app left it. Sets the server never answered for are sent again. */
        fun resume(workout: Workout, ports: WorkoutPorts, clock: Clock, scope: CoroutineScope): WorkoutSession =
            WorkoutSession(workout.at(clock.instant()), ports, clock, scope).apply {
                outside.show(state.value)
                scope.launch { record.write() }
                if (workout.recorded == null) server.rejoin()
                readPrefill()
                uploads.sendUnanswered()
            }
    }
}
