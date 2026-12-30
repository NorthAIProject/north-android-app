package com.fernandocorreia.khepri.feature.workout.domain.session

import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

    internal val record = WorkoutRecord(ports.store, state)
    private val server = ServerSession(ports.timer, ports.ends, scope, state, record)
    private val end = ServerEnd(ports.ends, server, state)
    private val uploads = SetUploads(ports.lifts, scope, state, record) { server.id() ?: end.openSession }
    private val outside = WorkoutOutside(ports, clock, scope, ::endRest)

    /** Telling the server of the end, once the workout is over. */
    internal var ending: Job? = null
        private set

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

    /**
     * The app is in front again: a rest that ran out is over, and what the server missed goes again now, after the
     * finish too.
     */
    fun onForeground() {
        when (state.value.phase) {
            WorkoutPhase.Discarded -> Unit
            is WorkoutPhase.Finished -> {
                val before = ending
                ending = scope.launch {
                    before?.join()
                    uploads.finish()
                    if (end.tellAgain()) ports.bus.changed(DataScope.Training)
                }
            }
            else -> {
                change { at(clock.instant()) }
                outside.seen(state.value)
                uploads.retryFailed()
            }
        }
    }

    /** Ends the workout and records it, sets done or not. The workout is over at once; the server's part follows. */
    fun finish() {
        if (state.value.isOver) return
        val now = clock.instant()
        over(WorkoutPhase.Finished(now), now) {
            coroutineScope {
                // Beside the server's part, not before it: the server times the end to when it hears of it.
                launch { ports.finished.finished(state.value.startedAt, now) }
                uploads.finish()
                end.tell(now)
            }
        }
    }

    /** Throws the workout away, here and on the server. */
    fun discard() {
        if (state.value.isOver) return
        val now = clock.instant()
        over(WorkoutPhase.Discarded, now) {
            uploads.takeBack()
            end.tell(now)
        }
    }

    private fun over(phase: WorkoutPhase, at: Instant, serverSide: suspend () -> Unit) {
        state.update { it.resumed(at).copy(phase = phase) }
        outside.end()
        ending = scope.launch {
            ports.grace.run(GraceNames.WORKOUT) {
                end.owe(at)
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
     * asked for once a set is done, "last time" would be today. Suggestions are not kept, so they are asked for again.
     */
    private fun readPrefill() {
        val keys = state.value.exercises.map { LiftMath.key(it.catalogSlug, it.name) }.distinct().sorted()
        scope.launch {
            val next = async { ports.lifts.next(keys) }
            val isKnown = state.value.lastTime.isNotEmpty() || state.value.logged.isNotEmpty()
            val last = if (isKnown) null else ports.lifts.last(keys)
            if (last is Outcome.Ok) state.update { it.copy(lastTime = last.value) }
            (next.await() as? Outcome.Ok)?.let { answer -> state.update { it.copy(nextSets = answer.value) } }
            record.write()
        }
    }

    companion object {
        /**
         * Starts [day] now; null when it has nothing to do. The server's timer waits for [previous], so that the two
         * never share a session.
         */
        fun begin(
            day: WorkoutDay,
            ports: WorkoutPorts,
            clock: Clock,
            scope: CoroutineScope,
            previous: WorkoutSession? = null,
        ): WorkoutSession? {
            if (day.exercises.isEmpty()) return null
            // The start tells one workout from another, here, in the database and on the server: all three keep
            // milliseconds.
            val start = clock.instant().truncatedTo(ChronoUnit.MILLIS)
            return WorkoutSession(Workout(day, start), ports, clock, scope).apply {
                ports.presence.show(state.value)
                scope.launch { record.write() }
                server.start { previous?.ending?.join() }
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
