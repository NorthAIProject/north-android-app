package com.fernandocorreia.khepri.feature.training.domain

import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MarkDoneTest {
    /** Tuesday 6 October 2026, 11:00 in Lisbon. */
    private val tuesday = at("2026-10-06T10:00:00Z")

    private fun at(instant: String) = Clock.fixed(Instant.parse(instant), ZoneId.of("Europe/Lisbon"))

    @Test
    fun `yesterday is logged on its own day, at its planned time or noon`() {
        val monday = session("2026-10-05", "Monday")
        assertTrue(monday.canMarkDone(tuesday))
        val noon = Instant.parse("2026-10-05T11:00:00Z")
        assertEquals(ActivityLog("strength_training", noon, 45), monday.asDone(45, tuesday))
        val timed = session("2026-10-05", "Monday", start = "18:30")
        assertEquals(Instant.parse("2026-10-05T17:30:00Z"), timed.asDone(45, tuesday)?.startedAt)
    }

    @Test
    fun `today has just ended and never begins yesterday`() {
        val today = session("2026-10-06", "Tuesday", start = "18:30")
        assertEquals(Instant.parse("2026-10-06T09:00:00Z"), today.asDone(60, tuesday)?.startedAt)
        assertEquals(60, today.asDone(60, tuesday)?.minutes)
        val justAfterMidnight = at("2026-10-05T23:20:00Z")
        val done = today.asDone(60, justAfterMidnight)
        assertEquals(Instant.parse("2026-10-05T23:00:00Z"), done?.startedAt)
        assertEquals(20, done?.minutes)
    }

    @Test
    fun `tomorrow and finished days cannot be marked`() {
        val tomorrow = session("2026-10-07", "Wednesday")
        assertFalse(tomorrow.canMarkDone(tuesday))
        assertNull(tomorrow.asDone(60, tuesday))
        assertFalse(session("2026-10-05", "Monday", completed = true).canMarkDone(tuesday))
    }
}
