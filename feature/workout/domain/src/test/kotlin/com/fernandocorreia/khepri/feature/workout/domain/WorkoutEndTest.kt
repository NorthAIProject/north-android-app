package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The end of a workout reaches the server, or is owed to it: a session left open would swallow the next one. */
class WorkoutEndTest {
    private val taken = AppError.Server(409, "A session is already open.", null)

    @Test
    fun `an end lost to the connection goes again when the app is back`() = gym {
        timer.stop = Outcome.Err(offline)
        lifts.failures += listOf(offline, offline)
        val session = begin()
        session.does { completeSet(set(20.0, 8)) }
        val done = session.does { finish() }
        assertEquals(WorkoutNotice.NotStopped(offline), done.notice)
        assertEquals(1, done.unsavedSets)
        assertEquals(listOf("s1"), owed.kept.map { it.sessionId })
        timer.stop = null
        val back = session.does { onForeground() }
        assertEquals(RecordedSession.Status.Completed, back.recorded?.status)
        assertNull(back.notice)
        assertEquals(0, back.unsavedSets)
        assertEquals(listOf<String?>("s1", "s1", "s1"), lifts.sessions, "the late set is part of the session too")
        assertTrue(owed.kept.isEmpty())
        session.does { onForeground() }
        assertEquals(listOf("start Monday", "stop s1", "stop s1"), timer.calls)
    }

    @Test
    fun `an end told late does not count the wait as training`() = gym {
        timer.stop = Outcome.Err(offline)
        val session = begin()
        later(Duration.ofMinutes(40))
        session.does { finish() }
        later(Duration.ofHours(3))
        val back = session.does { onForeground() }
        assertEquals(listOf("start Monday", "stop s1", "cancel s1", "log 40"), timer.calls)
        assertEquals("late", back.recorded?.id)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `the server's no is an answer, and nothing is owed`() = gym {
        timer.stop = Outcome.Err(taken)
        val done = begin().does { finish() }
        assertEquals(WorkoutNotice.NotStopped(taken), done.notice)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `the end is written down before the workout is forgotten`() = gym {
        val gate = CompletableDeferred<Unit>()
        val session = begin()
        lifts.gate = gate
        session.does { completeSet(set(20.0, 8)) }
        session.does { finish() }
        assertNull(store.saved)
        assertEquals(listOf("s1"), owed.kept.map { it.sessionId })
        gate.complete(Unit)
        later(Duration.ZERO)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `the next workout waits for the one before, and keeps its place`() = gym {
        timer.gate = CompletableDeferred()
        val wrong = begin()
        wrong.does { discard() }
        val right = requireNotNull(beginOrNull(fullBody.copy(weekday = "Friday"), previous = wrong))
        later(Duration.ZERO)
        assertEquals(listOf("start Monday"), timer.calls)
        assertEquals("Friday", store.saved?.day?.weekday)
        timer.gate?.complete(Unit)
        later(Duration.ZERO)
        assertEquals(listOf("start Monday", "cancel s1", "start Friday"), timer.calls)
        assertEquals("s1", right.workout.value.recorded?.id)
        assertEquals("Friday", store.saved?.day?.weekday)
    }

    @Test
    fun `a session that should be over is never joined`() = gym {
        timer.stop = Outcome.Err(offline)
        val first = begin()
        first.does { finish() }
        timer.start = Outcome.Err(taken)
        timer.open = Outcome.Ok(recorded("s1"))
        val next = requireNotNull(beginOrNull(fullBody, previous = first))
        later(Duration.ZERO)
        assertNull(next.workout.value.recorded)
        assertEquals(WorkoutNotice.NotRecorded(taken), next.workout.value.notice)
    }

    @Test
    fun `discarding takes back a set whose answer was lost, and one waiting to go again`() = gym {
        lifts.failures += listOf(offline, AppError.FieldValidation("No.", emptyMap()))
        val session = begin()
        session.does { completeSet(set(20.0, 8)) }
        session.does { endRest() }
        session.does { completeSet(set(21.0, 8)) }
        val gone = session.does { discard() }
        assertEquals(listOf(20.0, 21.0, 20.0), lifts.sent.map { it.weightKg })
        assertEquals(listOf("set-3"), lifts.deleted)
        assertEquals(SetUpload.Failed, gone.logged.last().upload)
        later(Duration.ofMinutes(5))
        assertEquals(3, lifts.sent.size)
    }
}
