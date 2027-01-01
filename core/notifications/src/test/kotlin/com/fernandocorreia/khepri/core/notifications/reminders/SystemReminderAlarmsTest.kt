package com.fernandocorreia.khepri.core.notifications.reminders

import android.app.AlarmManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(AndroidJUnit4::class)
class SystemReminderAlarmsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val alarms = SystemReminderAlarms(context)
    private val now = Instant.parse("2026-10-07T08:00:00Z")
    private val reminds = now.plus(Duration.ofHours(10))

    /** The moment each alarm was asked for, by its action, with the count it carries. */
    private fun set(): Map<String?, Pair<Instant, Woken>> =
        shadowOf(manager).scheduledAlarms.associate {
            val intent = shadowOf(it.operation).savedIntent
            val woken = SystemReminderAlarms.woken(intent)
            intent.action?.substringAfterLast('_') to (Instant.ofEpochMilli(it.triggerAtMs) to woken)
        }

    @Test
    fun `without the permission one alarm, early enough to be late`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(alarms.isExact)
        alarms.set(now, reminds, Woken(2, now))
        assertEquals(mapOf("INEXACT" to (reminds.minus(Duration.ofHours(1)) to Woken(3, now))), set())
        assertTrue(shadowOf(manager).scheduledAlarms.single().isAllowWhileIdle)
    }

    @Test
    fun `with it an exact one too, beside the other`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        alarms.set(now, reminds, Woken())
        assertEquals(
            mapOf("INEXACT" to (reminds.minus(Duration.ofHours(1)) to Woken(1)), "EXACT" to (reminds to Woken())),
            set(),
        )
    }

    @Test
    fun `in the last minutes the exact one is enough, and without it the other goes on`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val close = reminds.minus(Duration.ofMinutes(5))
        alarms.set(close, reminds, Woken(3, now))
        assertEquals(setOf("EXACT"), set().keys)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        alarms.set(close, reminds, Woken(3, now))
        assertEquals(setOf("INEXACT"), set().keys)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.P])
    fun `before Android 12 the exact one is enough`() {
        assertTrue(alarms.isExact)
        alarms.set(now, reminds, Woken())
        assertEquals(mapOf("EXACT" to (reminds to Woken())), set())
    }

    @Test
    fun `a new one takes the old one's place, and none is left once cancelled`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        alarms.set(now, reminds, Woken())
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        alarms.set(now, reminds.plusSeconds(60), Woken())
        assertEquals(setOf("INEXACT"), set().keys)
        alarms.cancel()
        assertEquals(emptyMap<String?, Any>(), set())
    }

    @Test
    fun `the ration follows how much the app is used`() {
        val usage = shadowOf(context.getSystemService(UsageStatsManager::class.java))
        usage.setCurrentAppStandbyBucket(UsageStatsManager.STANDBY_BUCKET_ACTIVE)
        assertEquals(Ration(6), alarms.ration)
        usage.setCurrentAppStandbyBucket(UsageStatsManager.STANDBY_BUCKET_RARE)
        assertEquals(Ration(1), alarms.ration)
    }
}
