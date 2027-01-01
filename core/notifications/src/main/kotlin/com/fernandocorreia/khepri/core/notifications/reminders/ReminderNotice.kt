package com.fernandocorreia.khepri.core.notifications.reminders

import java.time.Instant

/** Shows a reminder. Made by `:app`, which has the words and the activity that the reminder opens. */
public interface ReminderNotice {
    public fun show(reminder: Reminder, now: Instant)

    public fun clear()

    public companion object {
        /** The id of the notification channel. It stays for good: a new one forgets what the person chose. */
        public const val CHANNEL: String = "workout_reminders"
    }
}
