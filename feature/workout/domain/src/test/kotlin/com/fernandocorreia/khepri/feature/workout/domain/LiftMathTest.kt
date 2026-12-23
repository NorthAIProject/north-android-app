package com.fernandocorreia.khepri.feature.workout.domain

import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LiftMathTest {
    @Test
    fun `the estimate is the server's rule`() {
        assertEquals(100.0, estimate(100.0, 1))
        assertEquals(120.0, estimate(90.0, 10))
        assertEquals(estimate(100.0, 7), estimate(100.0, 5, rir = 2))
        assertEquals(estimate(100.0, 9), estimate(100.0, 5, rir = 9))
        assertEquals(estimate(100.0, 5), estimate(100.0, 5, rir = 0))
        assertEquals(LiftMath.oneRepMax(60.0, 16), estimate(60.0, 12, rir = 4))
        assertNotNull(estimate(60.0, 8, kind = SetKind.Drop))
    }

    @Test
    fun `a long set, a bodyweight set and a warm-up give no estimate`() {
        assertNull(estimate(60.0, 13))
        assertNull(estimate(0.0, 8))
        assertNull(estimate(60.0, 0))
        assertNull(estimate(60.0, 8, kind = SetKind.WarmUp))
    }

    @Test
    fun `a lift is named as the server names it, and reps are the first number`() {
        assertEquals("goblet-squat", LiftMath.key("goblet-squat", "Goblet squat"))
        assertEquals("supino reto", LiftMath.key("", " Supino Reto "))
        assertEquals(listOf(8, 10, null), listOf("8-12", "10 each side", "AMRAP").map(LiftMath::reps))
    }

    private fun estimate(kg: Double, reps: Int, rir: Int? = null, kind: SetKind = SetKind.Work) =
        LiftMath.estimatedMax(kg, reps, rir, kind)

    @Test
    fun `pounds are only for reading, and what is sent is kilograms to a tenth`() {
        assertEquals(44.0924, LiftMath.shown(20.0, imperial = true), 1e-4)
        assertEquals(20.0, LiftMath.shown(20.0, imperial = false))
        assertEquals(22.7, LiftMath.kilograms(50.0, imperial = true))
        assertEquals(62.5, LiftMath.kilograms(62.5, imperial = false))
        assertEquals(61.3, LiftMath.kilograms(61.26, imperial = false))
    }
}
