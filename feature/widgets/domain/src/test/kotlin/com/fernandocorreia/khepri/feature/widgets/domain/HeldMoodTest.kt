package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `QuickCheckInStepTests`, in the account's zone. */
class HeldMoodTest {
    private val utc = ZoneId.of("UTC")
    private val picked = Instant.parse("2026-10-26T09:33:20Z")
    private val mood = HeldMood(4, picked)

    @Test
    fun `a pick lapses after ten minutes`() {
        assertTrue(mood.isHeld(picked, utc))
        assertTrue(mood.isHeld(picked + Duration.ofMinutes(9), utc))
        assertFalse(mood.isHeld(picked + Duration.ofMinutes(10), utc))
        assertEquals(picked + Duration.ofMinutes(10), mood.lapses(utc))
    }

    @Test
    fun `a pick lapses at the account's midnight, wherever the phone is`() {
        val late = HeldMood(3, Instant.parse("2026-10-26T14:58:00Z"))
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(Instant.parse("2026-10-26T15:00:00Z"), late.lapses(tokyo))
        assertFalse(late.isHeld(Instant.parse("2026-10-26T15:02:00Z"), tokyo))
        assertTrue(late.isHeld(Instant.parse("2026-10-26T15:02:00Z"), utc))
    }

    @Test
    fun `a pick from a clock that was ahead is not held`() {
        assertFalse(mood.isHeld(picked - Duration.ofMinutes(1), utc))
    }
}
