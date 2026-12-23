package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.feature.workout.domain.model.BestSet
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.recap
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutRecapTest {
    @Test
    fun `each exercise is set against last time, warm-ups left out`() {
        val last = listOf(PastSet(1, 10.0, 12, SetKind.WarmUp), PastSet(1, 20.0, 8), PastSet(2, 20.0, 7))
        val recap = workout(last, squat(12.0, 10, SetKind.WarmUp), squat(20.0, 8), squat(24.0, 8)).recap()
        val exercise = recap.exercises.single()
        assertEquals(2 to 44.0 * 8, exercise.sets to exercise.volumeKg)
        assertEquals(BestSet(24.0, 8), exercise.best)
        assertEquals(4.0 * (1 + 8 / 30.0), requireNotNull(exercise.changeKg), 0.001)
        assertEquals(300.0, exercise.previousVolumeKg)
        assertTrue(recap.hasComparison && recap.hasVolume)
    }

    @Test
    fun `the same reserve is no change`() {
        val recap = workout(listOf(PastSet(1, 20.0, 8, rir = 3)), squat(20.0, 8, rir = 3)).recap()
        assertEquals(0.0, recap.exercises.single().changeKg)
    }

    @Test
    fun `long sets still name a best, with no estimate to compare`() {
        val exercise =
            workout(listOf(PastSet(1, 20.0, 20)), squat(20.0, 15), squat(24.0, 15)).recap().exercises.single()
        assertEquals(BestSet(24.0, 15), exercise.best)
        assertNull(exercise.estimatedMaxKg)
        assertNull(exercise.changeKg)
        assertEquals(400.0, exercise.previousVolumeKg)
    }

    @Test
    fun `a first workout with no weight has nothing to compare or draw`() {
        val recap = workout(emptyList(), squat(0.0, 12)).recap()
        assertNull(recap.exercises.single().best)
        assertFalse(recap.hasComparison)
        assertFalse(recap.hasVolume)
    }

    private fun workout(last: List<PastSet>, vararg sets: LoggedSet) =
        Workout(fullBody, Instant.EPOCH, logged = sets.toList(), lastTime = mapOf(SQUAT to last))

    private fun squat(kg: Double, reps: Int, kind: SetKind = SetKind.Work, rir: Int? = null) =
        LoggedSet("$kg-$reps", SQUAT, "Goblet squat", null, 1, kg, reps, kind, rir, Instant.EPOCH)
}
