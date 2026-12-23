package com.fernandocorreia.khepri.feature.workout.ui.outside

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.RestEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import com.fernandocorreia.khepri.feature.workout.ui.fullBody
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutNotificationsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shade = context.getSystemService(NotificationManager::class.java)
    private val ongoing = OngoingWorkout(context)
    private val notifications = WorkoutNotifications(context, ongoing)
    private val start = Instant.parse("2026-12-21T07:30:00Z")
    private val working = Workout(fullBody, start, setNumber = 2, completedSets = 1)
    private val resting = working.copy(phase = WorkoutPhase.Resting(start.plusSeconds(90)))

    private fun Notification.text(key: String) = extras.getCharSequence(key)?.toString()

    private val Notification.countsDown: Boolean
        get() = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)

    @Test
    fun `it says where the workout is, and the time moves up from the start`() {
        val shown = ongoing.of(working.copy(pausedTotal = Duration.ofSeconds(30)))
        assertEquals("Goblet squat", shown.text(Notification.EXTRA_TITLE))
        assertEquals("Set 2 of 2 · exercise 1 of 2", shown.text(Notification.EXTRA_TEXT))
        assertEquals("Working", shown.text(Notification.EXTRA_SUB_TEXT))
        assertEquals(start.plusSeconds(30).toEpochMilli(), shown.`when`)
        assertFalse(shown.countsDown)
        assertNull(shown.actions)
    }

    @Test
    fun `a rest runs down to its end, and can be made longer or skipped`() {
        val shown = ongoing.of(resting)
        assertEquals("Rest", shown.text(Notification.EXTRA_SUB_TEXT))
        assertEquals(start.plusSeconds(90).toEpochMilli(), shown.`when`)
        assertTrue(shown.countsDown)
        assertEquals(listOf("+15s", "Skip Rest"), shown.actions.map { it.title.toString() })
    }

    @Test
    fun `paused, no time runs`() {
        val shown = ongoing.of(resting.copy(pause = Pause(start, Duration.ofSeconds(40))))
        assertEquals("Paused", shown.text(Notification.EXTRA_SUB_TEXT))
        assertFalse(shown.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertNull(shown.actions)
    }

    @Test
    fun `the end of a rest is said once, out loud, and both go together`() {
        notifications.show(resting)
        repeat(2) { notifications.showRestOver(RestEnd(start, "Goblet squat", 2, 3)) }
        assertEquals(2, shade.activeNotifications.size)
        val over = shade.activeNotifications.last().notification
        assertEquals("Rest over", over.text(Notification.EXTRA_TITLE))
        assertEquals("Next set: Goblet squat, set 2 of 3.", over.text(Notification.EXTRA_TEXT))
        assertEquals(
            mapOf("workout" to NotificationManager.IMPORTANCE_LOW, "rest_over" to NotificationManager.IMPORTANCE_HIGH),
            shade.notificationChannels.associate { it.id to it.importance },
        )
        notifications.clear()
        assertEquals(0, shade.activeNotifications.size)
    }
}
