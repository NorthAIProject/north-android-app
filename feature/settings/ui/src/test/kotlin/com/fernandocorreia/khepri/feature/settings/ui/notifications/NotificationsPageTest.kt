package com.fernandocorreia.khepri.feature.settings.ui.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class NotificationsPageTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<NotificationsEvent>()
    private var state by mutableStateOf(loaded())

    private fun loaded() = NotificationsUiState(Editable(previewNotifications, previewNotifications))

    private fun show() = shots.show { NotificationsContent(state, { events += it }, onBack = {}) }

    @Test
    fun `the page, scrolled from top to bottom, in every variant`() {
        show()
        shots.capture("notifications")
        shots.appearance = Appearance.Dark
        shots.capture("notifications_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("notifications_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("notifications_pt_pt")
        shots.language = "en"
        compose.onNodeWithTag("notifications-photo-remind").performScrollTo()
        shots.capture("notifications_bottom")
    }

    @Test
    fun `loading, never loaded, a refused save and a digest this build does not know`() {
        state = NotificationsUiState(Editable())
        show()
        shots.capture("notifications_loading")
        state = NotificationsUiState(Editable(error = AppError.Network(interrupted = false)))
        shots.capture("notifications_failed")
        val off = previewNotifications.copy(quietHoursEnabled = false)
        state = NotificationsUiState(Editable(off, previewNotifications, error = AppError.Network(interrupted = false)))
        compose.onNodeWithTag("notifications-photo-remind").performScrollTo()
        shots.capture("notifications_refused")
        val unknown = previewNotifications.copy(statsDigestCadence = StatsDigestCadence.Unknown)
        state = NotificationsUiState(Editable(unknown, unknown))
        compose.onNodeWithTag("notifications-stats-digest").performScrollTo()
        shots.capture("notifications_needs_digest")
    }

    @Test
    fun `the hour menu and the time dialog`() {
        state = loaded().copy(picker = NotificationPicker.BriefingHour)
        show()
        shots.captureScreen("notifications_hour_menu")
        state = loaded().copy(picker = NotificationPicker.QuietStart)
        shots.captureScreen("notifications_time_dialog")
    }

    @Test
    fun `the lighten switch is off limits while the coach may not message first`() {
        state = NotificationsUiState(Editable(previewNotifications.copy(coachCheckIns = false)))
        show()
        compose.onNodeWithTag("notifications-coach-adjusts-training").performScrollTo().assertIsNotEnabled()
        state = loaded()
        compose.onNodeWithTag("notifications-coach-check-ins").assertIsOn()
        compose.onNodeWithTag("notifications-coach-adjusts-training").assertIsEnabled()
    }

    @Test
    fun `steppers stop at their ends`() {
        state = NotificationsUiState(Editable(previewNotifications.copy(photoEveryDays = 1, photoReminderDays = 30)))
        show()
        compose.onNodeWithTag("notifications-photo-every-decrease").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("notifications-photo-remind-increase").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("notifications-photo-every-increase").performClick()
        assertEquals(listOf<NotificationsEvent>(NotificationsEvent.PhotoEvery(2)), events)
    }

    @Test
    fun `rows open their pickers, and the dialog's OK sends the time`() {
        show()
        compose.onNodeWithTag("notifications-briefing-hour").performScrollTo().performClick()
        compose.onNodeWithTag("notifications-quiet-start").performScrollTo().performClick()
        assertEquals(
            listOf<NotificationsEvent>(
                NotificationsEvent.Open(NotificationPicker.BriefingHour),
                NotificationsEvent.Open(NotificationPicker.QuietStart),
            ),
            events,
        )
        events.clear()
        state = loaded().copy(picker = NotificationPicker.QuietStart)
        compose.onNodeWithTag("time-dialog-ok").performClick()
        assertEquals(
            listOf<NotificationsEvent>(NotificationsEvent.PickTime(NotificationPicker.QuietStart, LocalTime.of(22, 0))),
            events,
        )
    }
}
