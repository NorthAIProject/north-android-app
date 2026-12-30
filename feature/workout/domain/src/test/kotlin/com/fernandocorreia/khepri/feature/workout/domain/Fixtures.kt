package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.SetEntry
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.session.LiftSets
import com.fernandocorreia.khepri.feature.workout.domain.session.OwedEnds
import com.fernandocorreia.khepri.feature.workout.domain.session.RestAlerts
import com.fernandocorreia.khepri.feature.workout.domain.session.SessionEnds
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPorts
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPresence
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutSession
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutStore
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutTimer
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

internal const val SQUAT = "goblet squat"
internal val offline = AppError.Network(interrupted = false)

/** Two sets of squats with 90 s rest, then one set of push-ups. */
internal val fullBody =
    WorkoutDay(
        "Monday",
        "Full body",
        listOf(
            WorkoutExercise("Goblet squat", sets = 2, reps = "8", restSeconds = 90),
            WorkoutExercise("Push-up", sets = 1, reps = "AMRAP", restSeconds = 60),
        ),
    )

internal fun set(weightKg: Double, reps: Int, kind: SetKind = SetKind.Work, rir: Int? = null) =
    SetEntry(weightKg, reps, kind, rir)

internal fun recorded(
    id: String,
    status: RecordedSession.Status = RecordedSession.Status.Active,
    startedAt: Instant? = null,
) = RecordedSession(id, "Strength training (general)", status, startedAt = startedAt)

internal fun loggedSquat(
    id: String,
    setNumber: Int,
    upload: SetUpload,
    kind: SetKind = SetKind.Work,
    rir: Int? = null,
) = LoggedSet(id, SQUAT, "Goblet squat", null, setNumber, 20.0, 8, kind, rir, Instant.EPOCH, upload)

/** A workout on the test's own clock, with everything around it faked. */
internal class Gym(private val test: TestScope) {
    val timer = FakeTimer()
    val lifts = FakeLifts()
    val store = MemoryStore(lifts)
    val owed = MemoryEnds()
    val presence = FakePresence()
    val alerts = FakeAlerts()
    val bus = FakeDataChangeBus()
    val finished = mutableListOf<Pair<Instant, Instant>>()

    /** Runs as a finished workout is told to the phone's health record. */
    var onFinished: suspend () -> Unit = {}
    private var slept = 0L
    val clock: Clock = SchedulerClock { test.testScheduler.currentTime + slept }

    val ports =
        WorkoutPorts(
            timer,
            lifts,
            SessionEnds(timer, owed, bus, clock),
            store,
            presence,
            alerts,
            { start, end ->
                finished += start to end
                onFinished()
            },
            NoGrace,
            bus,
        )

    val now: Instant
        get() = clock.instant()

    fun begin(day: WorkoutDay = fullBody): WorkoutSession = requireNotNull(beginOrNull(day)).also { test.runCurrent() }

    fun beginOrNull(day: WorkoutDay, previous: WorkoutSession? = null): WorkoutSession? =
        WorkoutSession.begin(day, ports, clock, test.backgroundScope, previous)

    fun resume(workout: Workout): WorkoutSession =
        WorkoutSession.resume(workout, ports, clock, test.backgroundScope).also { test.runCurrent() }

    /** Does one thing and lets everything it started finish. */
    fun WorkoutSession.does(step: WorkoutSession.() -> Unit): Workout {
        step()
        test.runCurrent()
        return workout.value
    }

    /** Time passes and nothing runs, as with the phone asleep. */
    fun asleep(by: Duration) {
        slept += by.toMillis()
    }

    fun later(by: Duration) {
        test.testScheduler.advanceTimeBy(by.toMillis())
        test.runCurrent()
    }
}

/** Time as the test's scheduler has it, so a wait and the clock agree. */
private class SchedulerClock(private val elapsed: () -> Long) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = Instant.ofEpochSecond(START, MICROS).plusMillis(elapsed())

    private companion object {
        const val START = 1_800_000_000L

        /** A phone's clock is finer than the milliseconds the database and the server's requests keep. */
        const val MICROS = 456_000L
    }
}

private object NoGrace : BackgroundGrace {
    override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

    override fun heldSince(since: Instant) = false
}

