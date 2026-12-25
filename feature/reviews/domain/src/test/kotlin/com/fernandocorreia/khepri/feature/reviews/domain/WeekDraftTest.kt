package com.fernandocorreia.khepri.feature.reviews.domain

import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekFocus
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `WeeklyTests`. */
class WeekDraftTest {
    private val goals = listOf(RankedGoal("a", "Run a half marathon"), RankedGoal("b", "Ship the deck"))
    private val review =
        WeeklyReview(
            LocalDate.of(2026, 10, 5),
            null,
            last = null,
            current = null,
            goals = goals,
            lighterWeekReason = null,
        )

    @Test
    fun `a fresh review starts from the goals in their order`() {
        val draft = WeekDraft.of(review)
        assertEquals(listOf("a", "b"), draft.goalOrder)
        assertEquals(WeekVolume.Hold, draft.volume)
        assertEquals(listOf("", "", ""), draft.priorities)
        assertTrue(draft.submitted.isEmpty())
    }

    @Test
    fun `doing it again starts from the last answer`() {
        val draft = WeekDraft.of(review.copy(current = WeekFocus(listOf("Three runs"), WeekVolume.Deload)))
        assertEquals(listOf("Three runs", "", ""), draft.priorities)
        assertEquals(WeekVolume.Deload, draft.volume)
    }

    @Test
    fun `a suggested lighter week is shown, not chosen`() {
        assertEquals(WeekVolume.Hold, WeekDraft.of(review.copy(lighterWeekReason = "Two lifts have stalled.")).volume)
    }

    @Test
    fun `blank priorities drop out`() {
        val draft = WeekDraft.of(review).copy(priorities = listOf("  Sleep by 23:00 ", "", "Finish the deck"))
        assertEquals(listOf("Sleep by 23:00", "Finish the deck"), draft.submitted)
    }

    @Test
    fun `an order brought back keeps the goals still active, with new ones last`() {
        val draft = WeekDraft.of(review).copy(goalOrder = listOf("b", "gone", "a"))
        assertEquals(listOf("b", "a", "c"), draft.over(goals + RankedGoal("c", "Read more")).goalOrder)
    }
}
