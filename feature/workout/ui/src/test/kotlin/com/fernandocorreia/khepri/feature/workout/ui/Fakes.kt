package com.fernandocorreia.khepri.feature.workout.ui

import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.WorkoutDays
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.TestDispatcherProvider
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession.Status
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.session.LiftSets
import com.fernandocorreia.khepri.feature.workout.domain.session.OwedEnds
import com.fernandocorreia.khepri.feature.workout.domain.session.RestAlerts
import com.fernandocorreia.khepri.feature.workout.domain.session.SessionEnds
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPorts
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPresence
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutStore
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutTimer
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope

internal val offline = AppError.Network(interrupted = false)

/** Two sets of squats with 90 s rest, then one set of push-ups. */
internal val fullBody =
    WorkoutDay(
        "Monday",
        "Full body",
        listOf(
            WorkoutExercise("Goblet squat", 2, "8", 90, "Chest up, elbows inside the knees.", "goblet-squat", true),
            WorkoutExercise("Push-up", 1, "AMRAP", 60),
        ),
    )

/** The account's workout on the test's own clock, with everything outside it faked. */
internal class Gym(test: TestScope, dispatcher: TestDispatcher) {
    val days = FakeDays()
    val timer = FakeTimer()
    val lifts = FakeLifts()
    val store = MemoryStore()
    val account = MutableStateFlow<String?>("ana")
    val navigator = FakeNavigator()
    val presence = FakePresence()
    val clock: Clock = SchedulerClock { test.testScheduler.currentTime }
    private val ports =
        WorkoutPorts(
            timer,
            lifts,
            SessionEnds(timer, NothingOwed, FakeDataChangeBus(), clock),
            store,
            presence,
            Quiet,
            { _, _ -> },
            NoGrace,
            FakeDataChangeBus(),
        )
    val holder =
        WorkoutHolder(
            { days },
            { ports },
            { signedIn },
            clock,
            TestDispatcherProvider(dispatcher),
            test.backgroundScope,
        )
    val signedIn: SignedInState
        get() =
            object : SignedInState {
                override val account = this@Gym.account
            }
}

internal class FakeDays : WorkoutDays {
    val asked = mutableListOf<Triple<String, Int, String>>()
    var answer: Outcome<WorkoutDay> = Outcome.Ok(fullBody)

    override suspend fun day(planId: String, dayIndex: Int, weekday: String): Outcome<WorkoutDay> {
        asked += Triple(planId, dayIndex, weekday)
        return answer
    }
}

internal class FakeTimer : WorkoutTimer {
    var stop: Outcome<RecordedSession> = Outcome.Ok(session(Status.Completed))

    override suspend fun start(planWeekday: String): Outcome<RecordedSession> = Outcome.Ok(session(Status.Active))

    override suspend fun open(): Outcome<RecordedSession?> = Outcome.Ok(null)

    override suspend fun recent(): Outcome<List<RecordedSession>> = Outcome.Ok(emptyList())

    override suspend fun pause(id: String): Outcome<RecordedSession> = Outcome.Ok(session(Status.Paused))

    override suspend fun resume(id: String): Outcome<RecordedSession> = Outcome.Ok(session(Status.Active))

    override suspend fun stop(id: String) = stop

    override suspend fun cancel(id: String): Outcome<Unit> = Outcome.Ok(Unit)

    override suspend fun log(startedAt: Instant, moving: Duration) = stop

    private fun session(status: Status) = RecordedSession("s1", "Strength training (general)", status, 212.0)
}

internal class FakeLifts : LiftSets {
    var last = emptyMap<String, List<PastSet>>()
    var next = emptyMap<String, NextSet>()
    val sent = mutableListOf<LoggedSet>()

    override suspend fun last(keys: List<String>) = Outcome.Ok(last)

    override suspend fun next(keys: List<String>) = Outcome.Ok(next)

    override suspend fun log(set: LoggedSet, sessionId: String?): Outcome<String> {
        sent += set
        return Outcome.Ok("set-${sent.size}")
    }

    override suspend fun delete(id: String): Outcome<Unit> = Outcome.Ok(Unit)
}

internal class MemoryStore : WorkoutStore {
    var saved: Workout? = null

    override suspend fun load() = saved

    override suspend fun save(workout: Workout) {
        saved = workout
    }

    override suspend fun clear() {
        saved = null
    }
}

internal class FakeUnits(imperial: Boolean? = false) : AccountUnits {
    override val imperial = MutableStateFlow(imperial)

    override suspend fun refresh() = Unit
}

internal class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()
    val opened = mutableListOf<AppDestination>()

    override fun open(destination: AppDestination) {
        opened += destination
    }

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

internal class FakePresence : WorkoutPresence {
    /** What is in the shade; a killed app leaves it there. */
    var shown: Workout? = null

    override fun show(workout: Workout) {
        shown = workout
    }

    override fun end() {
        shown = null
    }
}

private object Quiet : RestAlerts {
    override fun schedule(rest: RestEnd, onOver: () -> Unit) = Unit

    override fun ring(rest: RestEnd) = Unit

    override fun cancel() = Unit
}

private object NothingOwed : OwedEnds {
    override suspend fun all() = emptyList<OwedEnd>()

    override suspend fun add(end: OwedEnd) = Unit

    override suspend fun remove(end: OwedEnd) = Unit
}

private object NoGrace : BackgroundGrace {
    override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

    override fun heldSince(since: Instant) = false
}

/** Time as the test's scheduler has it, so a wait and the clock agree. */
private class SchedulerClock(private val elapsed: () -> Long) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = Instant.ofEpochSecond(START).plusMillis(elapsed())

    private companion object {
        const val START = 1_800_000_000L
    }
}
