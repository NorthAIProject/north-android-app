package com.fernandocorreia.khepri.feature.today.domain

import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekDay
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `FirstWeekTests`, the model's part. */
class FirstWeekTest {
    private fun week(day: Int, status: String = "active", done: Set<Int> = emptySet()) =
        FirstWeek(
            status = status,
            day = day,
            totalDays = 7,
            days = (1..7).map { FirstWeekDay(it, it in done) },
            doneToday = day in done,
            doneCount = done.size,
            action = "Log how you slept.",
            review = null,
        )

    @Test
    fun `only days one to seven of a running week show`() {
        assertFalse(week(0).showsCard)
        (1..7).forEach { assertTrue(week(it).isUnderWay, "day $it") }
        listOf("none", "finished", "skipped", "abandoned", "something_new").forEach {
            assertFalse(week(3, status = it).showsCard, it)
        }
    }

    @Test
    fun `the review is ready from day seven while the week runs`() {
        assertFalse(week(6).reviewReady)
        assertTrue(week(7).reviewReady)
        assertFalse(week(7).isOver)
        val over = week(9)
        assertTrue(over.reviewReady && over.isOver && over.showsCard)
        assertFalse(over.isUnderWay)
        assertFalse(week(7, status = "finished").reviewReady)
    }

    @Test
    fun `three for three only on day three with every day done`() {
        assertTrue(week(3, done = setOf(1, 2, 3)).threeForThree)
        assertFalse(week(3, done = setOf(1, 3)).threeForThree)
        assertFalse(week(4, done = setOf(1, 2, 3)).threeForThree)
        assertFalse(week(2, done = setOf(1, 2)).threeForThree)
        assertEquals(3, week(3, done = setOf(1, 2, 3)).doneCount)
    }
}
