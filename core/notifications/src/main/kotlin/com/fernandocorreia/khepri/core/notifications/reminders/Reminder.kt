package com.fernandocorreia.khepri.core.notifications.reminders

import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.TimedSession
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters.nextOrSame

/** One telling of one session: when it [starts], and when to say so. */
public data class Reminder(val session: TimedSession, val starts: Instant, val reminds: Instant)

/** How long after a start its reminder is still worth showing. */
internal val GRACE: Duration = Duration.ofMinutes(5)

/**
 * The reminders that come next: the earliest due after [dealtWith] whose session has not started by [now], and any
 * other due at that same moment. One of them may be due already. Empty when nothing is left.
 */
internal fun ReminderSchedule.next(dealtWith: Instant, now: Instant, lead: Duration): List<Reminder> {
    val open = now.minus(GRACE)
    val coming = sessions.mapNotNull { session ->
        session
            .starts(maxOf(open, dealtWith), zone)
            .map { Reminder(session, it, it.minus(lead)) }
            .firstOrNull {
                it.reminds > dealtWith && it.starts >= open
            }
    }
    val first = coming.minOfOrNull { it.reminds }
    return coming.filter { it.reminds == first }
}

/** The starts to choose from, in order, none of them more than a day before [from]. */
private fun TimedSession.starts(from: Instant, zone: ZoneId): List<Instant> =
    when (this) {
        is TimedSession.Dated -> listOf(date)
        is TimedSession.Weekly -> {
            val first = from.atZone(zone).toLocalDate().with(nextOrSame(weekday))
            listOf(first, first.plusWeeks(1))
        }
    }.map { it.atTime(time).atZone(zone).toInstant() }
