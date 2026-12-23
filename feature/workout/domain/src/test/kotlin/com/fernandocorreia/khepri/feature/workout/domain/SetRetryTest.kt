package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.session.isWorthRetrying
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A set the server did not take goes again with the same id, so a lost answer never logs it twice. */
class SetRetryTest {
    private val legs = WorkoutDay("Monday", "Legs", listOf(WorkoutExercise("Goblet squat", 3, "8", restSeconds = 0)))
    private val refusal = AppError.FieldValidation("Reps must be positive.", emptyMap())

    @Test
    fun `a set lost to the connection is sent again with the same id`() = gym {
        lifts.failures += AppError.Network(interrupted = true)
        val session = begin(legs)
        assertEquals(1, session.does { completeSet(set(20.0, 8)) }.unsavedSets)
        later(seconds(2))
        assertEquals(2, lifts.sent.size)
        assertEquals(1, lifts.sent.map { it.id }.distinct().size)
        assertEquals(SetUpload.Saved("set-2"), session.workout.value.logged.single().upload)
        assertEquals(session.workout.value, store.saved)
    }

    @Test
    fun `tries wait longer each time, and stop after eight`() = gym {
        repeat(20) { lifts.failures += offline }
        val session = begin(legs)
        session.does { completeSet(set(20.0, 8)) }
        listOf(2L, 4L, 8L, 16L, 32L, 60L, 60L).forEachIndexed { index, wait ->
            later(seconds(wait - 1))
            assertEquals(index + 1, lifts.sent.size)
            later(seconds(1))
            assertEquals(index + 2, lifts.sent.size)
        }
        later(seconds(3600))
        assertEquals(8, lifts.sent.size)
        session.does { onForeground() }
        assertEquals(9, lifts.sent.size)
    }

    @Test
    fun `a set the server refused waits for the app to come back`() = gym {
        lifts.failures += refusal
        val session = begin(legs)
        session.does { completeSet(set(20.0, 8)) }
        later(seconds(600))
        assertEquals(1, lifts.sent.size)
        assertEquals(SetUpload.Failed, session.workout.value.logged.single().upload)
        assertEquals(SetUpload.Saved("set-2"), session.does { onForeground() }.logged.single().upload)
    }

    @Test
    fun `a refused set does not hold back one that was only lost`() = gym {
        lifts.failures += listOf(refusal, offline)
        val session = begin(legs)
        session.does { completeSet(set(20.0, 8)) }
        session.does { completeSet(set(22.0, 8)) }
        later(seconds(2))
        assertEquals(listOf(20.0, 22.0, 22.0), lifts.sent.map { it.weightKg })
        assertEquals(1, session.workout.value.unsavedSets)
    }

    @Test
    fun `finishing sends failed sets once more`() = gym {
        lifts.failures += AppError.Unauthorized(null)
        val session = begin(legs)
        session.does { completeSet(set(20.0, 8)) }
        val done = session.does { finish() }
        assertEquals(2, lifts.sent.size)
        assertEquals(0, done.unsavedSets)
    }

    @Test
    fun `only the connection and the server's own trouble are worth another try`() {
        val worth = listOf(offline, AppError.InvalidResponse) + listOf(408, 429, 500, 503).map(::status)
        val not = listOf(status(400), refusal, AppError.NotFound(null), AppError.Unauthorized(null), AppError.SignedOut)
        assertTrue(worth.all { it.isWorthRetrying() })
        assertFalse(not.any { it.isWorthRetrying() })
    }

    private fun status(code: Int) = AppError.Server(code, null, null)
}
