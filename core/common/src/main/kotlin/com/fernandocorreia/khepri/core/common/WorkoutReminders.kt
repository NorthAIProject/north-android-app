package com.fernandocorreia.khepri.core.common

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

/**
 * "Your workout starts soon", told by the phone itself from the start times it was last given, so it comes with the app
 * closed and offline (iOS `WorkoutReminders` and `WorkoutReminderSettings`).
 */
public interface WorkoutReminders {
    public val choice: Flow<ReminderChoice>

    public suspend fun choose(choice: ReminderChoice)

    /** Takes the place of what [account] was reminded of until now. Nothing changes once it has signed out. */
    public suspend fun follow(account: String, schedule: ReminderSchedule)

    /**
     * Forgets what anybody but [account] was reminded of; null is nobody. A sign-out does it too, unless the process
     * ended in the middle of it.
     */
    public suspend fun keepFor(account: String?)

    /** Tells what is due and sets the next alarm again: a forced stop, for one, takes it away. */
    public suspend fun settle()
}

/** What the phone lets a reminder do. The person changes it in the system's settings, so it is read each time. */
public fun interface ReminderAccess {
    public fun read(): ReminderPermissions
}

/** [notifications]: a reminder can be seen at all. [exact]: it comes at its very minute, asleep or not. */
public data class ReminderPermissions(val notifications: Boolean = true, val exact: Boolean = true)

/**
 * Reads again which sessions are planned, which schedules their reminders. Answered by the training feature's data, for
 * a setting that is changed somewhere else.
 */
public fun interface PlannedSessions {
    public suspend fun refresh()
}

/** Kept for the phone, whoever signs in. */
public data class ReminderChoice(val enabled: Boolean = true, val leadMinutes: Int = DEFAULT_LEAD) {
    public companion object {
        public const val DEFAULT_LEAD: Int = 15
    }
}

/** What to remind of. The times are the account's, in [zone], wherever the phone is. */
public data class ReminderSchedule(val sessions: List<TimedSession>, val zone: ZoneId)

/** A session with a start time. */
public sealed interface TimedSession {
    public val focus: String
    public val time: LocalTime

    /** One of a week the server scheduled. It may be any saved plan's. */
    public data class Dated(
        override val focus: String,
        override val time: LocalTime,
        val date: LocalDate,
    ) : TimedSession

    /** The plan's own day, every week. */
    public data class Weekly(
        override val focus: String,
        override val time: LocalTime,
        val weekday: DayOfWeek,
        val planId: String,
        val dayIndex: Int,
        val opensWith: String? = null,
    ) : TimedSession
}
