package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The workout written down after every change, and a killed one picked up from there. */
class WorkoutResumeTest {
    @Test
    fun `every change is written down, and the end clears it`() = gym {
        val session = begin()
        assertEquals(session.workout.value, store.saved)
        session.does { completeSet(set(20.0, 8, rir = 2)) }
        assertEquals(session.workout.value, store.saved)
        assertEquals(listOf<Int?>(2), store.saved?.logged?.map { it.rir })
        session.does { pause() }
        assertEquals(seconds(90), store.saved?.pause?.restLeft)
        assertEquals("s1", store.saved?.recorded?.id)
        session.does { finish() }
        assertNull(store.saved)
    }

    @Test
    fun `a set is written down before it is sent`() = gym {
        begin().does { completeSet(set(20.0, 8)) }
        assertTrue(store.order.contains(0 to 1))
    }

    @Test
    fun `discarding clears it`() = gym {
        begin().does { discard() }
        assertNull(store.saved)
    }

    @Test
    fun `last time stays as it was, and suggestions are asked for again`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 20.0, 8))))
        begin()
        val saved = requireNotNull(store.saved)
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 30.0, 8))))
        lifts.next = Outcome.Ok(mapOf(SQUAT to NextSet(22.5, 8, "More weight")))
        val resumed = resume(saved).workout.value
        assertEquals(listOf(20.0), resumed.lastTime[SQUAT]?.map { it.weightKg })
        assertEquals(22.5, resumed.suggestedWeightKg)
    }

    @Test
    fun `once a set is done, last time is not asked for again`() = gym {
        lifts.last = Outcome.Ok(mapOf(SQUAT to listOf(PastSet(1, 30.0, 8))))
        val left = halfway().copy(logged = listOf(loggedSquat("a", 1, SetUpload.Saved("kept"))))
        assertTrue(resume(left).workout.value.lastTime.isEmpty(), "today's sets would be last time's")
    }

    @Test
    fun `a rest that ran out with the phone asleep is over when the app is back`() = gym {
        val session = begin()
        session.does { completeSet() }
        asleep(seconds(91))
        assertTrue(session.workout.value.phase is WorkoutPhase.Resting)
        assertEquals(WorkoutPhase.Working, session.does { onForeground() }.phase)
    }

    @Test
    fun `a rest that ran out while the app was gone is over`() = gym {
        val left = halfway(WorkoutPhase.Resting(now + seconds(60)))
        later(seconds(600))
        val resumed = resume(left).workout.value
        assertEquals(WorkoutPhase.Working, resumed.phase)
        assertEquals(2 to 1, resumed.setNumber to resumed.completedSets)
        assertNull(alerts.waiting)
        assertEquals(WorkoutPhase.Working, presence.shown?.phase)
        assertTrue(timer.calls.isEmpty())
    }

    @Test
    fun `a rest still running carries on from the clock`() = gym {
        val left = halfway(WorkoutPhase.Resting(now + seconds(90)))
        later(seconds(30))
        val session = resume(left)
        assertEquals(left.phase, session.workout.value.phase)
        assertEquals(RestEnd(now + seconds(60), "Goblet squat", 2, 2), alerts.waiting)
        assertEquals(seconds(60), session.workout.value.movingTime(now))
        later(seconds(60))
        assertEquals(WorkoutPhase.Working, session.workout.value.phase)
    }

    @Test
    fun `a paused workout comes back paused, with the rest it had`() = gym {
        val left = halfway(WorkoutPhase.Resting(now + seconds(10))).copy(pause = Pause(now, seconds(40)))
        later(seconds(120))
        val session = resume(left)
        assertTrue(session.workout.value.isPaused)
        assertEquals(seconds(30), session.workout.value.movingTime(now))
        assertTrue(session.workout.value.phase is WorkoutPhase.Resting)
        assertNull(alerts.waiting)
        assertEquals(now + seconds(40), session.does { unpause() }.restEndsAt)
        assertEquals(listOf("resume s1"), timer.calls)
    }

    @Test
    fun `sets the server never answered for are sent again`() = gym {
        val sets =
            listOf(
                loggedSquat("a", 1, SetUpload.Saved("kept")),
                loggedSquat("b", 2, SetUpload.Pending, SetKind.Drop, rir = 0),
                loggedSquat("c", 2, SetUpload.Failed),
            )
        val session = resume(halfway().copy(logged = sets))
        assertEquals(listOf("b", "c"), lifts.sent.map { it.id })
        assertEquals(sets[1], lifts.sent.first())
        assertEquals(listOf<String?>("s1", "s1"), lifts.sessions)
        assertEquals(session.workout.value, store.saved)
        session.does { discard() }
        assertEquals(listOf("kept", "set-1", "set-2"), lifts.deleted)
    }

    @Test
    fun `a server session that never answered is joined, not started again`() = gym {
        timer.open = Outcome.Ok(recorded("web"))
        resume(halfway().copy(recorded = null)).does { finish() }
        assertEquals(listOf("stop web"), timer.calls)
    }

    @Test
    fun `with no session to join the workout goes on untimed, and is recorded when it is over`() = gym {
        val session = resume(halfway().copy(recorded = null))
        assertEquals(WorkoutNotice.NotRecorded(offline), session.workout.value.notice)
        assertTrue(timer.calls.isEmpty())
        val done = session.does { finish() }
        assertEquals("late", done.recorded?.id)
        assertNull(done.notice)
    }

    /** One set of squats done, thirty seconds in. */
    private fun Gym.halfway(phase: WorkoutPhase = WorkoutPhase.Working) =
        Workout(
            fullBody,
            startedAt = now - seconds(30),
            phase = phase,
            setNumber = 2,
            completedSets = 1,
            recorded = recorded("s1"),
        )
}
