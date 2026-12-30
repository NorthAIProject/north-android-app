package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutSessionTest {
    @Test
    fun `walks sets, then exercises, resting as prescribed`() = gym {
        val session = begin()
        assertEquals(WorkoutPhase.Working, session.workout.value.phase)
        assertEquals("Goblet squat", presence.shown?.current?.name)
        val first = session.does { completeSet() }
        assertEquals(2, first.setNumber)
        assertEquals(WorkoutPhase.Resting(now + seconds(90)), first.phase)
        assertEquals(first, presence.shown)
        session.does { endRest() }
        val second = session.does { completeSet() }
        assertEquals("Push-up", second.current?.name)
        assertEquals(1, second.setNumber)
        assertTrue(second.isLastSet)
        assertEquals(now + seconds(90), second.restEndsAt)
    }

    @Test
    fun `the end does not wait for the phone's health record, on the server or in the app`() = gym {
        onFinished = { awaitCancellation() }
        begin().does { finish() }
        assertEquals(1, finished.size)
        assertEquals(listOf("start Monday", "stop s1"), timer.calls)
        assertEquals(listOf(DataScope.Training), bus.emitted)
    }

    @Test
    fun `finishing the last set stops the server's session`() = gym {
        val session = begin()
        repeat(session.workout.value.totalSets) {
            later(seconds(10))
            session.does { endRest() }
            session.does { completeSet() }
        }
        val done = session.workout.value
        assertEquals(WorkoutPhase.Finished(now), done.phase)
        assertEquals(3, done.completedSets)
        assertEquals(listOf("start Monday", "stop s1"), timer.calls)
        assertEquals(RecordedSession.Status.Completed, done.recorded?.status)
        assertEquals(listOf(done.startedAt to now), finished)
        assertEquals(listOf(DataScope.Training), bus.emitted)
        assertTrue(presence.ended)
        later(seconds(600))
        assertEquals(30, done.movingTime(now).seconds)
    }

    @Test
    fun `exercises with no rest follow each other at once`() = gym {
        val day =
            WorkoutDay(
                "Monday",
                "Push",
                listOf("Supino", "Prancha").map { WorkoutExercise(it, 1, "", restSeconds = 0) },
            )
        val session = begin(day)
        assertEquals("Prancha", session.does { completeSet() }.current?.name)
        assertTrue(session.does { completeSet() }.isOver)
        assertEquals(listOf("start Monday", "stop s1"), timer.calls)
    }

    @Test
    fun `a day with nothing to do starts nothing`() = gym {
        assertNull(beginOrNull(fullBody.copy(exercises = emptyList())))
        assertTrue(timer.calls.isEmpty())
    }

    @Test
    fun `a refusal keeps the workout going and says why`() = gym {
        val refusal = AppError.FieldValidation("Add your weight in Settings.", mapOf("weight" to "required"))
        timer.start = Outcome.Err(refusal)
        val session = begin()
        assertEquals(2, session.does { completeSet() }.setNumber)
        val done = session.does { finish() }
        assertNull(done.recorded)
        assertEquals(WorkoutNotice.NotRecorded(refusal), done.notice)
        assertEquals(listOf("start Monday"), timer.calls)
    }

    @Test
    fun `joins a session already open on the account`() = gym {
        timer.start = Outcome.Err(AppError.Server(409, "A session is already running.", null))
        timer.open = Outcome.Ok(recorded("web"))
        val done = begin().does { finish() }
        assertEquals("stop web", timer.calls.last())
        assertEquals(WorkoutNotice.Continuing("Strength training (general)"), done.notice)
    }

    @Test
    fun `nothing waits for a server that has not answered`() = gym {
        timer.gate = CompletableDeferred()
        val session = begin()
        assertEquals(2, session.does { completeSet(set(20.0, 8)) }.setNumber)
        assertTrue(session.does { finish() }.isOver)
        assertTrue(lifts.sent.isEmpty())
        timer.gate?.complete(Unit)
        later(Duration.ZERO)
        assertEquals(listOf<String?>("s1"), lifts.sessions)
        assertEquals("stop s1", timer.calls.last())
    }

    @Test
    fun `an end the server did not record is said`() = gym {
        timer.stop = Outcome.Err(offline)
        val done = begin().does { finish() }
        assertNull(done.recorded)
        assertEquals(WorkoutNotice.NotStopped(offline), done.notice)
    }

    @Test
    fun `pausing in the middle of a rest keeps the rest left`() = gym {
        val session = begin()
        session.does { completeSet() }
        later(seconds(30))
        session.does { pause() }
        later(seconds(600))
        assertEquals(1, session.does { completeSet() }.completedSets)
        val again = session.does { unpause() }
        assertEquals(now + seconds(60), again.restEndsAt)
        assertEquals(30, again.movingTime(now).seconds)
        assertEquals(listOf("start Monday", "pause s1", "resume s1"), timer.calls)
    }

    @Test
    fun `a rest is over when its time is, and can be made longer`() = gym {
        val session = begin()
        session.does { completeSet() }
        session.does { extendRest(seconds(15)) }
        later(seconds(104))
        assertTrue(session.workout.value.phase is WorkoutPhase.Resting)
        later(seconds(1))
        assertEquals(WorkoutPhase.Working, session.workout.value.phase)
    }

    @Test
    fun `the alert follows the rest`() = gym {
        val session = begin()
        assertNull(alerts.waiting)
        session.does { completeSet() }
        val end = now + seconds(90)
        assertEquals(RestEnd(end, "Goblet squat", 2, 2), alerts.waiting)
        session.does { extendRest(seconds(15)) }
        assertEquals(end + seconds(15), alerts.waiting?.endsAt)
        later(seconds(30))
        session.does { pause() }
        assertNull(alerts.waiting)
        later(seconds(300))
        session.does { unpause() }
        assertEquals(now + seconds(75), alerts.waiting?.endsAt)
        session.does { endRest() }
        assertNull(alerts.waiting)
    }

    @Test
    fun `a rest that ran out leaves its alert up until the person is back`() = gym {
        val session = begin()
        session.does { completeSet() }
        later(seconds(90))
        assertEquals(WorkoutPhase.Working, session.workout.value.phase)
        assertTrue(alerts.waiting != null)
        session.does { onForeground() }
        assertNull(alerts.waiting)
    }

    @Test
    fun `the alarm ends the rest of a phone that slept, once`() = gym {
        val session = begin()
        session.does { completeSet() }
        later(seconds(10))
        asleep(seconds(80))
        assertEquals(WorkoutPhase.Working, session.does { alerts.goOff() }.phase)
        assertTrue(alerts.waiting != null)
        session.does { completeSet() }
        val late = alerts.waiting
        session.does { onForeground() }
        assertEquals(late, alerts.waiting, "the next rest keeps its own")
        // The first rest's delay stood still while the phone slept, and is due now.
        later(seconds(85))
        assertEquals(1, alerts.rung.size)
        assertTrue(session.workout.value.restEnd != null, "the next rest runs its own time")
    }

    @Test
    fun `finishing or discarding takes the alert back`() = gym {
        listOf(begin(), begin()).forEachIndexed { index, session ->
            session.does { completeSet() }
            assertTrue(alerts.waiting != null)
            session.does { if (index == 0) finish() else discard() }
            assertNull(alerts.waiting)
        }
    }

    @Test
    fun `each set starts from last time, then from the set before`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 20.0, 8), PastSet(2, 22.5, 8))))
        val session = begin()
        assertEquals(20.0, session.workout.value.suggestedWeightKg)
        assertEquals(8, session.workout.value.suggestedReps)
        assertEquals(24.0, session.does { completeSet(set(24.0, 8)) }.suggestedWeightKg)
        session.does { endRest() }
        val pushUp = session.does { completeSet(set(24.0, 6)) }
        assertNull(pushUp.suggestedWeightKg)
        assertEquals(10, pushUp.suggestedReps)
        val done = session.does { finish() }
        assertEquals(24.0 * 14, done.volumeKg)
        assertEquals(listOf(8), done.improvements.map { it.reps })
        assertEquals(listOf(1, 2), lifts.sent.map { it.setNumber })
        assertEquals(listOf<String?>("s1", "s1"), lifts.sessions)
    }

    @Test
    fun `the first set starts from the suggested one, and only the first`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 20.0, 8))))
        val suggestion = NextSet(22.5, 6, "More weight, fewer reps")
        lifts.next = Outcome.Ok(mapOf(SQUAT to suggestion))
        val session = begin()
        val first = session.workout.value
        assertEquals(suggestion, first.nextSetForCurrent)
        assertEquals(22.5 to 6, first.suggestedWeightKg to first.suggestedReps)
        val second = session.does { completeSet(set(20.0, 8)) }
        assertNull(second.nextSetForCurrent)
        assertEquals(20.0 to 8, second.suggestedWeightKg to second.suggestedReps)
    }

    @Test
    fun `without a suggestion the first set is last time's work set`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 10.0, 12, SetKind.WarmUp), PastSet(1, 20.0, 8))))
        lifts.next = Outcome.Err(offline)
        val first = begin().workout.value
        assertEquals(20.0 to 8, first.suggestedWeightKg to first.suggestedReps)
        assertNull(first.nextSetForCurrent)
    }

    @Test
    fun `a warm-up is logged and leaves the plan where it is`() = gym {
        val after = begin().does { completeSet(set(10.0, 12, SetKind.WarmUp)) }
        assertEquals(1 to 0, after.setNumber to after.completedSets)
        assertEquals(WorkoutPhase.Working, after.phase)
        assertEquals(SetKind.WarmUp, after.suggestedKind)
        assertEquals(0.0, after.volumeKg)
        assertEquals(1, lifts.sent.size)
    }

    @Test
    fun `a set done without a weight is not logged`() = gym {
        val session = begin()
        session.does { completeSet() }
        assertTrue(session.does { finish() }.logged.isEmpty())
        assertTrue(lifts.sent.isEmpty())
    }

    @Test
    fun `a second tap does nothing`() = gym {
        val session = begin()
        session.does { repeat(2) { completeSet(set(20.0, 8)) } }
        assertEquals(1, lifts.sent.size)
        session.does {
            finish()
            finish()
            discard()
            completeSet(set(20.0, 8))
        }
        assertEquals(listOf("start Monday", "stop s1"), timer.calls)
        assertTrue(session.workout.value.phase is WorkoutPhase.Finished)
        assertEquals(1, lifts.sent.size)
    }

    @Test
    fun `discarding takes the sets back and cancels on the server`() = gym {
        val session = begin()
        session.does { completeSet(set(20.0, 8)) }
        val gone = session.does { discard() }
        assertEquals(WorkoutPhase.Discarded, gone.phase)
        assertEquals(listOf("set-1"), lifts.deleted)
        assertEquals("cancel s1", timer.calls.last())
        assertTrue(presence.ended)
        assertTrue(finished.isEmpty())
    }

    @Test
    fun `a whole workout with no connection ends, and counts what was not saved`() = gym {
        timer.start = Outcome.Err(offline)
        timer.open = Outcome.Err(offline)
        timer.recent = Outcome.Err(offline)
        lifts.last = Outcome.Err(offline)
        lifts.next = Outcome.Err(offline)
        repeat(50) { lifts.failures += offline }
        val session = begin()
        repeat(3) {
            session.does { endRest() }
            session.does { completeSet(set(20.0, 8)) }
        }
        val done = session.workout.value
        assertTrue(done.isOver)
        assertEquals(3, done.unsavedSets)
        assertEquals(WorkoutNotice.NotStopped(offline), done.notice)
        val tries = lifts.sent.size
        later(seconds(3600))
        assertEquals(tries, lifts.sent.size)
        assertFalse(done.improvements.isNotEmpty())
    }

    @Test
    fun `last time is read by the same rule as today`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 20.0, 8, rir = 3))))
        val session = begin()
        assertTrue(session.does { completeSet(set(20.0, 8, rir = 3)) }.improvements.isEmpty())
        session.does { endRest() }
        val better = session.does { completeSet(set(22.0, 8, rir = 3)) }.improvements
        assertEquals(listOf(22.0), better.map { it.weightKg })
    }

    @Test
    fun `a long set neither beats nor is beaten`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 20.0, 20))))
        assertTrue(begin().does { completeSet(set(20.0, 8)) }.improvements.isEmpty())
    }
}

internal fun seconds(count: Long): Duration = Duration.ofSeconds(count)

internal fun gym(test: suspend Gym.() -> Unit) = runTest { Gym(this).test() }
