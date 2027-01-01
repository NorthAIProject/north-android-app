package com.fernandocorreia.khepri.feature.settings.ui.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        compose.onNodeWithTag("notifications-photo-remind").performScrollTo()
        shots.capture("notifications_bottom_pt_pt")
        shots.language = "en"
        shots.capture("notifications_bottom")
        shots.appearance = Appearance.Dark
        shots.capture("notifications_bottom_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        compose.onNodeWithTag("notifications-photo-remind").performScrollTo()
        shots.capture("notifications_bottom_2x")
    }

    @Test
    fun `this phone's workout reminders, and what Android does not allow yet`() {
        state = loaded().copy(permissions = ReminderPermissions(exact = false))
        show()
        compose.onNodeWithTag("notifications-allow-exact").performScrollTo()
        shots.capture("notifications_reminders")
        shots.appearance = Appearance.Dark
        shots.capture("notifications_reminders_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        compose.onNodeWithTag("notifications-allow-exact").performScrollTo()
        shots.capture("notifications_reminders_pt_pt")
        shots.language = "en"
        shots.fontScale = 2f
        compose.onNodeWithTag("notifications-allow-exact").performScrollTo()
        shots.capture("notifications_reminders_2x")
        shots.fontScale = 1f
        state = loaded().copy(permissions = ReminderPermissions(notifications = false, exact = false))
        compose.onNodeWithTag("notifications-allow").performScrollTo()
        compose.onNodeWithTag("notifications-allow-exact").assertDoesNotExist()
        shots.capture("notifications_reminders_blocked")
        state = loaded().copy(picker = NotificationPicker.ReminderLead)
        shots.captureScreen("notifications_reminders_menu")
    }

    @Test
    fun `the reminder rows send what was chosen, and go while reminders are off`() {
        state = loaded().copy(permissions = ReminderPermissions(exact = false))
        show()
        compose.onNodeWithTag("notifications-allow-exact").performScrollTo().performClick()
        compose.onNodeWithTag("notifications-reminder-lead").performScrollTo().performClick()
        compose.onNodeWithTag("notifications-before-workout").performScrollTo().assertIsOn().performClick()
        assertEquals(
            listOf(
                NotificationsEvent.AllowExact,
                NotificationsEvent.Open(NotificationPicker.ReminderLead),
                NotificationsEvent.Remind(on = false),
            ),
            events,
        )
        state = state.copy(reminders = ReminderChoice(enabled = false))
        compose.onNodeWithTag("notifications-reminder-lead").assertDoesNotExist()
        compose.onNodeWithTag("notifications-allow-exact").assertDoesNotExist()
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
        state = loaded()
        shots.fontScale = 2f
        compose.onNodeWithTag("notifications-evening-hour").performScrollTo()
        state = loaded().copy(picker = NotificationPicker.EveningHour)
        shots.captureScreen("notifications_hour_menu_2x")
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

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a stepper is one adjustable element that stops at its ends, and its buttons step`() {
        state = NotificationsUiState(Editable(previewNotifications.copy(photoEveryDays = 1, photoReminderDays = 30)))
        show()
        val every = compose.onNodeWithTag("notifications-photo-every").performScrollTo()
        every.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Every 1 days"))
        every.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(1f, 1f..90f, 88),
            )
        )
        every.performSemanticsAction(SemanticsActions.SetProgress) { it(5f) }
        every.performCustomAccessibilityActionWithLabel("Decrease")
        every.performTouchInput { click(Offset(right - 24.dp.toPx(), centerY)) }
        compose
            .onNodeWithTag("notifications-photo-remind")
            .performScrollTo()
            .performCustomAccessibilityActionWithLabel("Increase")
        assertEquals(
            listOf<NotificationsEvent>(NotificationsEvent.PhotoEvery(5), NotificationsEvent.PhotoEvery(2)),
            events,
        )
    }

    @Test
    fun `a scroll that starts on a stepper button steps nothing`() {
        show()
        val every = compose.onNodeWithTag("notifications-photo-every").performScrollTo()
        every.performTouchInput {
            down(Offset(right - 24.dp.toPx(), centerY))
            moveBy(Offset(0f, -200f))
            up()
        }
        assertEquals(emptyList<NotificationsEvent>(), events)
    }

    @Test
    fun `a held stepper button repeats, and letting go adds no extra step`() {
        show()
        val every = compose.onNodeWithTag("notifications-photo-every").performScrollTo()
        every.performTouchInput { down(Offset(right - 24.dp.toPx(), centerY)) }
        compose.mainClock.advanceTimeBy(700)
        every.performTouchInput { up() }
        compose.waitForIdle()
        assertTrue(events.size >= 2)
        assertTrue(events.all { it == NotificationsEvent.PhotoEvery(15) })
    }

    @Test
    fun `menu rows read as drop-down lists`() {
        show()
        compose
            .onNodeWithTag("notifications-briefing-hour")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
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
        compose.onNodeWithTag("time-dialog-mode").performClick()
        compose.onNodeWithTag("time-dialog-ok").performClick()
        assertEquals(
            listOf<NotificationsEvent>(NotificationsEvent.PickTime(NotificationPicker.QuietStart, LocalTime.of(22, 0))),
            events,
        )
    }
}
