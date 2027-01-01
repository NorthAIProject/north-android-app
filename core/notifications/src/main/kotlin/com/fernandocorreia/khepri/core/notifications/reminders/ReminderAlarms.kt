package com.fernandocorreia.khepri.core.notifications.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** The phone's alarms for the one reminder that comes next. */
internal interface ReminderAlarms {
    /** Whether the phone lets an alarm come at its exact moment. Above Android 11 it needs the person's permission. */
    val isExact: Boolean

    /** How many inexact alarms an hour the phone gives this app now. */
    val ration: Int

    /** Wakes the app for [reminds], [woken] alarms having been spent on it, in the place of what was set before. */
    fun set(now: Instant, reminds: Instant, woken: Int)

    fun cancel()
}

internal class SystemReminderAlarms @Inject constructor(@ApplicationContext private val context: Context) :
    ReminderAlarms {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    override val isExact: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override val ration: Int
        get() = Waking.ration(context.getSystemService(UsageStatsManager::class.java).appStandbyBucket)

    /**
     * The inexact one goes beside the exact one too: the permission can be taken away, which cancels the exact alarm
     * and tells the app nothing. Before Android 12 there is no permission to lose.
     */
    override fun set(now: Instant, reminds: Instant, woken: Int) {
        cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val at = now.plus(Waking.aim(Duration.between(now, reminds)))
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), wake(INEXACT, woken + 1))
        }
        if (isExact) {
            try {
                val at = reminds.toEpochMilli()
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wake(EXACT, woken))
            } catch (expected: SecurityException) {
                // The permission went between the question and the call; the inexact one is set.
            }
        }
    }

    override fun cancel() {
        alarms.cancel(wake(INEXACT, 0))
        alarms.cancel(wake(EXACT, 0))
    }

    /** The action tells the two apart; the extra does not. */
    private fun wake(action: String, woken: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(WOKEN, woken),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal companion object {
        const val WOKEN = "woken"
        private const val EXACT = "com.fernandocorreia.khepri.REMIND_EXACT"
        private const val INEXACT = "com.fernandocorreia.khepri.REMIND_INEXACT"
    }
}
