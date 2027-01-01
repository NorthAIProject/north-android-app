package com.fernandocorreia.khepri.core.notifications.reminders

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PhoneReminderAccessTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val access = PhoneReminderAccess(context, SystemReminderAlarms(context))

    private fun channel(importance: Int) =
        manager.createNotificationChannel(NotificationChannel(ReminderNotice.CHANNEL, "Reminders", importance))

    @Test
    fun `a reminder is seen unless the app or its channel is switched off`() {
        assertEquals(true, access.read().notifications)
        channel(NotificationManager.IMPORTANCE_HIGH)
        assertEquals(true, access.read().notifications)
        manager.deleteNotificationChannel(ReminderNotice.CHANNEL)
        channel(NotificationManager.IMPORTANCE_NONE)
        assertEquals(false, access.read().notifications)
    }

    @Test
    fun `notifications off for the whole app`() {
        shadowOf(manager).setNotificationsEnabled(false)
        assertEquals(false, access.read().notifications)
    }

    @Test
    fun `exact only while the phone allows it`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertEquals(ReminderPermissions(exact = false), access.read())
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertEquals(ReminderPermissions(), access.read())
    }
}
