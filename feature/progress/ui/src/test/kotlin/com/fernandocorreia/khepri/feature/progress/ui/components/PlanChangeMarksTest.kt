package com.fernandocorreia.khepri.feature.progress.ui.components

import com.fernandocorreia.khepri.feature.progress.domain.model.PlanRevision
import com.fernandocorreia.khepri.feature.progress.domain.model.RevisionKind
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlanChangeMarksTest {
    private val monday = LocalDate.of(2026, 9, 28)

    @Test
    fun `a change of plan sits in the middle of its day, counted in weeks`() {
        val days = listOf(monday, monday.plusDays(3), monday.plusDays(6), monday.plusDays(7), monday.minusDays(7))
        val at = weekPositions(days.map { PlanRevision(it, RevisionKind.Edited, "") }, monday)
        assertEquals(0.5f / 7, at[0], 0.001f)
        assertEquals(0.5f, at[1], 0.001f)
        assertTrue(at[2] < 1f)
        assertTrue(at[3] > 1f)
        assertTrue(at[4] < 0f)
    }

    @Test
    fun `rules keep their words only when each has room`() {
        val last = monday.plusDays(28)
        fun fit(vararg days: Long) = ruleWordsFit(days.map(monday::plusDays), monday, last)
        assertTrue(fit())
        assertTrue(fit(5))
        assertTrue(fit(5, 20))
        assertFalse(fit(20, 5, 24))
        assertFalse(fit(16, 28))
        // One outside the days drawn has no word to crowd.
        assertTrue(fit(-3, 1))
    }
}
