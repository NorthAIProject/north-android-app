package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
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

    @Test
    fun `a late end is owed until the workout is recorded in its session's place`() = gym {
        timer.stop = Outcome.Err(offline)
        val session = begin()
        later(Duration.ofMinutes(40))
        session.does { finish() }
        later(Duration.ofHours(3))
        timer.log = Outcome.Err(offline)
        assertEquals(WorkoutNotice.NotStopped(offline), session.does { onForeground() }.notice)
        assertTrue(owed.kept.single().cancelled)
        timer.log = Outcome.Ok(recorded("late", RecordedSession.Status.Completed))
        assertEquals("late", session.does { onForeground() }.recorded?.id)
        assertEquals(listOf("start Monday", "stop s1", "cancel s1", "log 40", "log 40"), timer.calls)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `a workout is not recorded twice when the answer to the first time was lost`() = gym {
        timer.stop = Outcome.Err(offline)
        timer.log = Outcome.Err(offline)
        val session = begin()
        session.does { finish() }
        later(Duration.ofHours(3))
        session.does { onForeground() }
        val began = session.workout.value.startedAt
        timer.recent = Outcome.Ok(listOf(recorded("late", RecordedSession.Status.Completed, began)))
        assertEquals("late", session.does { onForeground() }.recorded?.id)
        assertEquals(1, timer.calls.count { it.startsWith("log") })
    }

    @Test
    fun `a stop that got through without its answer is a workout recorded`() = gym {
        timer.stop = Outcome.Err(offline)
        val session = begin()
        session.does { finish() }
        timer.stop = Outcome.Err(AppError.Conflict("session is already finished", null))
        timer.recent = Outcome.Ok(listOf(recorded("s1", RecordedSession.Status.Completed)))
        val back = session.does { onForeground() }
        assertEquals("s1", back.recorded?.id)
        assertNull(back.notice)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `coming back twice tells the end once`() = gym {
        timer.stop = Outcome.Err(offline)
        val session = begin()
        session.does { finish() }
        timer.stop = null
        session.does {
            onForeground()
            onForeground()
        }
        assertEquals(listOf("start Monday", "stop s1", "stop s1"), timer.calls)
    }

    @Test
    fun `a session the server opened without its answer arriving is ended too`() = gym {
        timer.start = Outcome.Err(offline)
        timer.open = Outcome.Err(offline)
        timer.recent = Outcome.Err(offline)
        val session = begin()
        val done = session.does { finish() }
        assertEquals(WorkoutNotice.NotStopped(offline), done.notice)
        assertNull(owed.kept.single().sessionId)
        val lost = recorded("lost", startedAt = done.startedAt.plusSeconds(1))
        timer.recent = Outcome.Ok(listOf(recorded("web", startedAt = done.startedAt.minusSeconds(3_600)), lost))
        assertEquals(RecordedSession.Status.Completed, session.does { onForeground() }.recorded?.status)
        assertEquals(listOf("start Monday", "stop lost"), timer.calls)
        assertTrue(owed.kept.isEmpty())
    }

    @Test
    fun `a workout with no connection at all is recorded once there is one`() = gym {
        timer.start = Outcome.Err(offline)
        timer.open = Outcome.Err(offline)
        timer.recent = Outcome.Err(offline)
        val session = begin()
        later(Duration.ofMinutes(30))
        session.does { finish() }
        timer.recent = Outcome.Ok(emptyList())
        val back = session.does { onForeground() }
        assertEquals("late", back.recorded?.id)
        assertNull(back.notice)
        assertEquals("log 30", timer.calls.last())
    }

    @Test
    fun `one the server refused is not recorded later either`() = gym {
        val refusal = AppError.FieldValidation("Add your weight.", emptyMap())
        timer.start = Outcome.Err(refusal)
        val done = begin().does { finish() }
        assertEquals(WorkoutNotice.NotRecorded(refusal), done.notice)
        assertTrue(owed.kept.isEmpty())
        assertEquals(listOf("start Monday"), timer.calls)
    }

    @Test
    fun `an end settled later shows wherever the training is shown`() = gym {
        timer.stop = Outcome.Err(offline)
        begin().does { finish() }
        timer.stop = null
        val before = bus.emitted.size
        ports.ends.settleAll()
        assertEquals(listOf(DataScope.Training), bus.emitted.drop(before))
    }
}
