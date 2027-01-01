package com.fernandocorreia.khepri.reminders

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.TimedSession
import com.fernandocorreia.khepri.core.navigation.DeepLinkParser
import com.fernandocorreia.khepri.core.notifications.reminders.Reminder
import dagger.hilt.android.testing.HiltTestApplication
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class ReminderNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notification = ReminderNotification(context)
    private val starts = Instant.parse("2026-10-08T17:00:00Z")
    private val dated = TimedSession.Dated("Lower A", LocalTime.of(18, 0), LocalDate.of(2026, 10, 8))
    private val weekly =
        TimedSession.Weekly("Full body", LocalTime.of(7, 30), DayOfWeek.MONDAY, "plan-1", 2, "Goblet squat")

    @Before
    fun clockOf24Hours() {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }

    private fun show(session: TimedSession, minutes: Long) =
        notification.show(
            Reminder(session, starts, starts.minus(Duration.ofMinutes(15))),
            starts.minus(Duration.ofMinutes(minutes)),
        )

    private fun shown(): List<Notification> = manager.activeNotifications.map { it.notification }

    private val Notification.title
        get() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private val Notification.text
        get() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun intent(pending: PendingIntent): Intent = shadowOf(pending).savedIntent

    @Test
    fun `says which session, when, and how soon`() {
        show(dated, minutes = 15)
        assertEquals("Lower A at 18:00", shown().single().title)
        assertEquals("Starts in 15 minutes.", shown().single().text)
    }

    @Test
    fun `a plan's own day names its first exercise`() {
        show(weekly, minutes = 15)
        assertEquals("Full body at 07:30", shown().single().title)
        assertEquals("Starts in 15 minutes, opening with Goblet squat.", shown().single().text)
    }

    @Test
    fun `early, late or at the start, the time left is true`() {
        listOf(
                44L to "Starts in 44 minutes.",
                3L to "Starts in 3 minutes.",
                1L to "Starting now.",
                -2L to "Starting now.",
            )
            .forEach { (minutes, text) ->
                show(dated, minutes)
                assertEquals(text, shown().single().text)
            }
        show(weekly, minutes = 0)
        assertTrue(shown().any { it.text == "Starting now, opening with Goblet squat." })
    }

    @Test
    fun `a tap opens the session and the button starts it, with links the app knows`() {
        mapOf(dated to "khepri://training/next", weekly to "khepri://training/plan-1/2").forEach { (session, link) ->
            notification.clear()
            show(session, minutes = 15)
            val reminder = shown().single()
            val start = reminder.actions.single()
            assertEquals("Start Workout", start.title.toString())
            assertEquals(
                listOf(link, "$link/start"),
                listOf(intent(reminder.contentIntent), intent(start.actionIntent)).map { it.dataString },
            )
            listOf(link, "$link/start").forEach { assertNotNull(DeepLinkParser.parse(it)) }
        }
    }

    @Test
    fun `the button takes the reminder away once it opened the app`() {
        show(dated, minutes = 15)
        show(weekly, minutes = 15)
        notification.opened(intent(shown().first { it.title.startsWith("Lower") }.actions.single().actionIntent))
        assertEquals(listOf("Full body at 07:30"), shown().map { it.title })
        notification.opened(Intent())
        assertEquals(1, shown().size)
    }

    @Test
    fun `the same session told again takes its own place, and clearing leaves other notifications`() {
        show(dated, minutes = 15)
        show(dated, minutes = 10)
        assertEquals(listOf("Starts in 10 minutes."), shown().map { it.text })
        manager.notify(7, Notification.Builder(context, "other").setSmallIcon(android.R.drawable.ic_menu_add).build())
        notification.clear()
        assertEquals(listOf(7), manager.activeNotifications.map { it.id })
    }

    @Test
    fun `it makes itself heard, and its channel has a name`() {
        show(dated, minutes = 15)
        val channel = manager.getNotificationChannel(shown().single().channelId)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals("Workout reminders", channel.name.toString())
    }

    @Test
    @Config(qualifiers = "pt-rPT")
    fun `in Portuguese`() {
        show(weekly, minutes = 15)
        assertEquals("Full body às 07:30", shown().single().title)
        assertEquals("Começa daqui a 15 minutos, com Goblet squat em primeiro lugar.", shown().single().text)
        assertEquals("Iniciar treino", shown().single().actions.single().title.toString())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.P])
    fun `on a phone that counts to twelve the time does too`() {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
        show(dated, minutes = 15)
        assertTrue(shown().single().title, shown().single().title.matches(Regex("Lower A at 6:00\\sPM")))
    }
}
