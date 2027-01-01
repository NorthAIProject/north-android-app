package com.fernandocorreia.khepri.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.LocaleList
import android.text.format.DateFormat
import androidx.core.app.LocaleManagerCompat
import androidx.core.net.toUri
import com.fernandocorreia.khepri.core.common.TimedSession
import com.fernandocorreia.khepri.core.notifications.reminders.Reminder
import com.fernandocorreia.khepri.core.notifications.reminders.ReminderNotice
import com.fernandocorreia.khepri.core.ui.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** "Lower A at 18:00. Starts in 15 minutes.", with a button that starts it (iOS `WorkoutReminders.request`). */
class ReminderNotification @Inject constructor(@ApplicationContext private val context: Context) : ReminderNotice {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun show(reminder: Reminder, now: Instant) {
        val words = inAppLanguage()
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderNotice.CHANNEL,
                words.getString(R.string.workout_reminders),
                NotificationManager.IMPORTANCE_HIGH,
            )
        )
        val session = reminder.session
        val link = session.link()
        val start =
            Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_fitness),
                    words.getString(R.string.start_workout),
                    open("$link/start", session.tag),
                )
                .build()
        manager.notify(
            session.tag,
            ID,
            Notification.Builder(context, ReminderNotice.CHANNEL)
                .setSmallIcon(R.drawable.ic_fitness)
                .setContentTitle(words.getString(R.string.x_at_x, session.focus, words.clock(session.time)))
                .setContentText(words.startsIn(reminder, now))
                .setContentIntent(open(link, session.tag))
                // Beside the app's name the system counts down to the start, and then up from it.
                .setWhen(reminder.starts.toEpochMilli())
                .setShowWhen(true)
                .setTimeoutAfter(Duration.between(now, reminder.starts).plus(STAYS).toMillis())
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .addAction(start)
                .build(),
        )
    }

    override fun clear() {
        manager.activeNotifications.filter { it.id == ID }.forEach { manager.cancel(it.tag, ID) }
    }

    /** Takes away the reminder that [intent] came from: Android does that for a tap, and not for a button. */
    fun opened(intent: Intent) {
        intent.getStringExtra(TAG)?.let { manager.cancel(it, ID) }
    }

    private fun open(link: String, tag: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            // Two dated ones have the same link: without a number of its own, one would take the other's tag.
            tag.hashCode(),
            Intent(Intent.ACTION_VIEW, link.toUri()).setPackage(context.packageName).putExtra(TAG, tag),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** From Android 13 the process speaks the app's language; before, only an activity does. */
    private fun inAppLanguage(): Context {
        val own = LocaleManagerCompat.getApplicationLocales(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || own.isEmpty) return context
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList.forLanguageTags(own.toLanguageTags()))
        return context.createConfigurationContext(configuration)
    }

    private companion object {
        const val ID = 61
        const val TAG = "reminder"

        /** After the start, for who begins late. */
        val STAYS: Duration = Duration.ofHours(2)
    }
}

/** A scheduled week's session may be any plan's, so it opens whichever is next; a plan's own day opens that day. */
private fun TimedSession.link(): String =
    when (this) {
        is TimedSession.Dated -> "khepri://training/next"
        is TimedSession.Weekly -> "khepri://training/$planId/$dayIndex"
    }

/** One place for each session: told again, it takes its own. */
private val TimedSession.tag: String
    get() =
        when (this) {
            is TimedSession.Dated -> "$date"
            is TimedSession.Weekly -> "day-$dayIndex"
        }

/** The account's time on the clock, in the words' language and the phone's 24-hour setting. */
private fun Context.clock(time: LocalTime): String {
    val locale = resources.configuration.locales[0]
    val skeleton = if (DateFormat.is24HourFormat(this)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(time)
}

/** Counted from now, so it is true of a reminder that came early or late. */
private fun Context.startsIn(reminder: Reminder, now: Instant): String {
    val minutes = Duration.between(now, reminder.starts).plusSeconds(HALF_MINUTE).toMinutes().toInt()
    val exercise = (reminder.session as? TimedSession.Weekly)?.opensWith
    return when {
        minutes <= 1 && exercise == null -> getString(R.string.starting_now)
        minutes <= 1 -> getString(R.string.starting_now_opening_with_x, exercise)
        exercise == null -> getString(R.string.starts_in_x_minutes, minutes)
        else -> getString(R.string.starts_in_x_minutes_opening_with_x, minutes, exercise)
    }
}

private const val HALF_MINUTE = 30L