internal class FakeTimer : WorkoutTimer {
    val calls = mutableListOf<String>()
    var start: Outcome<RecordedSession> = Outcome.Ok(recorded("s1"))
    var open: Outcome<RecordedSession?> = Outcome.Ok(null)
    var stop: Outcome<RecordedSession>? = null
    var cancel: Outcome<Unit> = Outcome.Ok(Unit)
    var log: Outcome<RecordedSession> = Outcome.Ok(recorded("late", RecordedSession.Status.Completed))
    var recent: Outcome<List<RecordedSession>> = Outcome.Ok(emptyList())

    /** Holds the answer to a start until it completes. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun start(planWeekday: String): Outcome<RecordedSession> {
        calls += "start $planWeekday"
        gate?.await()
        return start
    }

    override suspend fun open() = open

    override suspend fun recent() = recent

    override suspend fun pause(id: String) = answer("pause", id, RecordedSession.Status.Paused)

    override suspend fun resume(id: String) = answer("resume", id, RecordedSession.Status.Active)

    override suspend fun stop(id: String): Outcome<RecordedSession> {
        val answer = answer("stop", id, RecordedSession.Status.Completed)
        return stop ?: answer
    }

    override suspend fun cancel(id: String): Outcome<Unit> {
        calls += "cancel $id"
        return cancel
    }

    override suspend fun log(startedAt: Instant, moving: Duration): Outcome<RecordedSession> {
        calls += "log ${moving.toMinutes()}"
        return log
    }

    private fun answer(call: String, id: String, status: RecordedSession.Status): Outcome<RecordedSession> {
        calls += "$call $id"
        return Outcome.Ok(recorded(id, status))
    }
}

internal class FakeLifts : LiftSets {
    var last: Outcome<Map<String, List<PastSet>>> = Outcome.Ok(emptyMap())
    var next: Outcome<Map<String, NextSet>> = Outcome.Ok(emptyMap())

    /** Answers for the next sends, in order; after them every set is taken. */
    val failures = ArrayDeque<AppError>()
    val sent = mutableListOf<LoggedSet>()
    val sessions = mutableListOf<String?>()

    /** Holds the answers to every send until it completes. */
    var gate: CompletableDeferred<Unit>? = null
    val deleted = mutableListOf<String>()

    override suspend fun last(keys: List<String>) = last

    override suspend fun next(keys: List<String>) = next

    override suspend fun log(set: LoggedSet, sessionId: String?): Outcome<String> {
        sent += set
        sessions += sessionId
        gate?.await()
        return failures.removeFirstOrNull()?.let { Outcome.Err(it) } ?: Outcome.Ok("set-${sent.size}")
    }

    override suspend fun delete(id: String): Outcome<Unit> {
        deleted += id
        return Outcome.Ok(Unit)
    }
}

internal class MemoryStore(private val lifts: FakeLifts) : WorkoutStore {
    var saved: Workout? = null
        private set

    /** For each write, how many sets had been sent before it and how many it holds. */
    val order = mutableListOf<Pair<Int, Int>>()

    override suspend fun load() = saved

    override suspend fun save(workout: Workout) {
        order += lifts.sent.size to workout.logged.size
        saved = workout
    }

    override suspend fun clear() {
        saved = null
    }
}

internal class MemoryEnds : OwedEnds {
    val kept = mutableListOf<OwedEnd>()

    override suspend fun all() = kept.toList()

    override suspend fun add(end: OwedEnd) {
        remove(end)
        kept += end.copy(startedAt = end.startedAt.kept(), endedAt = end.endedAt.kept())
    }

    override suspend fun remove(end: OwedEnd) {
        kept.removeAll { it.startedAt == end.startedAt.kept() }
    }

    /** As a column of the database keeps it. */
    private fun Instant.kept() = truncatedTo(ChronoUnit.MILLIS)
}

internal class FakePresence : WorkoutPresence {
    var shown: Workout? = null
    var ended = false

    override fun show(workout: Workout) {
        shown = workout
    }

    override fun end() {
        ended = true
    }
}

internal class FakeAlerts : RestAlerts {
    /** The alert waiting to go off, or up. */
    var waiting: RestEnd? = null

    /** The alarm going off. */
    var goOff: () -> Unit = {}

    /** Every rest said to be over. */
    val rung = mutableListOf<RestEnd>()

    override fun schedule(rest: RestEnd, onOver: () -> Unit) {
        waiting = rest
        goOff = onOver
    }

    override fun ring(rest: RestEnd) {
        rung += rest
    }

    override fun cancel() {
        waiting = null
    }
}
