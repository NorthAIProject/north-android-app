package com.fernandocorreia.khepri.feature.training.domain

import com.fernandocorreia.khepri.feature.training.domain.model.DayStatus
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.newest
import com.fernandocorreia.khepri.feature.training.domain.model.replacing
import java.time.LocalTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PlanTest {
    @Test
    fun `a finished day reads completed and next moves on`() {
        val plan =
            plan(
                "Monday" to null,
                "Wednesday" to null,
                "Friday" to null,
                completed = setOf("Monday", "Wednesday"),
                next = "Friday",
            )
        assertEquals(listOf(DayStatus.Completed, DayStatus.Completed, DayStatus.Next), plan.days.map { it.status })
        assertEquals(2, plan.nextDayIndex)
    }

    @Test
    fun `a day still open carries no mark`() {
        val plan = plan("Monday" to null, "Friday" to null, next = "Monday")
        assertEquals(listOf(DayStatus.Next, null), plan.days.map { it.status })
    }

    @Test
    fun `no next day means nothing to open`() {
        assertNull(plan("Monday" to null).nextDayIndex)
    }

    @Test
    fun `a new start time begins at the one the other days use most, else at seven`() {
        val plan = plan("Monday" to "18:30", "Tuesday" to "06:00", "Friday" to "18:30", "Sunday" to null)
        assertEquals(LocalTime.of(18, 30), plan.usualStart)
        assertEquals(LocalTime.of(7, 0), plan("Monday" to null).usualStart)
    }

    @Test
    fun `versions are followed to the last, and going back to an old one ends there`() {
        val edited = emptyMap<String, String>().replacing("v1", "v2").replacing("v2", "v3")
        assertEquals("v3", edited.newest("v1"))
        assertEquals(edited, edited.replacing("v3", "v3"))
        val back = edited.replacing("v3", "v1")
        assertEquals("v1", back.newest("v2"))
        assertEquals("v1", back.newest("v1"))
    }

    @Test
    fun `the week's session is the one on the weekday, else the day's first`() {
        val tuesday = session("2026-10-06", "Tuesday", plan = "v1")
        val friday = session("2026-10-09", "Friday", plan = "v1")
        val training =
            Training(
                plan("Monday" to null, "Tuesday" to null, id = "v2"),
                Week(custom = true, listOf(tuesday, friday)),
                replacedBy = mapOf("v1" to "v2"),
            )
        assertEquals(friday, training.scheduled("v2", 1, "Friday"))
        assertEquals(tuesday, training.scheduled("v2", 1, "Monday"))
        assertNull(training.scheduled("v2", 0, "Tuesday"))
        assertNull(training.scheduled("other", 1, "Tuesday"))
    }

    @Test
    fun `a week asks for a count, or for its days in week order with their pins`() {
        assertEquals(WeekRequest("p", emptyList(), days = 4), WeekRequest.forCount("p", 4))
        val pin = SessionChoice("other", 2)
        assertEquals(
            WeekRequest("p", listOf("Tuesday", "Sunday"), pinned = mapOf("Sunday" to pin)),
            WeekRequest.forWeekdays("p", setOf("Sunday", "Tuesday"), mapOf("Sunday" to pin, "Monday" to pin)),
        )
    }
}
