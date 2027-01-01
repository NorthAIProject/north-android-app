package com.fernandocorreia.khepri.core.notifications.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fernandocorreia.khepri.core.common.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** An alarm came. Nobody has to be signed in yet: what is stored is the account's, and goes with it. */
@AndroidEntryPoint
internal class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: PhoneReminders

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) =
        finish(scope) { reminders.woke(SystemReminderAlarms.woken(intent)) }
}

/** A restart takes every alarm away; the permission for exact ones, once given, makes the next one exact. */
@AndroidEntryPoint
internal class ReminderSystemReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: PhoneReminders

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val isHeard =
            intent.action == Intent.ACTION_BOOT_COMPLETED ||
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (isHeard) finish(scope) { reminders.settle() }
    }
}

/** Android gives a receiver ten seconds, and may end the process once it says it is done. */
private fun BroadcastReceiver.finish(scope: CoroutineScope, work: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try {
            withTimeoutOrNull(LIMIT) { work() }
        } finally {
            pending.finish()
        }
    }
}

private val LIMIT = 9.seconds
