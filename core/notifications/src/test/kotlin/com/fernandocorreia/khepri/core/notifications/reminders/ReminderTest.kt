package com.fernandocorreia.khepri.core.notifications.reminders

import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.TimedSession
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `WorkoutReminderTests` and `WeekReminderTests`, and what Android has to work out by itself. */
class ReminderTest {
    private val lisbon = ZoneId.of("Europe/Lisbon")

    /** Wednesday 7 October 2026, 08:00 in Lisbon. */
    private val now = lisbon("2026-10-07T08:00")

    private fun lisbon(local: String): Instant = LocalDateTime.parse(local).atZone(lisbon).toInstant()

    private fun weekly(day: DayOfWeek, time: String, index: Int = 0) =
        TimedSession.Weekly("Full body", LocalTime.parse(time), day, "plan-1", index, "Goblet squat")

    private fun dated(date: String, time: String) =
        TimedSession.Dated("Lower A", LocalTime.parse(time), LocalDate.parse(date))

    private fun next(
        vararg sessions: TimedSession,
        lead: Long = 15,
        dealtWith: Instant = now,
        at: Instant = now,
        zone: ZoneId = lisbon,
    ) = ReminderSchedule(sessions.toList(), zone).next(dealtWith, at, Duration.ofMinutes(lead))

    /** Every moment from [now] on, each one dealt with as it comes. */
    private fun moments(count: Int, vararg sessions: TimedSession, lead: Long = 15): List<Instant> =
        generateSequence(next(*sessions, lead = lead).firstOrNull()) {
                next(*sessions, lead = lead, dealtWith = it.reminds, at = it.reminds).firstOrNull()
            }
            .map { it.reminds }
            .take(count)
            .toList()

    @Test
    fun `reminds the lead time before each timed day, every week`() {
        assertEquals(
            listOf("2026-10-09T17:45", "2026-10-12T07:15", "2026-10-16T17:45", "2026-10-19T07:15").map(::lisbon),
            moments(4, weekly(DayOfWeek.MONDAY, "07:30"), weekly(DayOfWeek.FRIDAY, "18:00", 2)),
        )
    }

    @Test
    fun `a lead across midnight moves to the day before`() {
        assertEquals(
            listOf("2026-10-10T23:40", "2026-10-13T23:35").map(::lisbon),
            moments(2, weekly(DayOfWeek.SUNDAY, "00:10"), weekly(DayOfWeek.WEDNESDAY, "00:05", 1), lead = 30),
        )
    }

    @Test
    fun `a scheduled week reminds on its own dates once`() {
        val past = dated("2026-10-07", "07:30")
        val thursday = dated("2026-10-08", "18:00")
        assertEquals(listOf(lisbon("2026-10-08T17:45")), moments(3, past, thursday))
    }

    @Test
    fun `no lead reminds at the start`() {
        val reminder = next(dated("2026-10-08", "18:00"), lead = 0).single()
        assertEquals(reminder.starts, reminder.reminds)
    }

    @Test
    fun `the times are the account's zone's`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val reminder = next(dated("2026-10-08", "07:00"), zone = tokyo).single()
        assertEquals(Instant.parse("2026-10-07T21:45:00Z"), reminder.reminds)
    }

    @Test
    fun `a week in which the clocks change keeps the time on the clock`() {
        assertEquals(
            listOf("2026-10-07T17:15:00Z", "2026-10-14T17:15:00Z", "2026-10-21T17:15:00Z", "2026-10-28T18:15:00Z")
                .map(Instant::parse),
            moments(4, weekly(DayOfWeek.WEDNESDAY, "18:30")),
        )
    }

    @Test
    fun `a time the clocks skip moves with them`() {
        val skipped = dated("2027-03-28", "01:30")
        assertEquals(lisbon("2027-03-28T02:15"), next(skipped).single().reminds)
    }

    @Test
    fun `one that is due is still told until just after the start`() {
        val session = dated("2026-10-07", "08:10")
        val before = lisbon("2026-10-07T07:50")
        assertEquals(1, next(session, dealtWith = before).size)
        assertEquals(1, next(session, dealtWith = before, at = lisbon("2026-10-07T08:15")).size)
        assertEquals(0, next(session, dealtWith = before, at = lisbon("2026-10-07T08:16")).size)
    }

    @Test
    fun `a missed week is skipped, not told late`() {
        val reminder = next(weekly(DayOfWeek.MONDAY, "07:30"), dealtWith = lisbon("2026-09-01T00:00")).single()
        assertEquals(lisbon("2026-10-12T07:15"), reminder.reminds)
    }

    @Test
    fun `a session just before midnight is still told just after it`() {
        val session = weekly(DayOfWeek.WEDNESDAY, "23:58")
        val reminder = next(session, lead = 0, dealtWith = now, at = lisbon("2026-10-08T00:01")).single()
        assertEquals(lisbon("2026-10-07T23:58"), reminder.reminds)
    }

    @Test
    fun `two due together come together`() {
        val both =
            next(weekly(DayOfWeek.FRIDAY, "18:00"), weekly(DayOfWeek.FRIDAY, "18:00", 1), dated("2026-10-12", "07:00"))
        assertEquals(listOf(0, 1), both.map { (it.session as TimedSession.Weekly).dayIndex })
    }

    @Test
    fun `nothing planned reminds of nothing`() {
        assertEquals(emptyList<Reminder>(), next())
    }
}
