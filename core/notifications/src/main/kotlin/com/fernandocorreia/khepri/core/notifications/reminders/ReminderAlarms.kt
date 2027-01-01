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

    /** How many inexact alarms the phone gives this app now. */
    val ration: Ration

    /** Wakes the app for [reminds], on which [woken] was spent already, in the place of what was set before. */
    fun set(now: Instant, reminds: Instant, woken: Woken)

    fun cancel()
}

internal class SystemReminderAlarms @Inject constructor(@ApplicationContext private val context: Context) :
    ReminderAlarms {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    override val isExact: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override val ration: Ration
        get() = Waking.ration(context.getSystemService(UsageStatsManager::class.java).appStandbyBucket)

    /**
     * The inexact one goes beside the exact one too: the permission can be taken away, which cancels the exact alarm
     * and tells the app nothing. In the last minutes that is no longer worth waking the phone for. Before Android 12
     * there is no permission to lose.
     */
    override fun set(now: Instant, reminds: Instant, woken: Woken) {
        cancel()
        val left = Duration.between(now, reminds)
        val isSet = isExact && setExact(reminds, woken)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (!isSet || left > SURE)) {
            alarms.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                now.plus(Waking.aim(left)).toEpochMilli(),
                wake(INEXACT, woken.copy(times = woken.times + 1)),
            )
        }
    }

    /** False when the permission went between the question and the call. */
    private fun setExact(reminds: Instant, woken: Woken): Boolean =
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminds.toEpochMilli(), wake(EXACT, woken))
            true
        } catch (expected: SecurityException) {
            false
        }

    override fun cancel() {
        alarms.cancel(wake(INEXACT))
        alarms.cancel(wake(EXACT))
    }

    /** The action tells the two apart; the extras do not. */
    private fun wake(action: String, woken: Woken = Woken()): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(action).put(woken),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal companion object {
        private val SURE = Duration.ofMinutes(5)
        private const val TIMES = "times"
        private const val FIRST = "first"
        private const val EXACT = "com.fernandocorreia.khepri.REMIND_EXACT"
        private const val INEXACT = "com.fernandocorreia.khepri.REMIND_INEXACT"

        private fun Intent.put(woken: Woken): Intent {
            woken.first?.let { putExtra(FIRST, it.toEpochMilli()) }
            return putExtra(TIMES, woken.times)
        }

        /** What was spent, with the alarm that brought [intent]. */
        fun woken(intent: Intent): Woken =
            Woken(
                intent.getIntExtra(TIMES, 0),
                if (intent.hasExtra(FIRST)) Instant.ofEpochMilli(intent.getLongExtra(FIRST, 0)) else null,
            )
    }
}
