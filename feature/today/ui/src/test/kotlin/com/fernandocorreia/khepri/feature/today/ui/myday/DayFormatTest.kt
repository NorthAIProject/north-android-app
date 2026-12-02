package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Activity
import com.fernandocorreia.khepri.feature.today.domain.model.Caffeine
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase
import com.fernandocorreia.khepri.feature.today.domain.model.Food
import com.fernandocorreia.khepri.feature.today.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.today.domain.model.Ring
import com.fernandocorreia.khepri.feature.today.domain.model.Vitals
import com.fernandocorreia.khepri.feature.today.ui.TODAY
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `DayMathTests` values where they exist (`K/khepriTests/DayTests.swift`). */
class DayFormatTest {
    @Test
    fun `rings cap at full and read empty without a goal`() {
        val activity = Activity(Ring(250.0, 500.0, 50), Ring(62.0, 30.0, 207), Ring(0.0, 12.0, 0))
        assertEquals(listOf(0.5, 1.0, 0.0), activityRings(activity))
        assertEquals(0.0, fraction(10.0, 0.0))
        assertEquals(0.0, fraction(-5.0, 10.0))
    }

    @Test
    fun `macro rings read the food against the plan, and empty without one`() {
        val food = Food(1_750.0, 80.0, 110.0, 90.0, MacroGoal(2_200.0, 160.0, 220.0, 60.0))
        assertEquals(listOf(0.5, 0.5, 1.0), macroRings(food))
        assertEquals(listOf(0.0, 0.0, 0.0), macroRings(food.copy(goal = null)))
    }

    @Test
    fun `durations read like the web`() {
        assertEquals(DurationText.HoursMinutes(7, 13), duration(433))
        assertEquals(DurationText.Minutes(45), duration(45))
        assertEquals(DurationText.HoursMinutes(2, 0), duration(120))
    }

    @Test
    fun `a running fast reads as a clock`() {
        assertEquals("12:46", clock(766))
        assertEquals("0:05", clock(5))
        assertEquals("13:05", clock(785))
    }

    @Test
    fun `caffeine reads the day's total against the limit`() {
        assertEquals(0.25, caffeineFraction(Caffeine(totalMg = 100, activeMg = 72, limitMg = 400, afterCutoff = false)))
        assertEquals(1.0, caffeineFraction(Caffeine(totalMg = 600, activeMg = 300, limitMg = 400, afterCutoff = true)))
        assertEquals(0.0, caffeineFraction(Caffeine(totalMg = 100, activeMg = 72, limitMg = 0, afterCutoff = false)))
    }

    @Test
    fun `vitals gauge energy of 100, daylight of an hour and screen time of four, and hide when none came`() {
        val gauges = vitalGauges(Vitals(energyPercent = 32, daylightMinutes = 84, screenMinutes = 120))
        assertEquals(VitalGauges(energy = 0.32, daylight = 1.0, screen = 0.5), gauges)
        assertFalse(Vitals(null, null, null).hasAny())
        assertTrue(Vitals(null, null, 5).hasAny())
    }

    @Test
    fun `the fast sheet ends a running fast, starts one otherwise, and offers nothing on a past day`() {
        assertEquals(FastControls.End, fastControls(fullDay()))
        assertEquals(FastControls.Start, fastControls(day()))
        val ended = fullDay().let { it.copy(fast = it.fast?.copy(endedAt = it.now)) }
        assertEquals(FastControls.Start, fastControls(ended))
        assertEquals(FastControls.None, fastControls(fullDay(TODAY.minusDays(1))))
        assertEquals(FastControls.None, fastControls(day(TODAY.minusDays(1))))
        assertEquals(listOf(12, 16, 18, 24), FAST_PRESETS)
    }

    @Test
    fun `names come from the catalog, and unknown values show nothing or the server's key`() {
        assertEquals(R.string.fat_burning, phaseName(FastPhase.FatBurning))
        assertNull(phaseName(FastPhase.Unknown))
        assertEquals(R.string.omega_3, nutrientName("omega3"))
        assertEquals(R.string.fibre, nutrientName("fiber"))
        assertNull(nutrientName("selenium"))
    }
}
