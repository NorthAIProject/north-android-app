package com.fernandocorreia.khepri.core.notifications.reminders

import android.app.NotificationManager
import android.content.Context
import com.fernandocorreia.khepri.core.common.ReminderAccess
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

internal class PhoneReminderAccess
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val alarms: ReminderAlarms,
) : ReminderAccess {
    override fun read(): ReminderPermissions {
        val manager = context.getSystemService(NotificationManager::class.java)
        // No channel yet is no objection yet: the first reminder makes it.
        val isMuted =
            manager.getNotificationChannel(ReminderNotice.CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        return ReminderPermissions(
            notifications = manager.areNotificationsEnabled() && !isMuted,
            exact = alarms.isExact,
        )
    }
}
